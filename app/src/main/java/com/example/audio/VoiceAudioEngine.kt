package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import com.example.BuildConfig
import com.example.data.repository.SupabaseNetworkClient
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.Executors
import kotlin.math.sqrt

/**
 * Dual-mode real-time Voice Audio Engine:
 * - When `BuildConfig.AGORA_APP_ID` is configured in AI Studio Secrets, uses Agora RTC Voice SDK 4.x
 *   for live multi-user room broadcasting, audience listening, remote audio playback, and ear monitoring.
 * - When `AGORA_APP_ID` is not yet configured, falls back cleanly to local AudioRecord metering
 *   so seat/mic state can still be tested locally without crashing.
 */
class VoiceAudioEngine(private val appContext: Context) {
  private val agoraExecutor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "SwarAgoraWorker").apply { isDaemon = true }
  }
  private val agoraDispatcher = agoraExecutor.asCoroutineDispatcher()
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val agoraScope = CoroutineScope(SupervisorJob() + agoraDispatcher)
  private var captureJob: Job? = null
  private var echoCanceler: AcousticEchoCanceler? = null
  private var noiseSuppressor: NoiseSuppressor? = null

  private val agoraAppId: String = BuildConfig.AGORA_APP_ID.trim()
  private val agoraTokenEndpoint: String = BuildConfig.AGORA_TOKEN_ENDPOINT.trim()

  val isAgoraConfigured: Boolean
    get() = agoraAppId.isNotBlank() &&
      agoraAppId != "YOUR_AGORA_APP_ID" &&
      !agoraAppId.startsWith("your", ignoreCase = true)

  val isTokenServerConfigured: Boolean
    get() = agoraTokenEndpoint.startsWith("https://") &&
      !agoraTokenEndpoint.contains("your-token-server.example.com", ignoreCase = true)

  @Volatile
  private var rtcEngine: RtcEngine? = null

  @Volatile
  private var activeChannelName: String? = null

  @Volatile
  private var desiredChannelName: String? = null

  @Volatile
  private var tokenFetchJob: Job? = null

  @Volatile
  private var lastJoinedRole: String = "subscriber"

  @Volatile
  private var currentSpeakerEnabled: Boolean = true

  @Volatile
  private var isReleased: Boolean = false

  @Volatile
  private var currentBroadcasterMuted: Boolean = true

  @Volatile
  private var currentIsBroadcaster: Boolean = false

  @Volatile
  private var isMusicMixingActive: Boolean = false

  @Volatile
  private var currentMusicVolumePercent: Int = 75

  @Volatile
  private var serverSaverEnabled: Boolean = true

  private val _audioLevel = MutableStateFlow(0f)
  val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

  private val _isSpeaking = MutableStateFlow(false)
  val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

  private val _isCapturing = MutableStateFlow(false)
  val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

  private val _isAgoraConnected = MutableStateFlow(false)
  val isAgoraConnected: StateFlow<Boolean> = _isAgoraConnected.asStateFlow()

  private val _agoraStatusText = MutableStateFlow(
    if (isAgoraConfigured) "Agora लाइव वॉइस तैयार" else "Agora App ID आवश्यक है"
  )
  val agoraStatusText: StateFlow<String> = _agoraStatusText.asStateFlow()

  @Volatile
  var monitorLoopbackEnabled: Boolean = false
    set(value) {
      field = value
      if (!isReleased) {
        agoraScope.launch {
          runCatching { rtcEngine?.enableInEarMonitoring(value) }
        }
      }
    }

  private val rtcEventHandler = object : IRtcEngineEventHandler() {
    override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
      Log.d(TAG, "Agora joined channel=$channel uid=$uid")
      _isAgoraConnected.value = true
      _agoraStatusText.value = "Agora लाइव वॉइस कनेक्टेड"
      if (!isReleased) {
        agoraScope.launch { applySpeakerOutputAndRouting(rtcEngine) }
      }
    }

    override fun onRejoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
      _isAgoraConnected.value = true
      _agoraStatusText.value = "Agora लाइव वॉइस कनेक्टेड"
      if (!isReleased) {
        agoraScope.launch { applySpeakerOutputAndRouting(rtcEngine) }
      }
    }

    override fun onConnectionLost() {
      _isAgoraConnected.value = false
      _agoraStatusText.value = "Agora नेटवर्क पुनः जुड़ रहा है..."
    }

    override fun onLeaveChannel(stats: RtcStats?) {
      _isAgoraConnected.value = false
      isMusicMixingActive = false
      _audioLevel.value = 0f
      _isSpeaking.value = false
    }

    override fun onError(err: Int) {
      Log.w(TAG, "Agora RTC error code=$err")
      val hint = when (err) {
        101 -> "अमान्य Agora App ID (Secrets जांचें)"
        109, 110 -> if (isTokenServerConfigured) {
          "Agora टोकन अमान्य/समाप्त — टोकन सर्वर पर AGORA_APP_ID और AGORA_APP_CERTIFICATE जांचें"
        } else {
          "Agora प्रोजेक्ट 'Secured Mode (Token)' पर है — टोकन सर्वर (AGORA_TOKEN_ENDPOINT) जोड़ें या Testing Mode उपयोग करें"
        }
        else -> "Agora त्रुटि कोड: $err"
      }
      _agoraStatusText.value = hint
    }

    override fun onTokenPrivilegeWillExpire(token: String?) {
      val channel = activeChannelName ?: return
      if (!isTokenServerConfigured || isReleased) return
      scope.launch {
        val role = if (currentIsBroadcaster) "publisher" else "subscriber"
        fetchAgoraToken(channel, role)
          .onSuccess { fetched ->
            withContext(agoraDispatcher) {
              if (!isReleased && activeChannelName == channel) {
                rtcEngine?.renewToken(fetched.token)
                lastJoinedRole = role
              }
            }
          }
          .onFailure { err ->
            Log.w(TAG, "Token renew warning: ${err.message}")
          }
      }
    }

    override fun onRequestToken() {
      val channel = activeChannelName ?: return
      if (!isTokenServerConfigured || isReleased) return
      scope.launch {
        val role = if (currentIsBroadcaster) "publisher" else "subscriber"
        fetchAgoraToken(channel, role)
          .onSuccess { fetched ->
            withContext(agoraDispatcher) {
              if (!isReleased && activeChannelName == channel) {
                rtcEngine?.renewToken(fetched.token)
                lastJoinedRole = role
              }
            }
          }
          .onFailure { err ->
            _agoraStatusText.value = "Agora टोकन नवीनीकरण विफल: ${err.message}"
          }
      }
    }

    override fun onAudioVolumeIndication(speakers: Array<out AudioVolumeInfo>?, totalVolume: Int) {
      if (speakers == null) return
      val localInfo = speakers.firstOrNull { it.uid == 0 }
      if (localInfo != null && currentIsBroadcaster && !currentBroadcasterMuted) {
        val normalized = (localInfo.volume / 255f).coerceIn(0f, 1f)
        _audioLevel.value = normalized
        _isSpeaking.value = localInfo.volume > 15
      } else if (currentBroadcasterMuted || !currentIsBroadcaster) {
        _audioLevel.value = 0f
        _isSpeaking.value = false
      }
    }
  }

  private fun ensureAgoraEngine(): RtcEngine? {
    if (!isAgoraConfigured) return null
    rtcEngine?.let { return it }
    return runCatching {
      val config = RtcEngineConfig().apply {
        mContext = appContext.applicationContext
        mAppId = agoraAppId
        mEventHandler = rtcEventHandler
        mChannelProfile = Constants.CHANNEL_PROFILE_LIVE_BROADCASTING
      }
      RtcEngine.create(config)?.apply {
        setChannelProfile(Constants.CHANNEL_PROFILE_LIVE_BROADCASTING)
        enableAudio()
        applyAudioBandwidthProfile(this)
        enableAudioVolumeIndication(200, 3, true)
        setDefaultAudioRoutetoSpeakerphone(true)
        setEnableSpeakerphone(true)
        applySpeakerOutputAndRouting(this)
      }.also { engine ->
        rtcEngine = engine
      }
    }.onFailure { err ->
      Log.e(TAG, "Agora init failed: ${err.message}", err)
      _agoraStatusText.value = "Agora इंजन शुरू नहीं हो सका: ${err.message}"
    }.getOrNull()
  }

  fun joinRoomVoice(roomId: String, isBroadcaster: Boolean, isMuted: Boolean) {
    if (isReleased) return
    val safeChannel = roomId.replace(Regex("[^A-Za-z0-9_\\-]"), "_").take(64)
    if (safeChannel.isBlank()) return
    currentIsBroadcaster = isBroadcaster
    currentBroadcasterMuted = isMuted
    desiredChannelName = safeChannel

    if (!isAgoraConfigured) {
      _agoraStatusText.value = "Agora App ID सेट नहीं है (AI Studio Secrets में AGORA_APP_ID जोड़ें)"
      return
    }

    tokenFetchJob?.cancel()
    tokenFetchJob = null

    agoraScope.launch {
      if (isReleased || desiredChannelName != safeChannel) return@launch
      val engine = ensureAgoraEngine() ?: return@launch
      if (isReleased || desiredChannelName != safeChannel) return@launch
      if (activeChannelName == safeChannel) {
        updateSeatPublishStateOnWorker(isSeated = currentIsBroadcaster, isMuted = currentBroadcasterMuted)
        return@launch
      }
      if (activeChannelName != null) {
        runCatching { engine.leaveChannel() }
      }
      runCatching {
        engine.enableAudio()
        applyAudioBandwidthProfile(engine)
      }
      activeChannelName = safeChannel

      val latestBroadcaster = currentIsBroadcaster
      val latestMuted = currentBroadcasterMuted
      if (!isTokenServerConfigured) {
        val options = buildMediaOptions(
          isBroadcaster = latestBroadcaster,
          isMuted = latestMuted,
          musicMixingActive = isMusicMixingActive,
        )
        val rc = engine.joinChannel(null, safeChannel, 0, options)
        handleJoinResult(engine, rc, latestBroadcaster, latestMuted, "testing")
        return@launch
      }

      val requestedRole = if (latestBroadcaster) "publisher" else "subscriber"
      _agoraStatusText.value = "सुरक्षित Agora टोकन प्राप्त हो रहा है..."
      tokenFetchJob = scope.launch {
        fetchAgoraToken(safeChannel, requestedRole)
          .onSuccess { fetched ->
            withContext(agoraDispatcher) {
              if (isReleased || activeChannelName != safeChannel || desiredChannelName != safeChannel) {
                return@withContext
              }
              val currentBroadcaster = currentIsBroadcaster
              val currentMuted = currentBroadcasterMuted
              lastJoinedRole = requestedRole
              val options = buildMediaOptions(
                isBroadcaster = currentBroadcaster,
                isMuted = currentMuted,
                musicMixingActive = isMusicMixingActive,
              )
              val rc = engine.joinChannel(fetched.token, safeChannel, fetched.uid, options)
              handleJoinResult(engine, rc, currentBroadcaster, currentMuted, requestedRole)
            }
          }
          .onFailure { err ->
            if (!isReleased && activeChannelName == safeChannel && desiredChannelName == safeChannel) {
              _isAgoraConnected.value = false
              _agoraStatusText.value = "टोकन सर्वर त्रुटि: ${err.message ?: "कनेक्शन विफल"}"
            }
          }
      }
    }
  }

  private fun handleJoinResult(
    engine: RtcEngine,
    rc: Int,
    isBroadcaster: Boolean,
    isMuted: Boolean,
    role: String,
  ) {
    if (rc == 0) {
      lastJoinedRole = role
      _agoraStatusText.value = if (isTokenServerConfigured) {
        "सुरक्षित टोकन मोड से जुड़ रहा है..."
      } else {
        "Agora चैनल से जुड़ रहा है..."
      }
      val policy = resolveAudioPublishPolicy(
        isSeated = isBroadcaster,
        isMuted = isMuted,
        musicMixingActive = isMusicMixingActive,
      )
      engine.adjustRecordingSignalVolume(policy.recordingSignalVolume)
      engine.enableLocalAudio(policy.enableLocalAudio)
      engine.muteLocalAudioStream(policy.muteLocalAudioStream)
      applySpeakerOutputAndRouting(engine)
      _isCapturing.value = policy.isMicCapturing
    } else {
      Log.w(TAG, "Agora joinChannel returned error code=$rc")
      _agoraStatusText.value = "Agora चैनल जॉइन त्रुटि: $rc"
    }
  }

  fun updateSeatPublishState(isSeated: Boolean, isMuted: Boolean) {
    currentIsBroadcaster = isSeated
    currentBroadcasterMuted = isMuted
    val effectivePublish = isSeated && !isMuted
    if (!effectivePublish) {
      _isSpeaking.value = false
      _audioLevel.value = 0f
    }

    if (isAgoraConfigured) {
      if (!isReleased) {
        agoraScope.launch {
          updateSeatPublishStateOnWorker(isSeated = currentIsBroadcaster, isMuted = currentBroadcasterMuted)
        }
      }
    } else {
      if (effectivePublish) startCapture() else stopCapture()
    }
  }

  private fun updateSeatPublishStateOnWorker(isSeated: Boolean, isMuted: Boolean) {
    if (isReleased) return
    val channel = activeChannelName ?: return
    val engine = rtcEngine ?: return
    if (isTokenServerConfigured && isSeated && lastJoinedRole != "publisher") {
      scope.launch {
        fetchAgoraToken(channel, "publisher")
          .onSuccess { fetched ->
            withContext(agoraDispatcher) {
              if (!isReleased && activeChannelName == channel) {
                engine.renewToken(fetched.token)
                lastJoinedRole = "publisher"
                applyRoleAndMediaOptions(engine, isSeated = currentIsBroadcaster, isMuted = currentBroadcasterMuted)
              }
            }
          }
          .onFailure { err ->
            _agoraStatusText.value = "स्पीकर टोकन अपडेट विफल: ${err.message}"
          }
      }
      return
    }
    applyRoleAndMediaOptions(engine, isSeated = isSeated, isMuted = isMuted)
  }

  private fun applyRoleAndMediaOptions(engine: RtcEngine, isSeated: Boolean, isMuted: Boolean) {
    val policy = resolveAudioPublishPolicy(
      isSeated = isSeated,
      isMuted = isMuted,
      musicMixingActive = isMusicMixingActive,
    )
    val options = buildMediaOptions(
      isBroadcaster = isSeated,
      isMuted = isMuted,
      musicMixingActive = isMusicMixingActive,
    )
    engine.setClientRole(
      if (policy.clientRoleBroadcaster) Constants.CLIENT_ROLE_BROADCASTER else Constants.CLIENT_ROLE_AUDIENCE
    )
    engine.updateChannelMediaOptions(options)
    engine.adjustRecordingSignalVolume(policy.recordingSignalVolume)
    engine.enableLocalAudio(policy.enableLocalAudio)
    engine.muteLocalAudioStream(policy.muteLocalAudioStream)
    applySpeakerOutputAndRouting(engine)
    _isCapturing.value = policy.isMicCapturing
  }

  fun hasActiveSession(): Boolean =
    desiredChannelName != null || activeChannelName != null || _isAgoraConnected.value

  fun leaveRoomVoice() {
    tokenFetchJob?.cancel()
    tokenFetchJob = null
    desiredChannelName = null
    currentIsBroadcaster = false
    currentBroadcasterMuted = true
    isMusicMixingActive = false
    _isAgoraConnected.value = false
    if (isAgoraConfigured && !isReleased) {
      agoraScope.launch {
        activeChannelName = null
        lastJoinedRole = "subscriber"
        runCatching {
          rtcEngine?.stopAudioMixing()
          rtcEngine?.muteLocalAudioStream(true)
          rtcEngine?.enableLocalAudio(false)
          rtcEngine?.setClientRole(Constants.CLIENT_ROLE_AUDIENCE)
          rtcEngine?.leaveChannel()
          rtcEngine?.disableAudio()
        }
        runCatching {
          val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
          @Suppress("DEPRECATION")
          audioManager?.isSpeakerphoneOn = false
          audioManager?.mode = AudioManager.MODE_NORMAL
        }
      }
    } else {
      activeChannelName = null
      lastJoinedRole = "subscriber"
    }
    stopCapture()
    _agoraStatusText.value = if (isAgoraConfigured) "Agora लाइव वॉइस तैयार" else "Agora App ID आवश्यक है"
  }

  val canBroadcastMixingAudio: Boolean
    get() = isAgoraConfigured && _isAgoraConnected.value && currentIsBroadcaster && rtcEngine != null

  suspend fun startMusicMixing(filePath: String, volumePercent: Int): Boolean = withContext(agoraDispatcher) {
    if (isReleased) return@withContext false
    val engine = rtcEngine ?: return@withContext false
    if (!canBroadcastMixingAudio) return@withContext false
    val safeVol = volumePercent.coerceIn(0, 100)
    currentMusicVolumePercent = safeVol
    runCatching {
      isMusicMixingActive = true
      // Keep local audio publish stream active (with mic recording volume=0 if muted) so everyone hears the music
      applyRoleAndMediaOptions(
        engine = engine,
        isSeated = currentIsBroadcaster,
        isMuted = currentBroadcasterMuted,
      )
      val rc = engine.startAudioMixing(filePath, false, 1, 0)
      if (rc == 0) {
        applyAudioBandwidthProfile(engine)
        engine.adjustAudioMixingPublishVolume(safeVol)
        engine.adjustAudioMixingPlayoutVolume(if (currentSpeakerEnabled) safeVol else 0)
        true
      } else {
        isMusicMixingActive = false
        applyAudioBandwidthProfile(engine)
        applyRoleAndMediaOptions(
          engine = engine,
          isSeated = currentIsBroadcaster,
          isMuted = currentBroadcasterMuted,
        )
        false
      }
    }.getOrElse {
      isMusicMixingActive = false
      false
    }
  }

  fun pauseMusicMixing() {
    isMusicMixingActive = false
    if (isReleased) return
    agoraScope.launch {
      runCatching {
        val engine = rtcEngine ?: return@launch
        engine.pauseAudioMixing()
        applyRoleAndMediaOptions(
          engine = engine,
          isSeated = currentIsBroadcaster,
          isMuted = currentBroadcasterMuted,
        )
      }
    }
  }

  fun resumeMusicMixing() {
    if (isReleased || !canBroadcastMixingAudio) return
    isMusicMixingActive = true
    agoraScope.launch {
      if (isReleased) return@launch
      val engine = rtcEngine ?: return@launch
      runCatching {
        applyRoleAndMediaOptions(
          engine = engine,
          isSeated = currentIsBroadcaster,
          isMuted = currentBroadcasterMuted,
        )
        engine.resumeAudioMixing()
        engine.adjustAudioMixingPublishVolume(currentMusicVolumePercent)
        engine.adjustAudioMixingPlayoutVolume(if (currentSpeakerEnabled) currentMusicVolumePercent else 0)
      }
    }
  }

  fun stopMusicMixing() {
    isMusicMixingActive = false
    if (isReleased) return
    agoraScope.launch {
      runCatching {
        val engine = rtcEngine ?: return@launch
        engine.stopAudioMixing()
        applyAudioBandwidthProfile(engine)
        applyRoleAndMediaOptions(
          engine = engine,
          isSeated = currentIsBroadcaster,
          isMuted = currentBroadcasterMuted,
        )
      }
    }
  }

  fun setServerSaverEnabled(enabled: Boolean) {
    serverSaverEnabled = enabled
    if (isReleased || !isAgoraConfigured) return
    agoraScope.launch {
      applyAudioBandwidthProfile(rtcEngine)
    }
  }

  private fun applyAudioBandwidthProfile(engine: RtcEngine? = rtcEngine) {
    val activeEngine = engine ?: return
    val cfg = resolveAudioProfileConfig(isMusicMixingActive = isMusicMixingActive)
    runCatching {
      activeEngine.setAudioProfile(cfg.audioProfile, cfg.audioScenario)
      activeEngine.setParameters("{\"che.audio.opus.dtx\":${cfg.opusDtxEnabled}}")
      activeEngine.setParameters("{\"che.audio.bitrate\":${cfg.targetBitrateBps}}")
      activeEngine.setParameters("{\"che.audio.opus.bitrate\":${cfg.targetBitrateBps}}")
    }.onFailure { Log.w(TAG, "Audio bandwidth profile update warning: ${it.message}") }
  }

  fun setMusicMixingVolume(volumePercent: Int) {
    val safeVol = volumePercent.coerceIn(0, 100)
    currentMusicVolumePercent = safeVol
    if (isReleased) return
    agoraScope.launch {
      runCatching {
        rtcEngine?.adjustAudioMixingPublishVolume(safeVol)
        rtcEngine?.adjustAudioMixingPlayoutVolume(if (currentSpeakerEnabled) safeVol else 0)
      }
    }
  }

  private data class FetchedToken(val token: String, val uid: Int)

  private suspend fun fetchAgoraToken(channelName: String, role: String): Result<FetchedToken> =
    withContext(Dispatchers.IO) {
      runCatching {
        val payload = JSONObject().apply {
          put("channelName", channelName)
          put("uid", 0)
          put("role", role)
        }.toString()
        val requestBuilder = Request.Builder()
          .url(agoraTokenEndpoint)
          .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))

        val supaAnon = BuildConfig.SUPABASE_ANON_KEY.trim().let { raw ->
          if (raw.startsWith("Sb_publishable_")) "sb_publishable_" + raw.removePrefix("Sb_publishable_") else raw
        }
        if (agoraTokenEndpoint.contains(".supabase.co", ignoreCase = true) &&
          supaAnon.isNotBlank() &&
          supaAnon != "your-supabase-anon-key"
        ) {
          requestBuilder.addHeader("apikey", supaAnon)
          requestBuilder.addHeader("Authorization", "Bearer $supaAnon")
        }

        SupabaseNetworkClient.sharedOkHttpClient.newCall(requestBuilder.build()).execute().use { resp ->
          val rawBody = resp.body?.string().orEmpty().trim()
          if (!resp.isSuccessful) {
            val serverErr = runCatching { JSONObject(rawBody).optString("error") }.getOrDefault("")
            val reason = when (resp.code) {
              404 -> "HTTP 404: Supabase Edge Function अभी Deploy नहीं है या URL नाम गलत है"
              401, 403 -> "HTTP ${resp.code}: Edge Function पर JWT/API Key अनुमति जांचें"
              else -> serverErr.ifBlank { "HTTP ${resp.code}" }
            }
            throw IllegalStateException(reason)
          }
          if (rawBody.startsWith("{")) {
            val json = JSONObject(rawBody)
            val token = json.optString("token").trim()
            val uid = json.optInt("uid", 0)
            if (token.isBlank()) {
              val msg = json.optString("error").ifBlank { json.optString("message") }
              throw IllegalStateException(
                if (msg.isNotBlank()) "Edge Function ने टोकन नहीं भेजा ($msg) — agora-token कोड डिप्लॉय करें"
                else "सर्वर से खाली टोकन मिला"
              )
            }
            FetchedToken(token = token, uid = uid)
          } else {
            require(rawBody.isNotBlank()) { "सर्वर से खाली टोकन मिला" }
            FetchedToken(token = rawBody, uid = 0)
          }
        }
      }
    }

  private fun buildMediaOptions(
    isBroadcaster: Boolean,
    isMuted: Boolean,
    musicMixingActive: Boolean,
  ): ChannelMediaOptions {
    val policy = resolveAudioPublishPolicy(
      isSeated = isBroadcaster,
      isMuted = isMuted,
      musicMixingActive = musicMixingActive,
    )
    return ChannelMediaOptions().apply {
      channelProfile = Constants.CHANNEL_PROFILE_LIVE_BROADCASTING
      clientRoleType = if (policy.clientRoleBroadcaster) {
        Constants.CLIENT_ROLE_BROADCASTER
      } else {
        Constants.CLIENT_ROLE_AUDIENCE
      }
      publishMicrophoneTrack = policy.publishMicrophoneTrack
      autoSubscribeAudio = currentSpeakerEnabled
    }
  }

  fun setSpeakerphone(enabled: Boolean) {
    currentSpeakerEnabled = enabled
    if (!isReleased && isAgoraConfigured) {
      agoraScope.launch {
        applySpeakerOutputAndRouting(rtcEngine)
      }
    }
  }

  private fun applySpeakerOutputAndRouting(engine: RtcEngine? = rtcEngine) {
    val speakerOn = currentSpeakerEnabled
    runCatching {
      // ALWAYS force audio route to the Main Loudspeaker ("बड़ा वाला स्पीकर"), NEVER fallback to calling earpiece ("छोटा वाला स्पीकर")!
      engine?.setDefaultAudioRoutetoSpeakerphone(true)
      engine?.setEnableSpeakerphone(true)
      val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
      audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
      @Suppress("DEPRECATION")
      audioManager?.isSpeakerphoneOn = true

      // When muted (speakerOn=false), silence ALL incoming remote streams + local music playout completely!
      engine?.muteAllRemoteAudioStreams(!speakerOn)
      engine?.adjustPlaybackSignalVolume(if (speakerOn) 100 else 0)
      if (isMusicMixingActive) {
        engine?.adjustAudioMixingPublishVolume(currentMusicVolumePercent)
        engine?.adjustAudioMixingPlayoutVolume(if (speakerOn) currentMusicVolumePercent else 0)
      }
      engine?.enableInEarMonitoring(speakerOn && monitorLoopbackEnabled)
    }.onFailure { Log.w(TAG, "Speaker toggle warning: ${it.message}") }
  }

  @SuppressLint("MissingPermission")
  fun startCapture() {
    if (isAgoraConfigured) {
      updateSeatPublishState(isSeated = true, isMuted = false)
      return
    }
    if (captureJob?.isActive == true) return
    captureJob = scope.launch {
      val sampleRate = 16000
      val channelIn = AudioFormat.CHANNEL_IN_MONO
      val encoding = AudioFormat.ENCODING_PCM_16BIT
      val minRecBuf = AudioRecord.getMinBufferSize(sampleRate, channelIn, encoding)
      if (minRecBuf <= 0) {
        Log.w(TAG, "AudioRecord buffer unavailable on device ($minRecBuf)")
        return@launch
      }

      val bufferSize = maxOf(minRecBuf, 2048)
      var recorder: AudioRecord? = null
      var track: AudioTrack? = null
      try {
        recorder = AudioRecord(
          MediaRecorder.AudioSource.VOICE_COMMUNICATION,
          sampleRate,
          channelIn,
          encoding,
          bufferSize * 2,
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
          Log.w(TAG, "AudioRecord failed to initialize")
          return@launch
        }

        val sessionId = recorder.audioSessionId
        if (AcousticEchoCanceler.isAvailable()) {
          echoCanceler = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
        }
        if (NoiseSuppressor.isAvailable()) {
          noiseSuppressor = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
        }

        val minPlayBuf = AudioTrack.getMinBufferSize(
          sampleRate,
          AudioFormat.CHANNEL_OUT_MONO,
          encoding,
        ).coerceAtLeast(2048)

        track = AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(encoding)
              .setSampleRate(sampleRate)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setBufferSizeInBytes(minPlayBuf * 2)
          .setTransferMode(AudioTrack.MODE_STREAM)
          .build()

        recorder.startRecording()
        track.play()
        _isCapturing.value = true

        val pcmBuffer = ShortArray(bufferSize / 2)
        var lastActiveMs = 0L

        while (isActive) {
          val readCount = recorder.read(pcmBuffer, 0, pcmBuffer.size)
          if (readCount > 0) {
            var sumSq = 0.0
            for (i in 0 until readCount) {
              val sample = pcmBuffer[i].toDouble()
              sumSq += sample * sample
            }
            val rms = sqrt(sumSq / readCount)
            val normalized = (rms / 6500.0).toFloat().coerceIn(0f, 1f)
            _audioLevel.value = normalized

            val now = System.currentTimeMillis()
            if (normalized > 0.06f) {
              lastActiveMs = now
              _isSpeaking.value = true
            } else if (now - lastActiveMs > 450L) {
              _isSpeaking.value = false
            }

            if (currentSpeakerEnabled && monitorLoopbackEnabled && track.playState == AudioTrack.PLAYSTATE_PLAYING) {
              track.write(pcmBuffer, 0, readCount)
            }
          }
        }
      } catch (e: Exception) {
        Log.w(TAG, "Audio capture stopped: ${e.message}")
      } finally {
        _isCapturing.value = false
        _isSpeaking.value = false
        _audioLevel.value = 0f
        runCatching { echoCanceler?.release() }
        runCatching { noiseSuppressor?.release() }
        echoCanceler = null
        noiseSuppressor = null
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        runCatching { track?.stop() }
        runCatching { track?.release() }
      }
    }
  }

  fun stopCapture() {
    if (isAgoraConfigured && desiredChannelName != null) {
      updateSeatPublishState(isSeated = currentIsBroadcaster, isMuted = true)
    }
    captureJob?.cancel()
    captureJob = null
    _isCapturing.value = false
    _isSpeaking.value = false
    _audioLevel.value = 0f
  }

  fun release() {
    if (isReleased) return
    isReleased = true
    tokenFetchJob?.cancel()
    tokenFetchJob = null
    desiredChannelName = null
    currentIsBroadcaster = false
    currentBroadcasterMuted = true
    isMusicMixingActive = false
    _isAgoraConnected.value = false
    stopCapture()
    scope.cancel()
    agoraScope.cancel()
    runCatching {
      agoraExecutor.execute {
        runCatching {
          activeChannelName = null
          lastJoinedRole = "subscriber"
          rtcEngine?.stopAudioMixing()
          rtcEngine?.muteLocalAudioStream(true)
          rtcEngine?.leaveChannel()
          if (rtcEngine != null) {
            RtcEngine.destroy()
            rtcEngine = null
          }
        }
        runCatching { agoraExecutor.shutdown() }
      }
    }
  }

  internal data class AudioPublishPolicy(
    val clientRoleBroadcaster: Boolean,
    val publishMicrophoneTrack: Boolean,
    val enableLocalAudio: Boolean,
    val muteLocalAudioStream: Boolean,
    val recordingSignalVolume: Int,
    val isMicCapturing: Boolean,
  )

  internal data class AudioProfileConfig(
    val audioProfile: Int,
    val audioScenario: Int,
    val targetBitrateBps: Int,
    val opusDtxEnabled: Boolean,
    val usesAiVoiceAgent: Boolean = false,
  )

  internal companion object {
    const val TAG = "VoiceAudioEngine"
    const val VOICE_CHAT_MIN_BITRATE_KBPS = 16
    const val VOICE_CHAT_MAX_BITRATE_KBPS = 24
    const val VOICE_CHAT_TARGET_BITRATE_BPS = 20_000
    const val MUSIC_MIX_TARGET_BITRATE_BPS = 24_000
    const val USES_AI_VOICE_AGENT = false

    /**
     * Standard RTC Audio only (no AI Voice Agent), optimized for lightweight 16-24 kbps voice chat
     * with Opus DTX silence suppression enabled during voice conversation.
     */
    fun resolveAudioProfileConfig(isMusicMixingActive: Boolean): AudioProfileConfig {
      return AudioProfileConfig(
        audioProfile = Constants.AUDIO_PROFILE_SPEECH_STANDARD,
        audioScenario = Constants.AUDIO_SCENARIO_CHATROOM,
        targetBitrateBps = if (isMusicMixingActive) MUSIC_MIX_TARGET_BITRATE_BPS else VOICE_CHAT_TARGET_BITRATE_BPS,
        opusDtxEnabled = !isMusicMixingActive,
        usesAiVoiceAgent = USES_AI_VOICE_AGENT,
      )
    }

    /**
     * Resolves Agora publishing state:
     * - When seated and mic is unmuted: mic + optional music both publish.
     * - When seated and mic is muted WHILE music is playing: keep local audio stream unmuted with
     *   recordingSignalVolume=0 so music continues reaching every room listener while voice stays muted!
     * - When seated and mic is muted WITHOUT music (or off seat): mute local stream completely and stop capture/sending.
     */
    fun resolveAudioPublishPolicy(
      isSeated: Boolean,
      isMuted: Boolean,
      musicMixingActive: Boolean,
    ): AudioPublishPolicy {
      if (!isSeated) {
        return AudioPublishPolicy(
          clientRoleBroadcaster = false,
          publishMicrophoneTrack = false,
          enableLocalAudio = false,
          muteLocalAudioStream = true,
          recordingSignalVolume = 0,
          isMicCapturing = false,
        )
      }
      val micUnmuted = !isMuted
      val shouldPublishAudio = micUnmuted || musicMixingActive
      return AudioPublishPolicy(
        clientRoleBroadcaster = true,
        publishMicrophoneTrack = shouldPublishAudio,
        enableLocalAudio = shouldPublishAudio,
        muteLocalAudioStream = !shouldPublishAudio,
        recordingSignalVolume = if (micUnmuted) 100 else 0,
        isMicCapturing = micUnmuted,
      )
    }
  }
}
