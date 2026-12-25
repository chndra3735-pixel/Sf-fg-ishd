package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothHeadset
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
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
import kotlinx.coroutines.delay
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

  private val _activeAudioRoute = MutableStateFlow(AudioOutputRoute.SPEAKERPHONE)
  internal val activeAudioRoute: StateFlow<AudioOutputRoute> = _activeAudioRoute.asStateFlow()

  @Volatile
  private var routingListenersRegistered: Boolean = false

  @Volatile
  private var routeVerifyJob: Job? = null

  private var audioDeviceCallback: AudioDeviceCallback? = null
  private var bluetoothRoutingReceiver: BroadcastReceiver? = null
  private var communicationDeviceChangedListener: Any? = null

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

  private val tuningPrefs by lazy {
    appContext.getSharedPreferences(MIC_TUNING_PREFS_NAME, Context.MODE_PRIVATE)
  }

  private val _micAudioTuning = MutableStateFlow(loadMicAudioTuningFromPrefs())
  val micAudioTuning: StateFlow<MicAudioTuning> = _micAudioTuning.asStateFlow()

  fun updateMicAudioTuning(tuning: MicAudioTuning) {
    val sanitized = tuning.sanitized()
    _micAudioTuning.value = sanitized
    saveMicAudioTuningToPrefs(sanitized)
    if (!isReleased && isAgoraConfigured) {
      agoraScope.launch {
        val engine = rtcEngine ?: return@launch
        applyMicAudioTuningToEngine(engine, sanitized)
        val policy = resolveAudioPublishPolicy(
          isSeated = currentIsBroadcaster,
          isMuted = currentBroadcasterMuted,
          musicMixingActive = isMusicMixingActive,
          micBoostPercent = sanitized.micBoostPercent,
        )
        runCatching { engine.adjustRecordingSignalVolume(policy.recordingSignalVolume) }
      }
    }
  }

  fun resetMicAudioTuning() {
    updateMicAudioTuning(MicAudioTuning())
  }

  private fun applyMicAudioTuningToEngine(engine: RtcEngine, tuning: MicAudioTuning) {
    val safe = tuning.sanitized()
    val bass = safe.bassDb
    val mid = safe.midDb
    val treble = safe.trebleDb
    runCatching {
      engine.setLocalVoiceEqualization(Constants.AUDIO_EQUALIZATION_BAND_FREQUENCY.fromInt(0), bass)
      engine.setLocalVoiceEqualization(Constants.AUDIO_EQUALIZATION_BAND_FREQUENCY.fromInt(1), bass)
      engine.setLocalVoiceEqualization(Constants.AUDIO_EQUALIZATION_BAND_FREQUENCY.fromInt(2), bass)
      engine.setLocalVoiceEqualization(Constants.AUDIO_EQUALIZATION_BAND_FREQUENCY.fromInt(3), (bass * 0.7f).toInt())
      engine.setLocalVoiceEqualization(Constants.AUDIO_EQUALIZATION_BAND_FREQUENCY.fromInt(4), mid)
      engine.setLocalVoiceEqualization(Constants.AUDIO_EQUALIZATION_BAND_FREQUENCY.fromInt(5), mid)
      engine.setLocalVoiceEqualization(Constants.AUDIO_EQUALIZATION_BAND_FREQUENCY.fromInt(6), mid)
      engine.setLocalVoiceEqualization(Constants.AUDIO_EQUALIZATION_BAND_FREQUENCY.fromInt(7), (treble * 0.8f).toInt())
      engine.setLocalVoiceEqualization(Constants.AUDIO_EQUALIZATION_BAND_FREQUENCY.fromInt(8), treble)
      engine.setLocalVoiceEqualization(Constants.AUDIO_EQUALIZATION_BAND_FREQUENCY.fromInt(9), treble)
    }.onFailure { err ->
      Log.w(TAG, "Agora EQ apply skipped: ${err.message}")
    }
    runCatching {
      val preset = if (safe.echoEnabled) Constants.ROOM_ACOUSTICS_KTV else Constants.AUDIO_EFFECT_OFF
      engine.setAudioEffectPreset(preset)
    }.onFailure { err ->
      Log.w(TAG, "Agora echo/reverb preset skipped: ${err.message}")
    }
  }

  private fun loadMicAudioTuningFromPrefs(): MicAudioTuning {
    return runCatching {
      MicAudioTuning(
        micBoostPercent = tuningPrefs.getInt(KEY_MIC_BOOST, 100),
        bassDb = tuningPrefs.getInt(KEY_MIC_BASS, 0),
        midDb = tuningPrefs.getInt(KEY_MIC_MID, 0),
        trebleDb = tuningPrefs.getInt(KEY_MIC_TREBLE, 0),
        echoEnabled = tuningPrefs.getBoolean(KEY_MIC_ECHO, false),
        voicePriorityMax = tuningPrefs.getBoolean(KEY_MIC_PRIORITY_MAX, false),
      ).sanitized()
    }.getOrDefault(MicAudioTuning())
  }

  private fun saveMicAudioTuningToPrefs(tuning: MicAudioTuning) {
    runCatching {
      tuningPrefs.edit()
        .putInt(KEY_MIC_BOOST, tuning.micBoostPercent)
        .putInt(KEY_MIC_BASS, tuning.bassDb)
        .putInt(KEY_MIC_MID, tuning.midDb)
        .putInt(KEY_MIC_TREBLE, tuning.trebleDb)
        .putBoolean(KEY_MIC_ECHO, tuning.echoEnabled)
        .putBoolean(KEY_MIC_PRIORITY_MAX, tuning.voicePriorityMax)
        .apply()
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

    override fun onAudioRouteChanged(routing: Int) {
      Log.d(TAG, "Agora audio route changed -> $routing")
      if (isReleased) return
      when (routing) {
        Constants.AUDIO_ROUTE_BLUETOOTH_DEVICE_HFP,
        Constants.AUDIO_ROUTE_BLUETOOTH_DEVICE_A2DP -> {
          _activeAudioRoute.value = AudioOutputRoute.BLUETOOTH
        }
        Constants.AUDIO_ROUTE_HEADSET,
        Constants.AUDIO_ROUTE_HEADSETNOMIC,
        Constants.AUDIO_ROUTE_USBDEVICE,
        Constants.AUDIO_ROUTE_USB_HEADSET -> {
          _activeAudioRoute.value = AudioOutputRoute.WIRED_HEADSET
        }
        Constants.AUDIO_ROUTE_SPEAKERPHONE,
        Constants.AUDIO_ROUTE_LOUDSPEAKER -> {
          _activeAudioRoute.value = AudioOutputRoute.SPEAKERPHONE
        }
        Constants.AUDIO_ROUTE_EARPIECE -> {
          // Never stay on calling earpiece; switch to Bluetooth / Wired / Main Loudspeaker
          agoraScope.launch { applySpeakerOutputAndRouting(rtcEngine) }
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
    registerAudioRoutingListeners()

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
      val tuning = _micAudioTuning.value.sanitized()
      val policy = resolveAudioPublishPolicy(
        isSeated = isBroadcaster,
        isMuted = isMuted,
        musicMixingActive = isMusicMixingActive,
        micBoostPercent = tuning.micBoostPercent,
      )
      applyMicAudioTuningToEngine(engine, tuning)
      engine.adjustRecordingSignalVolume(policy.recordingSignalVolume)
      engine.enableLocalAudio(policy.enableLocalAudio)
      engine.muteLocalAudioStream(policy.muteLocalAudioStream)
      applySpeakerOutputAndRouting(engine)
      scheduleRoutingVerification()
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
    val tuning = _micAudioTuning.value.sanitized()
    val policy = resolveAudioPublishPolicy(
      isSeated = isSeated,
      isMuted = isMuted,
      musicMixingActive = isMusicMixingActive,
      micBoostPercent = tuning.micBoostPercent,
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
    applyMicAudioTuningToEngine(engine, tuning)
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
    routeVerifyJob?.cancel()
    routeVerifyJob = null
    desiredChannelName = null
    currentIsBroadcaster = false
    currentBroadcasterMuted = true
    isMusicMixingActive = false
    _isAgoraConnected.value = false
    unregisterAudioRoutingListeners()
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
        resetAudioManagerRouting()
      }
    } else {
      activeChannelName = null
      lastJoinedRole = "subscriber"
      resetAudioManagerRouting()
    }
    stopCapture()
    _activeAudioRoute.value = AudioOutputRoute.SPEAKERPHONE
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
    if (isReleased) return
    if (isAgoraConfigured) {
      agoraScope.launch {
        applySpeakerOutputAndRouting(rtcEngine)
      }
    } else {
      scope.launch {
        applySpeakerOutputAndRouting(null)
      }
    }
  }

  fun refreshAudioRouting() {
    if (isReleased) return
    if (!hasActiveSession() && captureJob?.isActive != true) return
    if (isAgoraConfigured) {
      agoraScope.launch {
        applySpeakerOutputAndRouting(rtcEngine)
        scheduleRoutingVerification()
      }
    } else {
      scope.launch {
        applySpeakerOutputAndRouting(null)
      }
    }
  }

  private fun scheduleRoutingVerification() {
    routeVerifyJob?.cancel()
    routeVerifyJob = agoraScope.launch {
      delay(450L)
      if (!isReleased && desiredChannelName != null) {
        applySpeakerOutputAndRouting(rtcEngine)
      }
    }
  }

  private fun registerAudioRoutingListeners() {
    if (routingListenersRegistered || isReleased) return
    routingListenersRegistered = true
    val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    runCatching {
      val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
          if (isReleased || desiredChannelName == null && captureJob?.isActive != true) return
          refreshAudioRouting()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
          if (isReleased || desiredChannelName == null && captureJob?.isActive != true) return
          refreshAudioRouting()
        }
      }
      audioDeviceCallback = callback
      audioManager?.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
    }.onFailure { Log.w(TAG, "AudioDeviceCallback register warning: ${it.message}") }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && audioManager != null) {
      runCatching {
        val listener = AudioManager.OnCommunicationDeviceChangedListener { device ->
          if (isReleased || (desiredChannelName == null && captureJob?.isActive != true)) return@OnCommunicationDeviceChangedListener
          if (device == null || device.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE) {
            refreshAudioRouting()
          }
        }
        communicationDeviceChangedListener = listener
        audioManager.addOnCommunicationDeviceChangedListener(agoraExecutor, listener)
      }.onFailure { Log.w(TAG, "CommDeviceListener register warning: ${it.message}") }
    }

    runCatching {
      val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
          if (isReleased || (desiredChannelName == null && captureJob?.isActive != true)) return
          when (intent?.action) {
            AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED -> {
              val state = intent.getIntExtra(
                AudioManager.EXTRA_SCO_AUDIO_STATE,
                AudioManager.SCO_AUDIO_STATE_DISCONNECTED,
              )
              if (state == AudioManager.SCO_AUDIO_STATE_CONNECTED) {
                _activeAudioRoute.value = AudioOutputRoute.BLUETOOTH
              } else if (state == AudioManager.SCO_AUDIO_STATE_DISCONNECTED) {
                refreshAudioRouting()
              }
            }
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED,
            AudioManager.ACTION_HEADSET_PLUG -> {
              refreshAudioRouting()
            }
          }
        }
      }
      val filter = IntentFilter().apply {
        addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
        addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
        addAction(AudioManager.ACTION_HEADSET_PLUG)
      }
      bluetoothRoutingReceiver = receiver
      ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }.onFailure { Log.w(TAG, "Bluetooth BroadcastReceiver register warning: ${it.message}") }
  }

  private fun unregisterAudioRoutingListeners() {
    if (!routingListenersRegistered) return
    routingListenersRegistered = false
    val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    audioDeviceCallback?.let { cb ->
      runCatching { audioManager?.unregisterAudioDeviceCallback(cb) }
    }
    audioDeviceCallback = null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val listener = communicationDeviceChangedListener as? AudioManager.OnCommunicationDeviceChangedListener
      if (listener != null) {
        runCatching { audioManager?.removeOnCommunicationDeviceChangedListener(listener) }
      }
    }
    communicationDeviceChangedListener = null
    bluetoothRoutingReceiver?.let { rx ->
      runCatching { appContext.unregisterReceiver(rx) }
    }
    bluetoothRoutingReceiver = null
  }

  private fun resetAudioManagerRouting() {
    runCatching {
      val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching { audioManager.clearCommunicationDevice() }
      }
      @Suppress("DEPRECATION")
      runCatching { audioManager.stopBluetoothSco() }
      @Suppress("DEPRECATION")
      audioManager.isBluetoothScoOn = false
      @Suppress("DEPRECATION")
      audioManager.isSpeakerphoneOn = false
      audioManager.mode = AudioManager.MODE_NORMAL
    }
  }

  private fun applySpeakerOutputAndRouting(engine: RtcEngine? = rtcEngine) {
    val speakerOn = currentSpeakerEnabled
    runCatching {
      val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
      val outputDevices = runCatching {
        audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.toList().orEmpty()
      }.getOrDefault(emptyList())
      val commDevices = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching { audioManager?.availableCommunicationDevices.orEmpty() }.getOrDefault(emptyList())
      } else {
        emptyList()
      }

      val preferredRoute = resolvePreferredAudioRoute(
        outputDeviceTypes = outputDevices.map { it.type },
        communicationDeviceTypes = commDevices.map { it.type },
      )
      _activeAudioRoute.value = preferredRoute

      // Set default fallback to main loudspeaker (never earpiece) when no BT/wired headset is connected.
      engine?.setDefaultAudioRoutetoSpeakerphone(true)
      audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION

      when (preferredRoute) {
        AudioOutputRoute.BLUETOOTH -> {
          engine?.setEnableSpeakerphone(false)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && audioManager != null) {
            val targetType = selectPreferredCommunicationDeviceType(commDevices.map { it.type })
            val btCommDevice = targetType?.let { type ->
              if (type in BLUETOOTH_COMM_DEVICE_TYPES) commDevices.firstOrNull { it.type == type } else null
            }
            if (btCommDevice != null) {
              if (audioManager.communicationDevice?.id != btCommDevice.id) {
                audioManager.setCommunicationDevice(btCommDevice)
              }
              engine?.setRouteInCommunicationMode(Constants.AUDIO_ROUTE_BLUETOOTH_DEVICE_HFP)
            } else {
              // Output-only Bluetooth (e.g., A2DP speaker without HFP mic)
              runCatching { audioManager.clearCommunicationDevice() }
              engine?.setRouteInCommunicationMode(Constants.AUDIO_ROUTE_BLUETOOTH_DEVICE_A2DP)
            }
          } else {
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = false
            val hasScoDevice = outputDevices.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
            if (hasScoDevice && hasBluetoothAudioPermission(appContext)) {
              @Suppress("DEPRECATION")
              audioManager?.isBluetoothScoOn = true
              @Suppress("DEPRECATION")
              runCatching { audioManager?.startBluetoothSco() }
              engine?.setRouteInCommunicationMode(Constants.AUDIO_ROUTE_BLUETOOTH_DEVICE_HFP)
            } else {
              engine?.setRouteInCommunicationMode(Constants.AUDIO_ROUTE_BLUETOOTH_DEVICE_A2DP)
            }
          }
        }
        AudioOutputRoute.WIRED_HEADSET -> {
          engine?.setEnableSpeakerphone(false)
          val isUsbHeadset = (commDevices + outputDevices).any { it.type == AudioDeviceInfo.TYPE_USB_HEADSET }
          engine?.setRouteInCommunicationMode(
            if (isUsbHeadset) Constants.AUDIO_ROUTE_USB_HEADSET else Constants.AUDIO_ROUTE_HEADSET
          )
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && audioManager != null) {
            val wiredCommDevice = commDevices.firstOrNull { it.type in WIRED_HEADSET_DEVICE_TYPES }
            if (wiredCommDevice != null && audioManager.communicationDevice?.id != wiredCommDevice.id) {
              audioManager.setCommunicationDevice(wiredCommDevice)
            }
          } else {
            @Suppress("DEPRECATION")
            runCatching { audioManager?.stopBluetoothSco() }
            @Suppress("DEPRECATION")
            audioManager?.isBluetoothScoOn = false
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = false
          }
        }
        AudioOutputRoute.SPEAKERPHONE -> {
          engine?.setEnableSpeakerphone(true)
          engine?.setRouteInCommunicationMode(Constants.AUDIO_ROUTE_SPEAKERPHONE)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && audioManager != null) {
            val speakerCommDevice = commDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            if (speakerCommDevice != null) {
              if (audioManager.communicationDevice?.id != speakerCommDevice.id) {
                audioManager.setCommunicationDevice(speakerCommDevice)
              }
            } else {
              runCatching { audioManager.clearCommunicationDevice() }
              @Suppress("DEPRECATION")
              audioManager.isSpeakerphoneOn = true
            }
          } else {
            @Suppress("DEPRECATION")
            runCatching { audioManager?.stopBluetoothSco() }
            @Suppress("DEPRECATION")
            audioManager?.isBluetoothScoOn = false
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = true
          }
        }
      }

      // When muted (speakerOn=false), silence ALL incoming remote streams + local music playout completely!
      engine?.muteAllRemoteAudioStreams(!speakerOn)
      engine?.adjustPlaybackSignalVolume(if (speakerOn) 100 else 0)
      if (isMusicMixingActive) {
        engine?.adjustAudioMixingPublishVolume(currentMusicVolumePercent)
        engine?.adjustAudioMixingPlayoutVolume(if (speakerOn) currentMusicVolumePercent else 0)
      }
      engine?.enableInEarMonitoring(speakerOn && monitorLoopbackEnabled)
    }.onFailure { Log.w(TAG, "Speaker/Bluetooth routing warning: ${it.message}") }
  }

  @SuppressLint("MissingPermission")
  fun startCapture() {
    if (isAgoraConfigured) {
      updateSeatPublishState(isSeated = true, isMuted = false)
      return
    }
    if (captureJob?.isActive == true) return
    registerAudioRoutingListeners()
    applySpeakerOutputAndRouting(null)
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
    routeVerifyJob?.cancel()
    routeVerifyJob = null
    desiredChannelName = null
    currentIsBroadcaster = false
    currentBroadcasterMuted = true
    isMusicMixingActive = false
    _isAgoraConnected.value = false
    unregisterAudioRoutingListeners()
    resetAudioManagerRouting()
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

  internal enum class AudioOutputRoute {
    BLUETOOTH,
    WIRED_HEADSET,
    SPEAKERPHONE,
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

  data class MicAudioTuning(
    val micBoostPercent: Int = 100,
    val bassDb: Int = 0,
    val midDb: Int = 0,
    val trebleDb: Int = 0,
    val echoEnabled: Boolean = false,
    val voicePriorityMax: Boolean = false,
  ) {
    fun sanitized(): MicAudioTuning = copy(
      micBoostPercent = micBoostPercent.coerceIn(MIN_MIC_BOOST_PERCENT, MAX_MIC_BOOST_PERCENT),
      bassDb = bassDb.coerceIn(MIN_EQ_DB, MAX_EQ_DB),
      midDb = midDb.coerceIn(MIN_EQ_DB, MAX_EQ_DB),
      trebleDb = trebleDb.coerceIn(MIN_EQ_DB, MAX_EQ_DB),
    )

    companion object {
      const val MIN_MIC_BOOST_PERCENT = 50
      const val MAX_MIC_BOOST_PERCENT = 400
      const val MIN_EQ_DB = -15
      const val MAX_EQ_DB = 15

      val NORMAL = MicAudioTuning()
      val DEEP_BASS = MicAudioTuning(
        micBoostPercent = 180,
        bassDb = 10,
        midDb = 1,
        trebleDb = 2,
        echoEnabled = false,
        voicePriorityMax = false,
      )
      val CRYSTAL = MicAudioTuning(
        micBoostPercent = 210,
        bassDb = 2,
        midDb = 5,
        trebleDb = 10,
        echoEnabled = false,
        voicePriorityMax = false,
      )
      val PRO_BOOST = MicAudioTuning(
        micBoostPercent = 350,
        bassDb = 6,
        midDb = 4,
        trebleDb = 7,
        echoEnabled = false,
        voicePriorityMax = true,
      )
    }
  }

  internal companion object {
    const val TAG = "VoiceAudioEngine"
    const val MIC_TUNING_PREFS_NAME = "swarroom_mic_tuning"
    const val KEY_MIC_BOOST = "mic_boost_percent"
    const val KEY_MIC_BASS = "mic_bass_db"
    const val KEY_MIC_MID = "mic_mid_db"
    const val KEY_MIC_TREBLE = "mic_treble_db"
    const val KEY_MIC_ECHO = "mic_echo_enabled"
    const val KEY_MIC_PRIORITY_MAX = "mic_priority_max"
    const val VOICE_CHAT_MIN_BITRATE_KBPS = 16
    const val VOICE_CHAT_MAX_BITRATE_KBPS = 24
    const val VOICE_CHAT_TARGET_BITRATE_BPS = 20_000
    const val MUSIC_MIX_TARGET_BITRATE_BPS = 24_000
    const val USES_AI_VOICE_AGENT = false

    private const val TYPE_BLE_HEADSET_COMPAT = 26
    private const val TYPE_BLE_SPEAKER_COMPAT = 27
    private const val TYPE_HEARING_AID_COMPAT = 23
    private const val TYPE_USB_HEADSET_COMPAT = 22

    private val BLUETOOTH_COMM_DEVICE_TYPES = setOf(
      TYPE_BLE_HEADSET_COMPAT,
      AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
      TYPE_HEARING_AID_COMPAT,
      TYPE_BLE_SPEAKER_COMPAT,
    )

    private val BLUETOOTH_OUTPUT_DEVICE_TYPES = BLUETOOTH_COMM_DEVICE_TYPES + setOf(
      AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    )

    private val WIRED_HEADSET_DEVICE_TYPES = setOf(
      TYPE_USB_HEADSET_COMPAT,
      AudioDeviceInfo.TYPE_WIRED_HEADSET,
      AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    )

    private val COMMUNICATION_PRIORITY_ORDER = listOf(
      TYPE_BLE_HEADSET_COMPAT,
      AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
      TYPE_HEARING_AID_COMPAT,
      TYPE_BLE_SPEAKER_COMPAT,
      TYPE_USB_HEADSET_COMPAT,
      AudioDeviceInfo.TYPE_WIRED_HEADSET,
      AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
      AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
    )

    fun resolvePreferredAudioRoute(
      outputDeviceTypes: Collection<Int>,
      communicationDeviceTypes: Collection<Int> = emptyList(),
    ): AudioOutputRoute {
      val hasBluetooth = communicationDeviceTypes.any { it in BLUETOOTH_COMM_DEVICE_TYPES } ||
        outputDeviceTypes.any { it in BLUETOOTH_OUTPUT_DEVICE_TYPES }
      if (hasBluetooth) return AudioOutputRoute.BLUETOOTH

      val hasWired = communicationDeviceTypes.any { it in WIRED_HEADSET_DEVICE_TYPES } ||
        outputDeviceTypes.any { it in WIRED_HEADSET_DEVICE_TYPES }
      if (hasWired) return AudioOutputRoute.WIRED_HEADSET

      return AudioOutputRoute.SPEAKERPHONE
    }

    fun selectPreferredCommunicationDeviceType(availableDeviceTypes: Collection<Int>): Int? {
      return COMMUNICATION_PRIORITY_ORDER.firstOrNull { it in availableDeviceTypes }
    }

    fun hasBluetoothAudioPermission(context: Context): Boolean {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
      return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.BLUETOOTH_CONNECT,
      ) == PackageManager.PERMISSION_GRANTED
    }

    fun isBluetoothAudioDeviceConnected(context: Context): Boolean {
      val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
      val outputs = runCatching { audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.type } }
        .getOrDefault(emptyList())
      val comm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching { audioManager.availableCommunicationDevices.map { it.type } }.getOrDefault(emptyList())
      } else {
        emptyList()
      }
      return resolvePreferredAudioRoute(outputs, comm) == AudioOutputRoute.BLUETOOTH
    }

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
      micBoostPercent: Int = 100,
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
      val safeBoost = micBoostPercent.coerceIn(
        MicAudioTuning.MIN_MIC_BOOST_PERCENT,
        MicAudioTuning.MAX_MIC_BOOST_PERCENT,
      )
      return AudioPublishPolicy(
        clientRoleBroadcaster = true,
        publishMicrophoneTrack = shouldPublishAudio,
        enableLocalAudio = shouldPublishAudio,
        muteLocalAudioStream = !shouldPublishAudio,
        recordingSignalVolume = if (micUnmuted) safeBoost else 0,
        isMicCapturing = micUnmuted,
      )
    }
  }
}
