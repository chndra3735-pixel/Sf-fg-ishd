package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.SeatCleanupService
import com.example.SeatPresenceTracker
import com.example.audio.DeviceMusicScanner
import com.example.audio.DeviceMusicTrack
import com.example.audio.RoomMusicPlayer
import com.example.audio.RoomMusicState
import com.example.audio.VoiceAudioEngine
import com.example.data.model.AdminCoinGrantSummary
import com.example.data.model.AdminLevelUpdateSummary
import com.example.data.model.AdminTestResetSummary
import com.example.data.model.BlockedUserRecord
import com.example.data.model.Conversation
import com.example.data.model.CpLevelTierConfig
import com.example.data.model.CpRelationship
import com.example.data.model.DiamondExchangeResult
import com.example.data.model.DirectMessage
import com.example.data.model.EmojiCatalogItem
import com.example.data.model.GiftCatalogItem
import com.example.data.model.GiftEvent
import com.example.data.model.LevelTierConfig
import com.example.data.model.MomentPost
import com.example.data.model.RechargeAgentRecord
import com.example.data.model.RechargeScreenshotReceipt
import com.example.data.model.RocketLaunchEvent
import com.example.data.model.RocketTierConfig
import com.example.data.model.RoomKickLog
import com.example.data.model.RoomMessage
import com.example.data.model.RoomPresenceMember
import com.example.data.model.RoomRocketState
import com.example.data.model.RoomSeat
import com.example.data.model.SvipRechargeRecord
import com.example.data.model.SvipSystem
import com.example.data.model.SvipTierConfig
import com.example.data.model.SwarCatalogDefaults
import com.example.data.model.SwarUserIdentity
import com.example.data.model.UserActivityLog
import com.example.data.model.UserAuditProfile
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.data.model.WalletRechargePack
import java.io.File
import com.example.data.repository.AppUpdateInfo
import com.example.data.repository.AuditDateLocationHelper
import com.example.data.repository.CapturedLocationResult
import com.example.data.repository.GitHubUpdateChecker
import com.example.data.repository.LocalCacheStats
import com.example.data.repository.LocalMediaCacheManager
import com.example.data.repository.MediaCompressor
import com.example.data.repository.RoomMessagesSnapshot
import com.example.data.repository.RoomPresenceSnapshot
import com.example.data.repository.SupabaseNetworkClient
import com.example.data.repository.SupabaseStorageRepository
import com.example.data.repository.SwarRoomRepository
import com.example.data.repository.VideoLinkResolution
import com.example.data.repository.VideoLinkResolver
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

private data class RoomSessionClockState(
  val activeRoomId: String?,
  val joinedAtMs: Long,
  val offsetMs: Long,
  val hasCalibration: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SwarRoomViewModel(
  private val repository: SwarRoomRepository,
  private val supabaseStorage: SupabaseStorageRepository,
  private val audioEngine: VoiceAudioEngine,
  val currentUserId: String,
  private val initialDisplayName: String,
  private val initialAvatarUrl: String,
  val currentUserEmail: String = "",
  val isEmailVerified: Boolean = false,
  private val appContext: Context? = null,
) : ViewModel() {

  val isAdminUser: Boolean =
    currentUserEmail.equals(ADMIN_EMAIL, ignoreCase = true) && isEmailVerified

  private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val events: SharedFlow<String> = _events.asSharedFlow()

  private val _isUploadingMedia = MutableStateFlow(false)
  val isUploadingMedia: StateFlow<Boolean> = _isUploadingMedia.asStateFlow()

  private val _giftUploadError = MutableStateFlow<String?>(null)
  val giftUploadError: StateFlow<String?> = _giftUploadError.asStateFlow()

  fun clearGiftUploadError() {
    _giftUploadError.value = null
  }

  private val _emojiUploadError = MutableStateFlow<String?>(null)
  val emojiUploadError: StateFlow<String?> = _emojiUploadError.asStateFlow()

  private val _isRechargingCoins = MutableStateFlow(false)
  val isRechargingCoins: StateFlow<Boolean> = _isRechargingCoins.asStateFlow()

  private val _isExchangingDiamonds = MutableStateFlow(false)
  val isExchangingDiamonds: StateFlow<Boolean> = _isExchangingDiamonds.asStateFlow()

  private val _lastDiamondExchange = MutableStateFlow<DiamondExchangeResult?>(null)
  val lastDiamondExchange: StateFlow<DiamondExchangeResult?> = _lastDiamondExchange.asStateFlow()

  fun clearLastDiamondExchange() {
    _lastDiamondExchange.value = null
  }

  fun clearEmojiUploadError() {
    _emojiUploadError.value = null
  }

  val isSupabaseConfigured: Boolean
    get() = supabaseStorage.isConfigured()

  val userProfile: StateFlow<UiState<UserProfile?>> =
    repository.observeUserProfile(currentUserId)
      .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
      .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "प्रोफ़ाइल लोड नहीं हो सकी"))) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

  val ownAuditProfile: StateFlow<UiState<UserAuditProfile?>> =
    repository.observeOwnAuditProfile(currentUserId)
      .map<UserAuditProfile?, UiState<UserAuditProfile?>> { UiState.Success(it) }
      .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "ऑडिट प्रोफ़ाइल लोड नहीं हो सकी"))) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

  val adminAuditProfiles: StateFlow<List<UserAuditProfile>> =
    if (isAdminUser) {
      repository.observeAllAuditProfilesAsAdmin().catch { emit(emptyList()) }
    } else {
      flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  val adminActivityLogs: StateFlow<List<UserActivityLog>> =
    if (isAdminUser) {
      repository.observeAllActivityLogsAsAdmin().catch { emit(emptyList()) }
    } else {
      flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  val adminRechargeReceipts: StateFlow<List<RechargeScreenshotReceipt>> =
    if (isAdminUser) {
      repository.observeRechargeReceiptsAsAdmin().catch { emit(emptyList()) }
    } else {
      flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  val myRechargeReceipts: StateFlow<List<RechargeScreenshotReceipt>> =
    repository.observeMyRechargeReceipts(currentUserId)
      .catch { emit(emptyList()) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  private val _isUploadingRechargeScreenshot = MutableStateFlow(false)
  val isUploadingRechargeScreenshot: StateFlow<Boolean> = _isUploadingRechargeScreenshot.asStateFlow()

  private val _lastUploadedReceipt = MutableStateFlow<RechargeScreenshotReceipt?>(null)
  val lastUploadedReceipt: StateFlow<RechargeScreenshotReceipt?> = _lastUploadedReceipt.asStateFlow()

  fun clearLastUploadedReceipt() {
    _lastUploadedReceipt.value = null
  }

  private val _isSyncingCanonicalAccount = MutableStateFlow(
    SwarUserIdentity.isValidNormalizedEmail(currentUserEmail) && isEmailVerified
  )
  val isSyncingCanonicalAccount: StateFlow<Boolean> = _isSyncingCanonicalAccount.asStateFlow()

  private val _isSubmittingOnboarding = MutableStateFlow(false)
  val isSubmittingOnboarding: StateFlow<Boolean> = _isSubmittingOnboarding.asStateFlow()

  private val _isPurgingExpiredLogs = MutableStateFlow(false)
  val isPurgingExpiredLogs: StateFlow<Boolean> = _isPurgingExpiredLogs.asStateFlow()

  private val _isGrantingAdminCoins = MutableStateFlow(false)
  val isGrantingAdminCoins: StateFlow<Boolean> = _isGrantingAdminCoins.asStateFlow()

  private val _lastAdminCoinGrant = MutableStateFlow<AdminCoinGrantSummary?>(null)
  val lastAdminCoinGrant: StateFlow<AdminCoinGrantSummary?> = _lastAdminCoinGrant.asStateFlow()

  private val _isUpdatingAdminLevel = MutableStateFlow(false)
  val isUpdatingAdminLevel: StateFlow<Boolean> = _isUpdatingAdminLevel.asStateFlow()

  private val _lastAdminLevelUpdate = MutableStateFlow<AdminLevelUpdateSummary?>(null)
  val lastAdminLevelUpdate: StateFlow<AdminLevelUpdateSummary?> = _lastAdminLevelUpdate.asStateFlow()

  private val _isRecordingSvipRecharge = MutableStateFlow(false)
  val isRecordingSvipRecharge: StateFlow<Boolean> = _isRecordingSvipRecharge.asStateFlow()

  private val _protectedAdminUids = MutableStateFlow<Set<String>>(emptySet())
  val protectedAdminUids: StateFlow<Set<String>> = _protectedAdminUids.asStateFlow()

  private val _isRechargeAgent = MutableStateFlow(false)
  val isRechargeAgent: StateFlow<Boolean> = _isRechargeAgent.asStateFlow()

  private val _rechargeAgents = MutableStateFlow<List<RechargeAgentRecord>>(emptyList())
  val rechargeAgents: StateFlow<List<RechargeAgentRecord>> = _rechargeAgents.asStateFlow()

  private val _isUpdatingRechargeAgent = MutableStateFlow(false)
  val isUpdatingRechargeAgent: StateFlow<Boolean> = _isUpdatingRechargeAgent.asStateFlow()

  private val _isClaimingSvipReward = MutableStateFlow(false)
  val isClaimingSvipReward: StateFlow<Boolean> = _isClaimingSvipReward.asStateFlow()

  private var lastSettledSvipTuple: Triple<Long, Long, Long>? = null

  val svipRecharges: StateFlow<List<SvipRechargeRecord>> =
    repository.observeMySvipRecharges()
      .catch { emit(emptyList()) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  private val _isResettingTestData = MutableStateFlow(false)
  val isResettingTestData: StateFlow<Boolean> = _isResettingTestData.asStateFlow()

  private val _lastAdminResetSummary = MutableStateFlow<AdminTestResetSummary?>(null)
  val lastAdminResetSummary: StateFlow<AdminTestResetSummary?> = _lastAdminResetSummary.asStateFlow()

  private val _isEntryVideoMuted = MutableStateFlow(false)
  val isEntryVideoMuted: StateFlow<Boolean> = _isEntryVideoMuted.asStateFlow()

  private val _isServerSaverEnabled = MutableStateFlow(true)
  val isServerSaverEnabled: StateFlow<Boolean> = _isServerSaverEnabled.asStateFlow()

  private val _localCacheStats = MutableStateFlow(LocalCacheStats())
  val localCacheStats: StateFlow<LocalCacheStats> = _localCacheStats.asStateFlow()

  private val _isClearingCache = MutableStateFlow(false)
  val isClearingCache: StateFlow<Boolean> = _isClearingCache.asStateFlow()

  // --- CP / Best-Friend Partner Linking & Progression ---
  val myCpLinks: StateFlow<List<CpRelationship>> =
    repository.observeMyCpLinks()
      .catch { emit(emptyList()) }
      .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val acceptedCpLinks: StateFlow<List<CpRelationship>> =
    repository.observeAcceptedCpLinks()
      .catch { emit(emptyList()) }
      .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val activeCpLink: StateFlow<CpRelationship?> =
    myCpLinks.map { list -> list.firstOrNull { it.status == "accepted" } }
      .stateIn(viewModelScope, SharingStarted.Eagerly, null)

  val incomingCpRequests: StateFlow<List<CpRelationship>> =
    myCpLinks.map { list ->
      list.filter { it.status == "pending" && it.recipientUid == currentUserId }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val outgoingCpRequests: StateFlow<List<CpRelationship>> =
    myCpLinks.map { list ->
      list.filter { it.status == "pending" && it.requesterUid == currentUserId }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  private val _isSubmittingCpAction = MutableStateFlow(false)
  val isSubmittingCpAction: StateFlow<Boolean> = _isSubmittingCpAction.asStateFlow()

  val rooms: StateFlow<UiState<List<VoiceRoom>>> =
    repository.observePublicRooms()
      .map<List<VoiceRoom>, UiState<List<VoiceRoom>>> { UiState.Success(it) }
      .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "वॉइस रूम लोड नहीं हो सके"))) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

  val moments: StateFlow<UiState<List<MomentPost>>> =
    repository.observeMoments()
      .map<List<MomentPost>, UiState<List<MomentPost>>> { UiState.Success(it) }
      .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "मोमेंट्स लोड नहीं हो सके"))) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

  private val blockPrefs by lazy {
    appContext?.applicationContext?.getSharedPreferences("swarroom_blocks_$currentUserId", Context.MODE_PRIVATE)
  }

  private val _localBlockedUserIds = MutableStateFlow<Set<String>>(emptySet())

  private val firestoreBlockedUsers: StateFlow<List<BlockedUserRecord>> =
    repository.observeMyBlockedUsers()
      .catch { emit(emptyList()) }
      .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val blockedUserIds: StateFlow<Set<String>> =
    combine(_localBlockedUserIds, firestoreBlockedUsers) { local, remote ->
      local + remote.mapNotNull { it.blockedUid.takeIf(String::isNotBlank) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

  val blockedByUserIds: StateFlow<Set<String>> =
    repository.observeUsersBlockingMe()
      .catch { emit(emptySet()) }
      .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

  private val recentRoomPrefs by lazy {
    appContext?.applicationContext?.getSharedPreferences("swarroom_recent_rooms_$currentUserId", Context.MODE_PRIVATE)
  }

  private val _followedUserIds = MutableStateFlow<Set<String>>(emptySet())
  val followedUserIds: StateFlow<Set<String>> = _followedUserIds.asStateFlow()

  private val _recentRoomIds = MutableStateFlow<List<String>>(emptyList())
  val recentRoomIds: StateFlow<List<String>> = _recentRoomIds.asStateFlow()

  private val _memberProfiles = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
  val memberProfiles: StateFlow<Map<String, UserProfile>> = _memberProfiles.asStateFlow()

  val blockedUsers: StateFlow<List<BlockedUserRecord>> =
    combine(firestoreBlockedUsers, _localBlockedUserIds, _memberProfiles) { remote, localIds, profiles ->
      val byUid = LinkedHashMap<String, BlockedUserRecord>()
      remote.forEach { rec ->
        if (rec.blockedUid.isNotBlank()) {
          val prof = profiles[rec.blockedUid]
          byUid[rec.blockedUid] = rec.copy(
            blockedName = rec.blockedName.ifBlank { prof?.displayName.orEmpty().ifBlank { "यूज़र" } },
            blockedAvatarUrl = rec.blockedAvatarUrl.ifBlank { prof?.avatarUrl.orEmpty() },
            blockedNumericId = rec.blockedNumericId.ifBlank { SwarUserIdentity.numericIdForUid(rec.blockedUid) },
          )
        }
      }
      localIds.forEach { uid ->
        if (uid.isNotBlank() && uid !in byUid) {
          val prof = profiles[uid]
          byUid[uid] = BlockedUserRecord(
            id = "${currentUserId}_$uid",
            blockerUid = currentUserId,
            blockedUid = uid,
            blockedName = prof?.displayName.orEmpty().ifBlank { "यूज़र" },
            blockedAvatarUrl = prof?.avatarUrl.orEmpty(),
            blockedNumericId = SwarUserIdentity.numericIdForUid(uid),
          )
        }
      }
      byUid.values.toList()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val conversations: StateFlow<UiState<List<Conversation>>> =
    combine(
      repository.observeConversations(),
      blockedUserIds,
    ) { list, blocked ->
      list.filter { convo ->
        val otherUids = convo.participantUids.filter { it != currentUserId }
        otherUids.none { it in blocked }
      }
    }
      .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
      .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "संदेश लोड नहीं हो सके"))) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

  private val catalogHiddenPrefs by lazy {
    appContext?.applicationContext?.getSharedPreferences("swarroom_catalog_hidden_$currentUserId", Context.MODE_PRIVATE)
  }

  private val _hiddenEmojiIds = MutableStateFlow<Set<String>>(emptySet())

  private val _hiddenGiftIds = MutableStateFlow<Set<String>>(emptySet())

  // --- Emoji & Gift Catalogs (built-in 4 categories + admin-uploaded Firestore items) ---
  val emojiCatalog: StateFlow<List<EmojiCatalogItem>> =
    combine(
      repository.observeEmojiCatalog().catch { emit(emptyList()) },
      _hiddenEmojiIds,
    ) { remote, hiddenIds ->
      (remote.reversed() + SwarCatalogDefaults.builtInEmojis).filterNot { it.id in hiddenIds }
    }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SwarCatalogDefaults.builtInEmojis)

  val giftCatalog: StateFlow<List<GiftCatalogItem>> =
    combine(
      repository.observeGiftCatalog().catch { emit(emptyList()) },
      _hiddenGiftIds,
    ) { remote, hiddenIds ->
      (remote.reversed() + SwarCatalogDefaults.builtInGifts).filterNot { it.id in hiddenIds }
    }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SwarCatalogDefaults.builtInGifts)

  // --- Per-Level Rewards (Entry Video, Animated Frame, Coins Bonus, Profile Badge) ---
  val levelConfigs: StateFlow<Map<Int, LevelTierConfig>> =
    repository.observeLevelConfigs()
      .catch { emit(emptyMap()) }
      .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

  // --- 20-Level CP Cards Rewards & Seat Heart-Collision Configs ---
  val cpLevelConfigs: StateFlow<Map<Int, CpLevelTierConfig>> =
    repository.observeCpLevelConfigs()
      .catch { emit(emptyMap()) }
      .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

  // --- 5-Tier Rocket Reward Frame Link Configs (Admin managed) ---
  val rocketTierConfigs: StateFlow<Map<Int, RocketTierConfig>> =
    repository.observeRocketTierConfigs()
      .catch { emit(emptyMap()) }
      .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

  // --- SVIP 1..5 Frame & Badge ("ब्याज") Configs (Admin managed) ---
  val svipConfigs: StateFlow<Map<Int, SvipTierConfig>> =
    repository.observeSvipConfigs()
      .catch { emit(emptyMap()) }
      .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

  private val _claimedLevelTiers = MutableStateFlow<Set<Int>>(emptySet())
  val claimedLevelTiers: StateFlow<Set<Int>> = _claimedLevelTiers.asStateFlow()
  private var hasLoadedLevelClaims = false
  private val claimingTiersInFlight = mutableSetOf<Int>()
  private var lastRemoteGiftSnapshot: Map<String, GiftCatalogItem> = emptyMap()

  // --- GitHub Release Auto-Update State ---
  private val updatePrefs by lazy {
    appContext?.applicationContext?.getSharedPreferences("swarroom_updates", Context.MODE_PRIVATE)
  }

  private val _configuredGithubRepo = MutableStateFlow(
    GitHubUpdateChecker.extractRepoSlug(BuildConfig.GITHUB_REPO).orEmpty()
  )
  val configuredGithubRepo: StateFlow<String> = _configuredGithubRepo.asStateFlow()

  private val _appUpdateInfo = MutableStateFlow<AppUpdateInfo?>(null)
  val appUpdateInfo: StateFlow<AppUpdateInfo?> = _appUpdateInfo.asStateFlow()

  private val _isCheckingUpdate = MutableStateFlow(false)
  val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

  private val _updateCheckError = MutableStateFlow<String?>(null)
  val updateCheckError: StateFlow<String?> = _updateCheckError.asStateFlow()

  private val _dismissedUpdateTag = MutableStateFlow<String?>(null)
  val showUpdatePrompt: StateFlow<Boolean> =
    combine(_appUpdateInfo, _dismissedUpdateTag) { info, dismissed ->
      info != null && info.hasUpdate && info.latestVersionTag != dismissed
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)
  private var lastAutoCheckedRepo: String = ""

  // --- Global Gift Marquee & Full-Screen Gift Playback ---
  private val _latestMarqueeGift = MutableStateFlow<GiftEvent?>(null)
  val latestMarqueeGift: StateFlow<GiftEvent?> = _latestMarqueeGift.asStateFlow()

  private val _activeFullScreenGift = MutableStateFlow<GiftEvent?>(null)
  val activeFullScreenGift: StateFlow<GiftEvent?> = _activeFullScreenGift.asStateFlow()

  private val seenGiftEventIds = mutableSetOf<String>()
  private val seenMarqueeEventIds = mutableSetOf<String>()
  private val confirmedRemoteGiftEventIds = mutableSetOf<String>()
  private val latestRoomRemoteEventIds = mutableSetOf<String>()
  private val pendingGiftQueue = ArrayDeque<GiftEvent>()
  private var pendingMarqueeGift: GiftEvent? = null
  private var initialGiftSnapshotHandled = false
  private var activeRoomVisitToken = 0L
  private var handledInitialRoomSnapshotToken = -1L

  val myReceivedGifts: StateFlow<List<GiftEvent>> =
    repository.observeReceivedGiftsForUser(currentUserId)
      .catch { emit(emptyList()) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  private val _userReceivedGiftsMap = MutableStateFlow<Map<String, List<GiftEvent>>>(emptyMap())
  val userReceivedGiftsMap: StateFlow<Map<String, List<GiftEvent>>> = _userReceivedGiftsMap.asStateFlow()

  // --- Active Voice Room ---
  private val _activeRoomId = MutableStateFlow<String?>(null)
  val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

  @Volatile
  private var activeVisitLogId: String? = null

  @Volatile
  private var activeVisitEnteredAtMs: Long = 0L

  private var heartbeatTickCount: Int = 0

  private val _roomJoinedAtMs = MutableStateFlow(0L)
  private val _presenceClockMs = MutableStateFlow(System.currentTimeMillis())
  private val _serverClockOffsetMs = MutableStateFlow(0L)
  private val _hasServerClockCalibration = MutableStateFlow(false)
  private val _presenceReadyForVisitToken = MutableStateFlow(-1L)

  @Volatile
  private var serverClockOffsetMs: Long = 0L

  @Volatile
  private var hasServerClockCalibration: Boolean = false

  @Volatile
  private var sawValidatedInternet: Boolean = false

  private var registeredConnectivityManager: ConnectivityManager? = null
  private var registeredNetworkCallback: ConnectivityManager.NetworkCallback? = null

  private val _isRoomMinimized = MutableStateFlow(false)
  val isRoomMinimized: StateFlow<Boolean> = _isRoomMinimized.asStateFlow()

  val activeRoom: StateFlow<VoiceRoom?> =
    _activeRoomId.flatMapLatest { roomId ->
      if (roomId == null) flowOf(null)
      else repository.observeRoom(roomId).catch { emit(null) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

  val activeRoomSeats: StateFlow<List<RoomSeat>> =
    _activeRoomId.flatMapLatest { roomId ->
      if (roomId == null) flowOf(emptyList())
      else repository.observeRoomSeats(roomId).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  private val rawRoomPresenceSnapshot: StateFlow<RoomPresenceSnapshot> =
    _activeRoomId.flatMapLatest { roomId ->
      if (roomId == null) flowOf(RoomPresenceSnapshot())
      else repository.observeRoomPresenceSnapshot(roomId).catch { emit(RoomPresenceSnapshot(roomId = roomId)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RoomPresenceSnapshot())

  val activeRoomPresence: StateFlow<List<RoomPresenceMember>> =
    combine(
      rawRoomPresenceSnapshot,
      _presenceClockMs,
      blockedUserIds,
      _activeRoomId,
      _presenceReadyForVisitToken,
    ) { presSnap, clockNow, blocked, activeId, readyToken ->
      if (activeId == null || presSnap.roomId != activeId) {
        emptyList()
      } else {
        val ownDoc = presSnap.members.firstOrNull { it.userId == currentUserId }
        val canCalibrateFromOwnDoc = readyToken == activeRoomVisitToken &&
          !presSnap.isFromCache &&
          currentUserId !in presSnap.pendingWriteUserIds
        if (canCalibrateFromOwnDoc) {
          ownDoc?.lastSeenAt?.toDate()?.time?.let { ownServerMs ->
            val offset = ownServerMs - System.currentTimeMillis()
            serverClockOffsetMs = offset
            hasServerClockCalibration = true
            _serverClockOffsetMs.value = offset
            _hasServerClockCalibration.value = true
          }
        }
        val estimatedServerNow = clockNow + _serverClockOffsetMs.value
        presSnap.members.filter { member ->
          member.userId.isNotBlank() &&
            member.userId !in blocked &&
            (member.userId == currentUserId ||
              isTimestampFresh(member.lastSeenAt?.toDate()?.time, estimatedServerNow, PRESENCE_STALE_MS))
        }
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  private val roomSessionClockState = combine(
    _activeRoomId,
    _roomJoinedAtMs,
    _serverClockOffsetMs,
    _hasServerClockCalibration,
  ) { activeId, joinedAtMs, offsetMs, calibrated ->
    RoomSessionClockState(
      activeRoomId = activeId,
      joinedAtMs = joinedAtMs,
      offsetMs = offsetMs,
      hasCalibration = calibrated,
    )
  }

  val activeRoomMessages: StateFlow<List<RoomMessage>> =
    combine(
      _activeRoomId.flatMapLatest { roomId ->
        if (roomId == null) flowOf(RoomMessagesSnapshot())
        else repository.observeRoomMessagesSnapshot(roomId).catch { emit(RoomMessagesSnapshot(roomId = roomId)) }
      },
      blockedUserIds,
      activeRoomPresence,
      activeRoomSeats,
      roomSessionClockState,
    ) { msgSnap, blocked, livePresence, seats, clockState ->
      val activeId = clockState.activeRoomId
      if (activeId.isNullOrBlank() || msgSnap.roomId != activeId) {
        emptyList()
      } else {
        val liveUids = buildSet {
          add(currentUserId)
          livePresence.forEach { if (it.userId.isNotBlank()) add(it.userId) }
          seats.forEach { if (it.occupantUid.isNotBlank()) add(it.occupantUid) }
        }
        val effectiveJoinedAtMs = if (clockState.joinedAtMs > 0L && clockState.hasCalibration) {
          clockState.joinedAtMs + clockState.offsetMs
        } else {
          clockState.joinedAtMs
        }
        filterLiveRoomMessages(
          messages = msgSnap.messages,
          blockedUids = blocked,
          liveMemberUids = liveUids,
          roomJoinedAtMs = effectiveJoinedAtMs,
          pendingWriteIds = msgSnap.pendingWriteIds,
          localJoinedAtMs = clockState.joinedAtMs,
          isInitialCacheUnverified = !clockState.hasCalibration,
        )
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  // --- Active Direct Conversation ---
  private val _activeConversationId = MutableStateFlow<String?>(null)
  val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

  val activeDirectMessages: StateFlow<List<DirectMessage>> =
    _activeConversationId.flatMapLatest { convoId ->
      if (convoId == null) flowOf(emptyList())
      else repository.observeDirectMessages(convoId).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  // --- Live Voice Mic, Agora Audio & Room Music State ---
  val isAgoraConfigured: Boolean
    get() = audioEngine.isAgoraConfigured
  val isAgoraConnected: StateFlow<Boolean> = audioEngine.isAgoraConnected
  val agoraStatusText: StateFlow<String> = audioEngine.agoraStatusText
  val micAudioLevel: StateFlow<Float> = audioEngine.audioLevel
  val isLocalSpeaking: StateFlow<Boolean> = audioEngine.isSpeaking
  val isMicCapturing: StateFlow<Boolean> = audioEngine.isCapturing
  internal val activeAudioRoute: StateFlow<VoiceAudioEngine.AudioOutputRoute> = audioEngine.activeAudioRoute

  val micAudioTuning: StateFlow<VoiceAudioEngine.MicAudioTuning> = audioEngine.micAudioTuning

  fun refreshAudioRouting() {
    audioEngine.refreshAudioRouting()
  }

  fun updateMicAudioTuning(tuning: VoiceAudioEngine.MicAudioTuning) {
    audioEngine.updateMicAudioTuning(tuning)
  }

  fun resetMicAudioTuning() {
    audioEngine.resetMicAudioTuning()
    _events.tryEmit("माइक आवाज़ सेटिंग डिफ़ॉल्ट पर रीसेट हो गई।")
  }

  private val musicTreePrefs by lazy {
    appContext?.applicationContext?.getSharedPreferences("swarroom_music_trees", Context.MODE_PRIVATE)
  }

  private val _scannedMusicTracks = MutableStateFlow<List<DeviceMusicTrack>>(emptyList())
  val scannedMusicTracks: StateFlow<List<DeviceMusicTrack>> = _scannedMusicTracks.asStateFlow()

  private val _isScanningMusic = MutableStateFlow(false)
  val isScanningMusic: StateFlow<Boolean> = _isScanningMusic.asStateFlow()

  private val _hasScannedMusicOnce = MutableStateFlow(false)
  val hasScannedMusicOnce: StateFlow<Boolean> = _hasScannedMusicOnce.asStateFlow()

  private val roomMusicPlayer = RoomMusicPlayer(
    appContext = appContext,
    audioEngine = audioEngine,
    onTrackCompleted = { playNextScannedTrack() },
  )
  val roomMusicState: StateFlow<RoomMusicState> = roomMusicPlayer.state

  val activeRoomKickLogs: StateFlow<List<RoomKickLog>> =
    _activeRoomId.flatMapLatest { roomId ->
      if (roomId == null) flowOf(emptyList())
      else repository.observeRoomKickLogs(roomId).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  private val _rocketClockMs = MutableStateFlow(System.currentTimeMillis())
  val syncedClockNowMs: StateFlow<Long> =
    combine(_rocketClockMs, _serverClockOffsetMs) { clockMs, offsetMs ->
      clockMs + offsetMs
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), System.currentTimeMillis())

  private val rawRoomRocket: StateFlow<RoomRocketState?> =
    _activeRoomId.flatMapLatest { roomId ->
      if (roomId == null) flowOf(null)
      else repository.observeRoomRocket(roomId).catch { emit(null) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

  val activeRoomRocket: StateFlow<RoomRocketState?> =
    combine(rawRoomRocket, syncedClockNowMs) { rawRocket, nowMs ->
      SwarUserIdentity.effectiveRocketState(rawRocket, nowMs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

  private var lastRocketResetAttemptKey: Pair<String, Long>? = null

  private val _activeRocketLaunchEvent = MutableStateFlow<RocketLaunchEvent?>(null)
  val activeRocketLaunchEvent: StateFlow<RocketLaunchEvent?> = _activeRocketLaunchEvent.asStateFlow()

  private val seenRocketLaunchIds = mutableSetOf<String>()
  private val claimingRocketLaunchIds = mutableSetOf<String>()
  private var handledInitialRocketLaunchToken = -1L

  private val seenKickLogIds = mutableSetOf<String>()

  private val _isMicMuted = MutableStateFlow(true)
  val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

  private val _isSpeakerOn = MutableStateFlow(true)
  val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn.asStateFlow()

  private val _isMonitorLoopbackOn = MutableStateFlow(false)
  val isMonitorLoopbackOn: StateFlow<Boolean> = _isMonitorLoopbackOn.asStateFlow()

  @Volatile
  private var lastRoomActivityAtMs: Long = 0L

  val hasActiveVoiceSession: Boolean
    get() = _activeRoomId.value != null || audioEngine.hasActiveSession()

  init {
    SeatPresenceTracker.registerAudioDisconnect { audioEngine.leaveRoomVoice() }
    appContext?.let { ctx ->
      viewModelScope.launch(Dispatchers.IO) {
        runCatching {
          registerNetworkMonitor(ctx)
        }
        runCatching {
          _isEntryVideoMuted.value = LocalMediaCacheManager.isEntryVideoMuted(ctx)
          val blockedSet = blockPrefs?.getStringSet(KEY_BLOCKED_UIDS, emptySet())?.toSet().orEmpty()
          if (blockedSet.isNotEmpty()) {
            _localBlockedUserIds.update { it + blockedSet }
          }
          val savedRecent = recentRoomPrefs?.getString(KEY_RECENT_ROOM_IDS, "").orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(MAX_RECENT_ROOMS)
          if (savedRecent.isNotEmpty()) {
            _recentRoomIds.value = savedRecent
          }
          val hiddenEmojis = catalogHiddenPrefs?.getStringSet(KEY_HIDDEN_EMOJIS, emptySet())?.toSet().orEmpty()
          if (hiddenEmojis.isNotEmpty()) {
            _hiddenEmojiIds.update { it + hiddenEmojis }
          }
          val hiddenGifts = catalogHiddenPrefs?.getStringSet(KEY_HIDDEN_GIFTS, emptySet())?.toSet().orEmpty()
          if (hiddenGifts.isNotEmpty()) {
            _hiddenGiftIds.update { it + hiddenGifts }
          }
          val savedSlug = GitHubUpdateChecker.extractRepoSlug(
            updatePrefs?.getString(KEY_GITHUB_REPO, "").orEmpty().ifBlank { BuildConfig.GITHUB_REPO }
          ).orEmpty()
          if (savedSlug.isNotBlank()) {
            _configuredGithubRepo.value = savedSlug
          }
        }
        SeatPresenceTracker.flushPendingCleanup(ctx, currentUserId, _activeRoomId.value)
      }
    }

    // Live presence + seat heartbeat every 7s; users stay in the room/seat until explicit exit
    viewModelScope.launch {
      _activeRoomId.collectLatest { roomId ->
        if (roomId == null) return@collectLatest
        heartbeatTickCount = 0
        while (isActive && _activeRoomId.value == roomId) {
          delay(HEARTBEAT_INTERVAL_MS)
          if (_activeRoomId.value != roomId) break
          heartbeatTickCount++
          val nowMs = System.currentTimeMillis()
          _presenceClockMs.value = nowMs
          if (audioEngine.isSpeaking.value) {
            recordRoomUserActivity(nowMs)
          }
          val profile = currentProfileOrDefault()
          runCatching { repository.touchRoomPresenceHeartbeat(roomId, profile) }
          val visitLogId = activeVisitLogId
          val enteredMs = activeVisitEnteredAtMs
          if (heartbeatTickCount % 4 == 0 && !visitLogId.isNullOrBlank() && enteredMs > 0L) {
            val durSec = ((nowMs - enteredMs) / 1000L).coerceAtLeast(1L)
            runCatching { repository.updateRoomVisitDuration(visitLogId, nowMs, durSec) }
          }
          val seats = activeRoomSeats.value
          val mySeat = seats.firstOrNull { it.occupantUid == currentUserId }
          if (mySeat != null) {
            runCatching { repository.touchSeatHeartbeat(roomId, mySeat.seatIndex.toInt()) }
          }
          val room = activeRoom.value
          if (room != null && room.ownerId == currentUserId) {
            pruneStaleOccupantsAsHost(room, seats)
          }
        }
      }
    }

    // 1-second Rocket countdown ticker while inside an active room (triggers exact 06:00 AM daily reset)
    viewModelScope.launch {
      _activeRoomId.collectLatest { roomId ->
        if (roomId == null) return@collectLatest
        _rocketClockMs.value = System.currentTimeMillis()
        while (isActive && _activeRoomId.value == roomId) {
          delay(1_000L)
          if (_activeRoomId.value != roomId) break
          _rocketClockMs.value = System.currentTimeMillis()
        }
      }
    }

    // Auto-reset unfinished/expired Room Rocket back to LV.1 (0%) whenever 06:00 AM cycle boundary passes
    viewModelScope.launch {
      combine(activeRoom, rawRoomRocket, syncedClockNowMs) { room, rocket, nowMs ->
        Triple(room, rocket, nowMs)
      }.collect { (room, rocket, nowMs) ->
        if (room == null || rocket == null) return@collect
        if (!SwarUserIdentity.isRocketCycleExpired(rocket, nowMs)) return@collect
        val cycleStart = SwarUserIdentity.currentRocketCycleStartMs(nowMs)
        val resetKey = room.id to cycleStart
        if (lastRocketResetAttemptKey == resetKey) return@collect
        lastRocketResetAttemptKey = resetKey
        repository.resetRoomRocketIfExpired(room, nowMs).onFailure {
          if (lastRocketResetAttemptKey == resetKey) {
            lastRocketResetAttemptKey = null
          }
        }
      }
    }

    // Prefetch profiles of off-seat live room members & chat senders too
    viewModelScope.launch {
      activeRoomPresence.collect { members ->
        members.asSequence()
          .map { it.userId }
          .filter { it.isNotBlank() && it !in _memberProfiles.value }
          .distinct()
          .forEach { uid -> loadUserProfile(uid) }
      }
    }
    viewModelScope.launch {
      activeRoomMessages.collect { messages ->
        messages.asSequence()
          .map { it.senderUid }
          .filter { it.isNotBlank() && it !in _memberProfiles.value }
          .distinct()
          .forEach { uid -> loadUserProfile(uid) }
      }
    }

    viewModelScope.launch {
      try {
        runCatching {
          repository.ensureCanonicalEmailAccount(
            userEmail = currentUserEmail,
            isEmailVerified = isEmailVerified,
            displayName = initialDisplayName,
            avatarUrl = initialAvatarUrl,
          )
        }
        repository.ensureUserProfile(initialDisplayName, initialAvatarUrl)
        if (isAdminUser) {
          runCatching { repository.consolidateDuplicateEmailAccountsAsAdmin() }
        }
      } finally {
        _isSyncingCanonicalAccount.value = false
      }
    }

    if (isAdminUser) {
      viewModelScope.launch {
        runCatching { repository.registerCurrentAdminUid() }
        runCatching { repository.purgeExpiredActivityLogs() }
      }
      viewModelScope.launch {
        repository.observeRechargeAgentsAsAdmin()
          .catch { emit(emptyList()) }
          .collect { _rechargeAgents.value = it }
      }
    }
    viewModelScope.launch {
      repository.observeProtectedAdminUids()
        .catch { emit(emptySet()) }
        .collect { uids ->
          _protectedAdminUids.value = if (isAdminUser) uids + currentUserId else uids
        }
    }
    viewModelScope.launch {
      repository.observeIsRechargeAgent()
        .catch { emit(false) }
        .collect { _isRechargeAgent.value = it }
    }
    viewModelScope.launch {
      repository.observeFollowedUserIds()
        .catch { emit(emptySet()) }
        .collect { _followedUserIds.value = it }
    }

    // Observe claimed level rewards & auto-award newly unlocked level coins once per tier
    viewModelScope.launch {
      repository.observeClaimedLevelTiers()
        .catch { /* logged by repository */ }
        .collect { claimed ->
          hasLoadedLevelClaims = true
          _claimedLevelTiers.value = claimed
        }
    }

    viewModelScope.launch {
      combine(userProfile, levelConfigs, _claimedLevelTiers) { pState, configs, claimed ->
        Triple((pState as? UiState.Success)?.data, configs, claimed)
      }.collect { (profile, configs, claimed) ->
        if (!hasLoadedLevelClaims || profile == null || configs.isEmpty()) return@collect
        val userLevel = SwarUserIdentity.levelForProfile(profile).level
        val unlockedTiers = SwarUserIdentity.unlockedTiersForLevel(userLevel)
        for (tier in unlockedTiers) {
          val cfg = configs[tier.badgeLevel] ?: continue
          if (cfg.rewardCoins > 0L && tier.badgeLevel !in claimed && claimingTiersInFlight.add(tier.badgeLevel)) {
            launch {
              try {
                repository.claimLevelRewardCoins(tier.badgeLevel, cfg.rewardCoins)
                  .onSuccess { granted ->
                    if (granted > 0L) {
                      _claimedLevelTiers.update { it + tier.badgeLevel }
                      _events.tryEmit("🎉 LV.${tier.badgeLevel} स्तर अनलॉक बोनस: +$granted कॉइंस मिले!")
                    }
                  }
              } finally {
                claimingTiersInFlight.remove(tier.badgeLevel)
              }
            }
          }
        }
      }
    }

    audioEngine.setServerSaverEnabled(true)
    appContext?.let { ctx ->
      viewModelScope.launch(Dispatchers.IO) {
        LocalMediaCacheManager.setServerSaverEnabled(ctx, true)
        LocalMediaCacheManager.ensureUndergroundStorageProtection(ctx)
        _localCacheStats.value = LocalMediaCacheManager.calculateCacheStats(ctx)
      }
    }

    // Quietly prefetch level cosmetic assets onto private local phone storage underground
    viewModelScope.launch {
      levelConfigs.collect { configs ->
        val ctx = appContext
        if (ctx != null && configs.isNotEmpty()) {
          LocalMediaCacheManager.prefetchLevelConfigMedia(ctx, configs)
          refreshLocalCacheStats()
        }
      }
    }

    // Observe global GitHub update repo configuration synced from Admin + BuildConfig.GITHUB_REPO
    viewModelScope.launch {
      repository.observeAppUpdateConfig()
        .catch { /* logged by repository */ }
        .collect { config ->
          val remoteSlug = config?.githubRepoUrl
            ?.let { GitHubUpdateChecker.extractRepoSlug(it) }
            .orEmpty()
          val resolvedSlug = remoteSlug.ifBlank {
            GitHubUpdateChecker.extractRepoSlug(BuildConfig.GITHUB_REPO).orEmpty()
          }
          if (resolvedSlug.isNotBlank()) {
            _configuredGithubRepo.value = resolvedSlug
            updatePrefs?.edit()?.putString(KEY_GITHUB_REPO, resolvedSlug)?.apply()
            if (resolvedSlug != lastAutoCheckedRepo) {
              lastAutoCheckedRepo = resolvedSlug
              checkForAppUpdate(manual = false)
            }
          }
        }
    }

    viewModelScope.launch {
      delay(400L)
      val repo = _configuredGithubRepo.value
      if (repo.isNotBlank() && lastAutoCheckedRepo.isBlank()) {
        lastAutoCheckedRepo = repo
        checkForAppUpdate(manual = false)
      }
    }

    // Watch remote gift catalog deletions so deleted gift videos/links disappear globally in real time
    viewModelScope.launch {
      repository.observeGiftCatalog()
        .catch { /* logged by repository */ }
        .collect { remoteList ->
          val currentMap = remoteList.associateBy { it.id }
          val removedGifts = lastRemoteGiftSnapshot.values.filter { it.id !in currentMap }
          removedGifts.forEach { deleted ->
            purgeDeletedGiftEverywhere(
              giftId = deleted.id,
              mediaUrls = listOf(deleted.mediaUrl, deleted.thumbnailUrl),
            )
          }
          lastRemoteGiftSnapshot = currentMap
        }
    }

    // Observe cross-room gift broadcasts for marquee strip & fallback room gift delivery
    viewModelScope.launch {
      repository.observeGlobalGiftEvents()
        .retryWhen { _, attempt ->
          delay((1_500L * (attempt + 1)).coerceAtMost(8_000L))
          true
        }
        .catch { /* logged by repository */ }
        .collect { events ->
          events.forEach { if (it.id.isNotBlank()) confirmedRemoteGiftEventIds.add(it.id) }

          if (!initialGiftSnapshotHandled) {
            events.forEach { seenGiftEventIds.add(it.id) }
            initialGiftSnapshotHandled = true
          } else {
            val hiddenIds = _hiddenGiftIds.value
            val freshEvents = events.filter {
              it.id.isNotBlank() && it.giftId !in hiddenIds && seenGiftEventIds.add(it.id)
            }
            val activeId = _activeRoomId.value
            val joinedAt = _roomJoinedAtMs.value
            val newRoomEvents = if (activeId != null) {
              freshEvents
                .filter { evt ->
                  shouldPlayRoomGiftEvent(
                    event = evt,
                    activeRoomId = activeId,
                    joinedAtLocalMs = joinedAt,
                    serverClockOffsetMs = serverClockOffsetMs,
                    hasServerClockCalibration = hasServerClockCalibration,
                    isPostInitialRoomSnapshot = true,
                  )
                }
                .reversed()
            } else {
              emptyList()
            }
            newRoomEvents.forEach { enqueueFullScreenGift(it) }
            // Do not show cross-room gift marquee for room-entry videos
            freshEvents.firstOrNull { !it.giftId.startsWith("entry_lv_") }
              ?.let { triggerOrQueueMarquee(it) }
          }
        }
    }

    // Dedicated resilient per-room gift event stream so seated & listening members never miss room gifts
    viewModelScope.launch {
      _activeRoomId.flatMapLatest { roomId ->
        if (roomId == null) {
          flowOf(null)
        } else {
          val visitToken = activeRoomVisitToken
          repository.observeRoomGiftEvents(roomId)
            .retryWhen { _, attempt ->
              delay((1_200L * (attempt + 1)).coerceAtMost(6_000L))
              true
            }
            .catch { /* logged by repository */ }
            .map { snapshot -> Triple(visitToken, roomId, snapshot) }
        }
      }.collect { payload ->
        if (payload == null) return@collect
        val (visitToken, roomId, snapshot) = payload
        if (_activeRoomId.value != roomId || visitToken != activeRoomVisitToken) return@collect

        val currentRoomEventIds = snapshot.events.asSequence()
          .map { it.id }
          .filter { it.isNotBlank() }
          .toSet()
        latestRoomRemoteEventIds.clear()
        latestRoomRemoteEventIds.addAll(currentRoomEventIds)
        confirmedRemoteGiftEventIds.addAll(currentRoomEventIds)

        // Dismiss currently playing gift only if it had synced to Firestore and was genuinely deleted
        val activeFull = _activeFullScreenGift.value
        if (!snapshot.isFromCache &&
          currentRoomEventIds.size < 100 &&
          activeFull != null &&
          activeFull.id.isNotBlank() &&
          activeFull.roomId == roomId &&
          !activeFull.giftId.startsWith("entry_lv_") &&
          activeFull.id in confirmedRemoteGiftEventIds &&
          activeFull.id !in currentRoomEventIds
        ) {
          dismissFullScreenGift()
        }

        val hiddenIds = _hiddenGiftIds.value
        val isPostInitial = handledInitialRoomSnapshotToken == visitToken
        val joinedAt = _roomJoinedAtMs.value

        val newEvents = snapshot.events
          .filter { evt ->
            evt.id.isNotBlank() &&
              evt.roomId == roomId &&
              evt.giftId !in hiddenIds &&
              seenGiftEventIds.add(evt.id) &&
              shouldPlayRoomGiftEvent(
                event = evt,
                activeRoomId = roomId,
                joinedAtLocalMs = joinedAt,
                serverClockOffsetMs = serverClockOffsetMs,
                hasServerClockCalibration = hasServerClockCalibration,
                isPostInitialRoomSnapshot = isPostInitial,
              )
          }
          .reversed()

        newEvents.forEach { evt ->
          enqueueFullScreenGift(evt)
          if (!evt.giftId.startsWith("entry_lv_")) {
            triggerOrQueueMarquee(evt)
          }
        }

        if (!snapshot.isFromCache && handledInitialRoomSnapshotToken != visitToken) {
          handledInitialRoomSnapshotToken = visitToken
        }
      }
    }

    // Sync real-time microphone speaking activity onto user's claimed Firestore seat
    viewModelScope.launch {
      audioEngine.isSpeaking
        .collectLatest { speaking ->
          if (speaking) {
            recordRoomUserActivity()
          }
          val roomId = _activeRoomId.value ?: return@collectLatest
          val mySeat = activeRoomSeats.value.firstOrNull { it.occupantUid == currentUserId }
            ?: return@collectLatest
          if (!_isMicMuted.value && mySeat.isSpeaking != speaking) {
            repository.updateSeatAudioState(
              roomId = roomId,
              seatIndex = mySeat.seatIndex.toInt(),
              isMuted = false,
              isSpeaking = speaking,
            )
          }
        }
    }

    // Keep own profile synced in memberProfiles cache, numeric lookup, and audit profile identity
    viewModelScope.launch {
      userProfile.collect { state ->
        val mine = (state as? UiState.Success)?.data ?: return@collect
        _memberProfiles.update { it + (currentUserId to mine) }
        runCatching {
          repository.upsertNumericIdLookup(
            displayName = mine.displayName,
            avatarUrl = mine.avatarUrl,
            userEmail = currentUserEmail,
          )
        }
        runCatching {
          repository.syncAuditProfileIdentity(
            userEmail = currentUserEmail,
            displayName = mine.displayName,
            avatarUrl = mine.avatarUrl,
          )
        }
        val svipCheckKey = Triple(mine.svipLevel, mine.svipCycleEndMs, mine.svipCycleRechargeInr)
        if (svipCheckKey != lastSettledSvipTuple) {
          val settledCheck = SvipSystem.settleExpiredCycles(
            currentLevel = mine.svipLevel,
            cycleRechargeInr = mine.svipCycleRechargeInr,
            cycleStartMs = mine.svipCycleStartMs,
            cycleEndMs = mine.svipCycleEndMs,
            totalRechargeInr = mine.svipTotalRechargeInr,
          )
          if (settledCheck.wasChanged) {
            lastSettledSvipTuple = svipCheckKey
            launch {
              repository.settleSvipCycleIfNeeded(currentUserId)
            }
          }
        }
      }
    }
    // Keep local block cache synced with Firestore blocked list & auto-eject if active room owner blocks/is blocked
    viewModelScope.launch {
      firestoreBlockedUsers.collect { records ->
        val remoteUids = records.mapNotNull { it.blockedUid.takeIf(String::isNotBlank) }.toSet()
        if (remoteUids.isNotEmpty()) {
          val merged = _localBlockedUserIds.value + remoteUids
          if (merged != _localBlockedUserIds.value) {
            _localBlockedUserIds.value = merged
            blockPrefs?.edit()?.putStringSet(KEY_BLOCKED_UIDS, merged)?.apply()
          }
        }
      }
    }
    viewModelScope.launch {
      combine(activeRoom, blockedByUserIds, blockedUserIds) { room, blockedBy, blocked ->
        Triple(room, blockedBy, blocked)
      }.collect { (room, blockedBy, blocked) ->
        if (room != null && room.id == _activeRoomId.value && room.ownerId != currentUserId) {
          when {
            room.ownerId in blockedBy -> {
              leaveActiveRoom()
              _events.tryEmit("रूम मालिक ने आपको ब्लॉक कर दिया है — आप इस रूम से बाहर कर दिए गए हैं।")
            }
            room.ownerId in blocked -> {
              leaveActiveRoom()
              _events.tryEmit("आपने इस रूम के मालिक को ब्लॉक किया हुआ है — रूम से बाहर कर दिया गया।")
            }
          }
        }
      }
    }
    // Prefetch manager profiles and auto-eject kicked user whenever an active kick log targets currentUserId
    viewModelScope.launch {
      activeRoom.collect { room ->
        room?.managerUids.orEmpty()
          .filter { it.isNotBlank() && it !in _memberProfiles.value }
          .forEach { loadUserProfile(it) }
      }
    }
    viewModelScope.launch {
      activeRoomKickLogs.collect { logs ->
        val room = activeRoom.value ?: return@collect
        val activeId = _activeRoomId.value ?: return@collect
        if (room.id != activeId || room.ownerId == currentUserId || isAdminUser) return@collect
        val kickLog = logs.firstOrNull { log ->
          log.id.isNotBlank() &&
            log.roomId == activeId &&
            log.targetUid == currentUserId &&
            log.actorUid != currentUserId
        }
        if (kickLog != null) {
          seenKickLogIds.add(kickLog.id)
          val rolePrefix = if (kickLog.actorRole == "owner") "ओनर (मालिक)" else "मैनेजर"
          val actorLabel = kickLog.actorName.ifBlank { rolePrefix }
          leaveActiveRoom()
          _events.tryEmit("आपको $rolePrefix ($actorLabel) ने रूम से किक आउट किया है — मालिक द्वारा निकाले जाने तक आप प्रवेश नहीं कर सकते।")
        }
      }
    }
    // Observe Rocket Launches in active room: trigger full-screen launch+blast animation & auto-claim Top-3 rewards
    viewModelScope.launch {
      _activeRoomId.flatMapLatest { roomId ->
        if (roomId == null) {
          flowOf(null)
        } else {
          val visitToken = activeRoomVisitToken
          repository.observeRoomRocketLaunches(roomId)
            .catch { emit(emptyList()) }
            .map { launches -> Triple(visitToken, roomId, launches) }
        }
      }.collect { payload ->
        if (payload == null) return@collect
        val (visitToken, activeId, launches) = payload
        if (_activeRoomId.value != activeId || visitToken != activeRoomVisitToken) return@collect
        val isPostInitialLaunchSnapshot = handledInitialRocketLaunchToken == visitToken
        val joinedAt = _roomJoinedAtMs.value
        launches
          .filter { it.id.isNotBlank() && it.roomId == activeId }
          .forEach { launch ->
            // Auto-claim pending Top-3 partner reward if current user won and hasn't claimed yet
            if (currentUserId in launch.winnerUids &&
              currentUserId !in launch.claimedUids &&
              claimingRocketLaunchIds.add(launch.id)
            ) {
              viewModelScope.launch {
                try {
                  repository.claimRocketLaunchReward(launch.id).onSuccess { (c, h) ->
                    val frameWon = launch.rewardFrameUrl.isNotBlank()
                    if (c > 0L || h > 0L || frameWon) {
                      val frameNote = if (frameWon) " व LV.${launch.rocketLevel} रॉकेट फ्रेम" else ""
                      _events.tryEmit(
                        "🚀 रॉकेट LV.${launch.rocketLevel} ब्लास्ट इनाम: +${SwarUserIdentity.formatIndianNumber(c)} कॉइंस, +${SwarUserIdentity.formatIndianNumber(h)} HP$frameNote मिल गया!"
                      )
                    }
                    launch.winnerUids.filter { it.isNotBlank() && it != currentUserId }.forEach { loadUserProfile(it) }
                  }
                } finally {
                  claimingRocketLaunchIds.remove(launch.id)
                }
              }
            }

            // Show full-screen launch & blast overlay for launches occurring in this active room session
            if (seenRocketLaunchIds.add(launch.id)) {
              val createdMs = launch.createdAt?.toDate()?.time
              val isRecentEnough = createdMs == null ||
                joinedAt <= 0L ||
                createdMs >= (joinedAt + serverClockOffsetMs) - 30_000L
              if (isPostInitialLaunchSnapshot || isRecentEnough) {
                _activeRocketLaunchEvent.value = launch
                launch.winnerUids.filter { it.isNotBlank() && it != currentUserId }.forEach { loadUserProfile(it) }
                if (launch.launcherUid == currentUserId && currentUserId in launch.winnerUids) {
                  val myCoins = launch.winnerRewardCoins[currentUserId] ?: 0L
                  val myHp = launch.winnerRewardHp[currentUserId] ?: 0L
                  val frameWon = launch.rewardFrameUrl.isNotBlank()
                  if (myCoins > 0L || myHp > 0L || frameWon) {
                    val frameNote = if (frameWon) " व LV.${launch.rocketLevel} रॉकेट फ्रेम" else ""
                    _events.tryEmit(
                      "🚀 रॉकेट LV.${launch.rocketLevel} ब्लास्ट इनाम: +${SwarUserIdentity.formatIndianNumber(myCoins)} कॉइंस, +${SwarUserIdentity.formatIndianNumber(myHp)} HP$frameNote मिल गया!"
                    )
                  }
                }
              }
            } else if (launch.rewardFrameUrl.isNotBlank() && launch.claimedUids.isNotEmpty()) {
              launch.claimedUids.filter { it.isNotBlank() && it != currentUserId }.forEach { loadUserProfile(it) }
            }
          }
        if (handledInitialRocketLaunchToken != visitToken) {
          handledInitialRocketLaunchToken = visitToken
        }
      }
    }
    // Also claim any winning Rocket HP & Coin rewards globally even if user left the room before blast
    viewModelScope.launch {
      repository.observeMyWinningRocketLaunches()
        .catch { emit(emptyList()) }
        .collect { winningLaunches ->
          winningLaunches
            .filter { launch ->
              launch.id.isNotBlank() &&
                currentUserId in launch.winnerUids &&
                currentUserId !in launch.claimedUids
            }
            .forEach { launch ->
              if (claimingRocketLaunchIds.add(launch.id)) {
                viewModelScope.launch {
                  try {
                    repository.claimRocketLaunchReward(launch.id).onSuccess { (c, h) ->
                      val frameWon = launch.rewardFrameUrl.isNotBlank()
                      if (c > 0L || h > 0L || frameWon) {
                        val frameNote = if (frameWon) " व LV.${launch.rocketLevel} रॉकेट फ्रेम" else ""
                        _events.tryEmit(
                          "🚀 रॉकेट LV.${launch.rocketLevel} ब्लास्ट इनाम: +${SwarUserIdentity.formatIndianNumber(c)} कॉइंस, +${SwarUserIdentity.formatIndianNumber(h)} HP$frameNote मिल गया!"
                        )
                      }
                    }
                  } finally {
                    claimingRocketLaunchIds.remove(launch.id)
                  }
                }
              }
            }
        }
    }
    viewModelScope.launch {
      activeRoomSeats.collect { seats ->
        seats.asSequence()
          .map { it.occupantUid }
          .filter { it.isNotBlank() && it !in _memberProfiles.value }
          .distinct()
          .forEach { uid -> loadUserProfile(uid) }

        val activeId = _activeRoomId.value
        if (activeId != null) {
          val mySeat = seats.firstOrNull { it.occupantUid == currentUserId }
          SeatPresenceTracker.recordSeatState(
            context = appContext,
            userId = currentUserId,
            roomId = activeId,
            seatIndex = mySeat?.seatIndex?.toInt(),
          )
          if (mySeat == null) {
            if (!_isMicMuted.value) _isMicMuted.value = true
            audioEngine.updateSeatPublishState(isSeated = false, isMuted = true)
          } else {
            if (mySeat.isMuted && !_isMicMuted.value) {
              _isMicMuted.value = true
            }
            audioEngine.updateSeatPublishState(isSeated = true, isMuted = _isMicMuted.value)
          }
        }
      }
    }
  }

  private fun enqueueFullScreenGift(event: GiftEvent) {
    val activeId = _activeRoomId.value ?: return
    if (event.roomId != activeId) return
    if (_activeFullScreenGift.value == null) {
      _activeFullScreenGift.value = event
    } else {
      pendingGiftQueue.addLast(event)
      prewarmQueuedGiftVideo(event)
    }
  }

  private fun prewarmQueuedGiftVideo(event: GiftEvent) {
    if (event.giftMediaType != "video") return
    val cacheDir = appContext?.cacheDir ?: return
    val cleanUrl = VideoLinkResolver.extractFirstHttpUrl(event.giftMediaUrl)
    if (!cleanUrl.startsWith("http", ignoreCase = true)) return
    viewModelScope.launch(Dispatchers.IO) {
      val resolution = VideoLinkResolver.resolvePlayableVideo(cleanUrl)
      if (resolution is VideoLinkResolution.Success && !resolution.isHlsStream) {
        SupabaseNetworkClient.cacheRemoteMediaFile(cacheDir, resolution.playableUrl)
      }
    }
  }

  private fun triggerOrQueueMarquee(event: GiftEvent) {
    if (event.giftId.startsWith("entry_lv_")) return
    if (event.id.isNotBlank() && !seenMarqueeEventIds.add(event.id)) return
    if (_activeFullScreenGift.value == null) {
      _latestMarqueeGift.value = event
    } else {
      pendingMarqueeGift = event
    }
  }

  private fun purgeDeletedGiftEverywhere(
    giftId: String,
    mediaUrls: List<String>,
  ) {
    val cleanUrls = mediaUrls.map { it.trim() }.filter { it.isNotBlank() }.toSet()
    cleanUrls.forEach { url ->
      SupabaseNetworkClient.evictCachedMedia(appContext?.cacheDir, url)
    }
    fun matchesDeleted(evt: GiftEvent): Boolean {
      if (giftId.isNotBlank() && evt.giftId == giftId) return true
      val evtUrl = evt.giftMediaUrl.trim()
      return evtUrl.isNotBlank() && evtUrl in cleanUrls
    }
    if (pendingGiftQueue.isNotEmpty()) {
      val remaining = pendingGiftQueue.filterNot(::matchesDeleted)
      pendingGiftQueue.clear()
      remaining.forEach { pendingGiftQueue.addLast(it) }
    }
    pendingMarqueeGift?.let { queuedMarquee ->
      if (matchesDeleted(queuedMarquee)) {
        pendingMarqueeGift = null
      }
    }
    _latestMarqueeGift.value?.let { currentMarquee ->
      if (matchesDeleted(currentMarquee)) {
        _latestMarqueeGift.value = null
      }
    }
    _activeFullScreenGift.value?.let { currentActive ->
      if (matchesDeleted(currentActive)) {
        dismissFullScreenGift()
      }
    }
  }

  fun clearMarqueeGift(eventId: String) {
    if (_latestMarqueeGift.value?.id == eventId) {
      _latestMarqueeGift.value = null
    }
  }

  fun dismissFullScreenGift() {
    val activeId = _activeRoomId.value
    var next: GiftEvent? = null
    while (pendingGiftQueue.isNotEmpty()) {
      val candidate = pendingGiftQueue.removeFirst()
      if (activeId != null && candidate.roomId == activeId) {
        next = candidate
        break
      }
    }
    _activeFullScreenGift.value = next
    if (next == null) {
      pendingMarqueeGift?.let { queued ->
        _latestMarqueeGift.value = queued
        pendingMarqueeGift = null
      }
    }
  }

  private fun currentProfileOrDefault(): UserProfile {
    val loaded = (userProfile.value as? UiState.Success)?.data
    return loaded ?: UserProfile(
      id = currentUserId,
      userId = currentUserId,
      displayName = initialDisplayName.ifBlank { "Swar User" },
      handle = "swar_${currentUserId.take(6)}",
      avatarUrl = initialAvatarUrl,
      clubTag = "SWAR",
    )
  }

  // --- Room Entry / Exit & Creation ---

  fun createRoom(
    title: String,
    category: String,
    backgroundTheme: String,
    clubTag: String,
    welcomeNotice: String,
    seatCount: Int,
    coverImageUri: Uri?,
    onRoomCreated: (String) -> Unit,
  ) {
    viewModelScope.launch {
      val existingRoom = (rooms.value as? UiState.Success)?.data?.firstOrNull { it.ownerId == currentUserId }
      if (existingRoom != null) {
        enterRoom(existingRoom.id, sendJoinMessage = false, incrementListenerCount = true)
        onRoomCreated(existingRoom.id)
        return@launch
      }

      var coverUrl = ""
      if (coverImageUri != null) {
        _isUploadingMedia.value = true
        val upload = supabaseStorage.uploadMediaFromUri(
          uri = coverImageUri,
          folder = "covers",
          uid = currentUserId,
          isVideo = false,
        )
        _isUploadingMedia.value = false
        upload.onSuccess { coverUrl = it }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "कवर अपलोड विफल रहा, डिफ़ॉल्ट थीम का उपयोग किया जा रहा है।")
          }
      }

      repository.createRoom(
        title = title,
        category = category,
        backgroundTheme = backgroundTheme,
        clubTag = clubTag,
        welcomeNotice = welcomeNotice,
        coverUrl = coverUrl,
        seatCount = seatCount,
        hostProfile = currentProfileOrDefault(),
      ).onSuccess { roomId ->
        enterRoom(roomId, sendJoinMessage = false, incrementListenerCount = false)
        onRoomCreated(roomId)
      }.onFailure { err ->
        _events.tryEmit(err.message ?: "रूम बनाने में त्रुटि हुई")
      }
    }
  }

  fun minimizeActiveRoom() {
    if (_activeRoomId.value != null) {
      recordRoomUserActivity()
      _isRoomMinimized.value = true
    }
  }

  fun expandActiveRoom() {
    if (_activeRoomId.value != null) {
      recordRoomUserActivity()
      _isRoomMinimized.value = false
    }
  }

  private fun recordRecentRoomVisit(roomId: String) {
    val cleanId = roomId.trim()
    if (cleanId.isBlank()) return
    val updated = (listOf(cleanId) + _recentRoomIds.value.filterNot { it == cleanId })
      .take(MAX_RECENT_ROOMS)
    _recentRoomIds.value = updated
    recentRoomPrefs?.edit()?.putString(KEY_RECENT_ROOM_IDS, updated.joinToString(","))?.apply()
  }

  private fun removeRecentRoomVisit(roomId: String) {
    val cleanId = roomId.trim()
    if (cleanId.isBlank()) return
    val updated = _recentRoomIds.value.filterNot { it == cleanId }
    _recentRoomIds.value = updated
    recentRoomPrefs?.edit()?.putString(KEY_RECENT_ROOM_IDS, updated.joinToString(","))?.apply()
  }

  fun toggleFollowUser(
    targetUid: String,
    targetName: String,
    targetAvatarUrl: String,
  ) {
    val cleanTarget = targetUid.trim()
    if (cleanTarget.isBlank() || cleanTarget == currentUserId) return
    val wasFollowing = cleanTarget in _followedUserIds.value
    val previousSet = _followedUserIds.value
    _followedUserIds.value = if (wasFollowing) previousSet - cleanTarget else previousSet + cleanTarget
    viewModelScope.launch {
      val result = if (wasFollowing) {
        repository.unfollowUser(cleanTarget)
      } else {
        repository.followUser(cleanTarget, targetName, targetAvatarUrl)
      }
      result.onSuccess {
        val label = SwarUserIdentity.sanitizePublicDisplayName(targetName, "यूज़र")
        _events.tryEmit(
          if (wasFollowing) "$label को अनफॉलो किया गया।" else "$label को फॉलो किया गया।",
        )
      }.onFailure { err ->
        _followedUserIds.value = previousSet
        _events.tryEmit(unwrapFirestoreMessage(err, "फॉलो अपडेट नहीं हो सका।"))
      }
    }
  }

  fun enterRoom(
    roomId: String,
    sendJoinMessage: Boolean = true,
    incrementListenerCount: Boolean = true,
    enteredPin: String = "",
  ) {
    if (!isNetworkConnected()) {
      _events.tryEmit("इंटरनेट कनेक्शन उपलब्ध नहीं है — कृपया नेटवर्क चालू करें।")
      return
    }
    val cachedRoom = (rooms.value as? UiState.Success)?.data?.firstOrNull { it.id == roomId }
      ?: activeRoom.value?.takeIf { it.id == roomId }
    if (cachedRoom != null && cachedRoom.ownerId != currentUserId) {
      if (cachedRoom.ownerId in blockedByUserIds.value) {
        _events.tryEmit("इस रूम के मालिक ने आपको ब्लॉक कर दिया है — आप उनके किसी भी रूम में प्रवेश नहीं कर सकते।")
        return
      }
      if (cachedRoom.ownerId in blockedUserIds.value) {
        _events.tryEmit("आपने इस रूम के मालिक को ब्लॉक किया हुआ है — रूम में जाने के लिए पहले अनब्लॉक करें।")
        return
      }
    }
    if (cachedRoom != null &&
      cachedRoom.isPinLocked &&
      cachedRoom.roomPin.isNotBlank() &&
      cachedRoom.ownerId != currentUserId &&
      enteredPin != cachedRoom.roomPin
    ) {
      _events.tryEmit("गलत पिन कोड! यह रूम लॉक है।")
      return
    }
    val prevRoomId = _activeRoomId.value
    if (prevRoomId == roomId) {
      recordRoomUserActivity()
      recordRecentRoomVisit(roomId)
      _isRoomMinimized.value = false
      return
    }
    // Always stop/clear any active or queued full-screen gift / rocket launch from the previous room
    _activeFullScreenGift.value = null
    _activeRocketLaunchEvent.value = null
    pendingGiftQueue.clear()
    latestRoomRemoteEventIds.clear()
    activeRoomVisitToken++
    val visitToken = activeRoomVisitToken
    _presenceReadyForVisitToken.value = -1L
    _hasServerClockCalibration.value = false
    _serverClockOffsetMs.value = 0L
    hasServerClockCalibration = false
    serverClockOffsetMs = 0L
    _isRoomMinimized.value = false
    val prevSeatHint = if (prevRoomId != null) {
      activeRoomSeats.value.firstOrNull { it.occupantUid == currentUserId }?.seatIndex?.toInt()
    } else {
      null
    }
    if (prevRoomId != null) {
      roomMusicPlayer.stop()
      stopMicEngine()
      audioEngine.leaveRoomVoice()
    }
    val nowMs = System.currentTimeMillis()
    lastRoomActivityAtMs = nowMs
    _roomJoinedAtMs.value = nowMs
    _presenceClockMs.value = nowMs
    _activeRoomId.value = roomId
    recordRecentRoomVisit(roomId)
    SeatPresenceTracker.recordEnteredRoom(
      context = appContext,
      userId = currentUserId,
      roomId = roomId,
      listenerCounted = false,
    )
    appContext?.let { ctx ->
      runCatching { ctx.startService(Intent(ctx, SeatCleanupService::class.java)) }
    }
    viewModelScope.launch {
      if (prevRoomId != null) {
        flushActiveRoomVisitDuration()
        vacateRoomPresence(prevRoomId, prevSeatHint)
      }
      val room = cachedRoom ?: repository.getRoom(roomId)
      if (room != null &&
        room.isPinLocked &&
        room.roomPin.isNotBlank() &&
        room.ownerId != currentUserId &&
        enteredPin != room.roomPin
      ) {
        removeRecentRoomVisit(roomId)
        leaveActiveRoom(skipListenerDecrement = true)
        _events.tryEmit("गलत पिन कोड! यह रूम लॉक है।")
        return@launch
      }
      if (room != null && room.ownerId != currentUserId) {
        val isBlockedOwner = room.ownerId in blockedByUserIds.value ||
          room.ownerId in blockedUserIds.value ||
          repository.isBlockedBetween(currentUserId, room.ownerId)
        if (isBlockedOwner) {
          val msg = if (room.ownerId in blockedUserIds.value) {
            "आपने इस रूम के मालिक को ब्लॉक किया हुआ है — रूम में जाने के लिए पहले अनब्लॉक करें।"
          } else {
            "इस रूम के मालिक ने आपको ब्लॉक कर दिया है — आप उनके किसी भी रूम में प्रवेश नहीं कर सकते।"
          }
          leaveActiveRoom(skipListenerDecrement = true)
          _events.tryEmit(msg)
          return@launch
        }
        if (!isAdminUser) {
          val isKicked = repository.isUserKickedFromRoom(room.id, currentUserId)
          if (isKicked) {
            leaveActiveRoom(skipListenerDecrement = true)
            _events.tryEmit("आपको इस रूम से किक आउट किया गया है — जब तक रूम मालिक आपको किक आउट से नहीं निकालते, आप प्रवेश नहीं कर सकते।")
            return@launch
          }
        }
      }
      if (_activeRoomId.value != roomId || activeRoomVisitToken != visitToken) return@launch
      audioEngine.setSpeakerphone(_isSpeakerOn.value)
      roomMusicPlayer.setSpeakerMuted(!_isSpeakerOn.value)
      audioEngine.joinRoomVoice(
        roomId = roomId,
        isBroadcaster = false,
        isMuted = true,
      )
      if (incrementListenerCount) {
        SeatPresenceTracker.recordEnteredRoom(
          context = appContext,
          userId = currentUserId,
          roomId = roomId,
          listenerCounted = true,
        )
        repository.adjustListenerCount(roomId, 1L)
      }
      val profile = currentProfileOrDefault()
      if (room != null) {
        runCatching { repository.upsertRoomPresence(room, profile).getOrThrow() }
          .onSuccess {
            if (_activeRoomId.value == roomId && activeRoomVisitToken == visitToken) {
              _presenceReadyForVisitToken.value = visitToken
            }
          }
          .onFailure {
            if (_activeRoomId.value == roomId && activeRoomVisitToken == visitToken) {
              _hasServerClockCalibration.value = true
              hasServerClockCalibration = true
            }
          }
        if (_activeRoomId.value == roomId) {
          startRoomVisitAuditLog(room = room, enteredAtMs = nowMs)
        }
      } else if (_activeRoomId.value == roomId && activeRoomVisitToken == visitToken) {
        _hasServerClockCalibration.value = true
        hasServerClockCalibration = true
      }
      if (room != null && room.ownerId == currentUserId) {
        val configuredSeats = room.seatCount.toInt().coerceIn(1, 22)
        runCatching { repository.ensureMinimumSeats(room, configuredSeats) }
      }
      // Clean any leftover old join entry message from earlier visits before posting fresh entry
      runCatching { repository.deleteUserJoinMessagesInRoom(roomId, currentUserId) }
      if (sendJoinMessage && room != null && _activeRoomId.value == roomId) {
        repository.sendRoomSystemMessage(
          roomId = roomId,
          roomOwnerId = room.ownerId,
          isRoomPublic = room.isPublic,
          senderName = profile.displayName,
          senderAvatarUrl = profile.avatarUrl,
          text = "${profile.displayName} का कमरे में स्वागत है",
          messageType = "join",
          badgeTag = profile.clubTag,
        )
      }
      // Play user's chosen (or highest unlocked) royal entry video — supporting SVIP, CP, and Level 1..120
      if (room != null && _activeRoomId.value == roomId) {
        val userLevel = SwarUserIdentity.levelForProfile(profile).level
        val configs = levelConfigs.value
        val activeCp = activeCpLink.value
        val cpLevel = activeCp?.let { SwarUserIdentity.cpLevelInfoFor(it.cpXp, it.acceptedAtMs).level } ?: 0
        val svipLevel = com.example.data.model.SvipSystem.statusForProfile(profile).activeLevel
        val cpEntryMatch = if (cpLevel > 0 && profile.equippedCpEntryVideoLevel != 0L) {
          SwarUserIdentity.resolvedCpEntryVideo(cpLevel, cpLevelConfigs.value, profile.equippedCpEntryVideoLevel)
        } else null
        val regularEntryMatch = SwarUserIdentity.resolvedEntryVideo(userLevel, configs, profile.equippedEntryVideoLevel)
        val (resolvedBadgeLevel, entryUrl) = when {
          cpEntryMatch != null && profile.equippedCpEntryVideoLevel > 0L -> cpEntryMatch.first.cpLevel to cpEntryMatch.second
          regularEntryMatch != null -> regularEntryMatch.first.badgeLevel to regularEntryMatch.second
          cpEntryMatch != null && profile.equippedEntryVideoLevel != 0L -> cpEntryMatch.first.cpLevel to cpEntryMatch.second
          else -> 0 to ""
        }
        if (entryUrl.isNotBlank()) {
          val entryAppearance = SwarUserIdentity.resolvedUniversalEntryAppearance(
            senderLevel = userLevel,
            svipLevel = svipLevel,
            cpLevel = cpLevel,
            equippedEntryVideoLevel = profile.equippedEntryVideoLevel,
            equippedCpEntryVideoLevel = profile.equippedCpEntryVideoLevel,
            hasCustomCpVideo = cpEntryMatch != null && profile.equippedCpEntryVideoLevel > 0L,
          )
          repository.broadcastRoomEntryVideo(
            room = room,
            sender = profile,
            badgeLevel = resolvedBadgeLevel,
            entryVideoUrl = entryUrl,
            entryGiftId = SwarUserIdentity.entryGiftIdFor(entryAppearance),
            entryTitle = "${entryAppearance.badgeLabel} रॉयल एंट्री",
          ).onSuccess { entryEvent ->
            if (_activeRoomId.value == room.id && seenGiftEventIds.add(entryEvent.id)) {
              enqueueFullScreenGift(entryEvent)
            }
          }
        }
      }
    }
  }

  fun leaveActiveRoom(
    skipListenerDecrement: Boolean = false,
    onComplete: (() -> Unit)? = null,
  ) {
    val roomId = _activeRoomId.value
    // Immediately cancel any full-screen gift / rocket launch playing for this room
    _activeFullScreenGift.value = null
    _activeRocketLaunchEvent.value = null
    pendingGiftQueue.clear()
    latestRoomRemoteEventIds.clear()
    activeRoomVisitToken++
    _presenceReadyForVisitToken.value = -1L
    _hasServerClockCalibration.value = false
    _serverClockOffsetMs.value = 0L
    hasServerClockCalibration = false
    serverClockOffsetMs = 0L
    _roomJoinedAtMs.value = 0L
    lastRoomActivityAtMs = 0L
    if (roomId == null) {
      _isRoomMinimized.value = false
      audioEngine.leaveRoomVoice()
      SeatPresenceTracker.clearSession(appContext)
      onComplete?.invoke()
      return
    }
    val seatHint = activeRoomSeats.value.firstOrNull { it.occupantUid == currentUserId }?.seatIndex?.toInt()
    SeatPresenceTracker.savePendingCleanup(
      context = appContext,
      presence = SeatPresenceTracker.ActivePresence(
        userId = currentUserId,
        roomId = roomId,
        seatIndex = seatHint,
        listenerCounted = !skipListenerDecrement,
      ),
    )
    appContext?.let { ctx ->
      runCatching { ctx.stopService(Intent(ctx, SeatCleanupService::class.java)) }
    }
    stopMicEngine()
    roomMusicPlayer.stop()
    audioEngine.leaveRoomVoice()
    _isRoomMinimized.value = false
    _activeRoomId.value = null
    viewModelScope.launch {
      try {
        flushActiveRoomVisitDuration()
        if (vacateRoomPresence(roomId, seatHint, adjustListenerCount = !skipListenerDecrement)) {
          SeatPresenceTracker.clearPendingCleanup(appContext)
        }
      } finally {
        onComplete?.invoke()
      }
    }
  }

  fun recordRoomUserActivity(nowMs: Long = System.currentTimeMillis()) {
    if (_activeRoomId.value != null) {
      lastRoomActivityAtMs = nowMs
    }
  }

  internal fun checkIdleAutoDisconnectNow(
    nowMs: Long = System.currentTimeMillis(),
    idleTimeoutMs: Long = IDLE_AUTO_DISCONNECT_MS,
  ): Boolean {
    // Users remain in the voice room and on their seat until they explicitly exit via Power-Off.
    return false
  }

  fun onAppBackgroundedOrScreenLocked(isScreenLocked: Boolean) {
    // Keep the user connected in the room and on their seat across screen lock or backgrounding.
    // The session closes only when the user explicitly taps the Exit / Power-Off control.
  }

  fun onNetworkConnectivityChanged(isConnected: Boolean) {
    if (!isConnected) {
      // Do not kick the user out on temporary network dips or Doze transitions; Agora auto-reconnects.
      return
    }
    appContext?.let { ctx ->
      viewModelScope.launch(Dispatchers.IO) {
        SeatPresenceTracker.flushPendingCleanup(ctx, currentUserId, _activeRoomId.value)
      }
    }
    val activeId = _activeRoomId.value
    if (activeId != null) {
      viewModelScope.launch {
        val profile = currentProfileOrDefault()
        runCatching { repository.touchRoomPresenceHeartbeat(activeId, profile) }
        val mySeat = activeRoomSeats.value.firstOrNull { it.occupantUid == currentUserId }
        if (mySeat != null) {
          runCatching { repository.touchSeatHeartbeat(activeId, mySeat.seatIndex.toInt()) }
        }
      }
    }
  }

  private fun leaveRoomOnNetworkLoss() {
    val roomId = _activeRoomId.value ?: return
    val seatHint = activeRoomSeats.value.firstOrNull { it.occupantUid == currentUserId }?.seatIndex?.toInt()
    SeatPresenceTracker.savePendingCleanup(
      context = appContext,
      presence = SeatPresenceTracker.ActivePresence(
        userId = currentUserId,
        roomId = roomId,
        seatIndex = seatHint,
        listenerCounted = true,
      ),
    )
    appContext?.let { ctx ->
      runCatching { ctx.stopService(Intent(ctx, SeatCleanupService::class.java)) }
    }
    stopMicEngine()
    roomMusicPlayer.stop()
    audioEngine.leaveRoomVoice()
    _activeFullScreenGift.value = null
    pendingGiftQueue.clear()
    latestRoomRemoteEventIds.clear()
    activeRoomVisitToken++
    _presenceReadyForVisitToken.value = -1L
    _hasServerClockCalibration.value = false
    _serverClockOffsetMs.value = 0L
    hasServerClockCalibration = false
    serverClockOffsetMs = 0L
    _roomJoinedAtMs.value = 0L
    lastRoomActivityAtMs = 0L
    _isRoomMinimized.value = false
    _activeRoomId.value = null
    _events.tryEmit("नेटवर्क कनेक्शन कट गया — आप रूम से बाहर आ गए हैं।")
    viewModelScope.launch(Dispatchers.IO) {
      flushActiveRoomVisitDuration()
      if (vacateRoomPresence(roomId, seatHint)) {
        SeatPresenceTracker.clearPendingCleanup(appContext)
      }
    }
  }

  private suspend fun startRoomVisitAuditLog(
    room: VoiceRoom,
    enteredAtMs: Long,
  ) {
    val profile = currentProfileOrDefault()
    repository.createActivityLog(
      userEmail = currentUserEmail,
      userName = profile.displayName,
      userAvatarUrl = profile.avatarUrl,
      activityType = "room_visit",
      roomId = room.id,
      roomTitle = room.title,
      roomCode = room.roomCode,
      enteredAtMs = enteredAtMs,
      exitedAtMs = enteredAtMs,
      durationSeconds = 0L,
    ).onSuccess { createdLogId ->
      if (_activeRoomId.value == room.id) {
        activeVisitLogId = createdLogId
        activeVisitEnteredAtMs = enteredAtMs
      } else {
        val exitedMs = System.currentTimeMillis()
        val durSec = ((exitedMs - enteredAtMs) / 1000L).coerceAtLeast(1L)
        runCatching { repository.updateRoomVisitDuration(createdLogId, exitedMs, durSec) }
      }
    }
  }

  private suspend fun flushActiveRoomVisitDuration() {
    val logId = activeVisitLogId ?: return
    val enteredMs = activeVisitEnteredAtMs
    activeVisitLogId = null
    activeVisitEnteredAtMs = 0L
    if (enteredMs <= 0L) return
    val exitedMs = System.currentTimeMillis()
    val durSec = ((exitedMs - enteredMs) / 1000L).coerceAtLeast(1L)
    runCatching { repository.updateRoomVisitDuration(logId, exitedMs, durSec) }
  }

  private suspend fun vacateRoomPresence(
    roomId: String,
    seatHint: Int?,
    adjustListenerCount: Boolean = true,
  ): Boolean {
    var ok = true
    runCatching { repository.vacateUserSeatsInRoom(roomId, seatHint).getOrThrow() }
      .onFailure { err ->
        ok = false
        Log.w(TAG, "Vacate seats error in $roomId", err)
      }
    runCatching { repository.removeRoomPresence(roomId, currentUserId).getOrThrow() }
      .onFailure { err ->
        ok = false
        Log.w(TAG, "Remove presence error in $roomId", err)
      }
    runCatching { repository.deleteUserJoinMessagesInRoom(roomId, currentUserId) }
    if (adjustListenerCount) {
      runCatching { repository.adjustListenerCount(roomId, -1L).getOrThrow() }
        .onFailure { err ->
          ok = false
          Log.w(TAG, "Decrement listenerCount error in $roomId", err)
        }
    }
    return ok
  }

  private suspend fun pruneStaleOccupantsAsHost(room: VoiceRoom, seats: List<RoomSeat>) {
    // Do not auto-evict users from seats or presence when heartbeats slow down (e.g. screen lock/silence).
    // Users leave seats/rooms only on explicit exit, moderator kick, or task removal.
    val presenceSnap = rawRoomPresenceSnapshot.value
    val allPresence = if (presenceSnap.roomId == room.id) presenceSnap.members else emptyList()
    val liveUids = buildSet {
      add(currentUserId)
      allPresence.forEach { member ->
        if (member.userId.isNotBlank()) add(member.userId)
      }
      seats.forEach { seat ->
        if (seat.occupantUid.isNotBlank()) add(seat.occupantUid)
      }
    }
    val desiredCount = liveUids.size.toLong().coerceAtLeast(1L)
    if (desiredCount != room.listenerCount) {
      runCatching { repository.syncRoomListenerCount(room.id, desiredCount) }
    }
  }

  private fun isNetworkConnected(): Boolean {
    val cm = registeredConnectivityManager
      ?: (appContext?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)
      ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
    if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
      sawValidatedInternet = true
    } else if (sawValidatedInternet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      return false
    }
    return true
  }

  private fun registerNetworkMonitor(ctx: Context) {
    val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
    registeredConnectivityManager = cm
    runCatching {
      val caps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
      if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true) {
        sawValidatedInternet = true
      }
    }
    val callback = object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        viewModelScope.launch { onNetworkConnectivityChanged(true) }
      }

      override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
        val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val hasValidated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        if (hasValidated) {
          sawValidatedInternet = true
        }
        val effectiveOnline = hasInternet && (!sawValidatedInternet || hasValidated)
        if (!effectiveOnline && !isNetworkConnected()) {
          viewModelScope.launch { onNetworkConnectivityChanged(false) }
        } else if (effectiveOnline) {
          viewModelScope.launch { onNetworkConnectivityChanged(true) }
        }
      }

      override fun onLost(network: Network) {
        viewModelScope.launch {
          // Slight grace check for immediate interface handoff (e.g. Wi-Fi -> 4G), disconnect immediately if offline
          delay(250L)
          if (!isNetworkConnected()) {
            onNetworkConnectivityChanged(false)
          }
        }
      }

      override fun onUnavailable() {
        viewModelScope.launch { onNetworkConnectivityChanged(false) }
      }
    }
    registeredNetworkCallback = callback
    val request = NetworkRequest.Builder()
      .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      .build()
    runCatching { cm.registerNetworkCallback(request, callback) }
  }

  // --- Seat & Live Mic Controls ---

  private fun isModerator(room: VoiceRoom, uid: String = currentUserId): Boolean =
    room.ownerId == uid || uid in room.managerUids

  fun onSeatTapped(seat: RoomSeat, hasAudioPermission: Boolean, onNeedAudioPermission: () -> Unit) {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    val canModerate = isModerator(room)
    viewModelScope.launch {
      when {
        seat.occupantUid == currentUserId -> {
          toggleMic(hasAudioPermission, onNeedAudioPermission)
        }
        seat.occupantUid.isEmpty() && !seat.isLocked -> {
          if (!hasAudioPermission) {
            onNeedAudioPermission()
          }
          val prevSeatIndices = activeRoomSeats.value
            .filter { it.occupantUid == currentUserId && it.seatIndex != seat.seatIndex }
            .map { it.seatIndex.toInt() }
          repository.moveToSeat(
            roomId = room.id,
            vacateSeatIndices = prevSeatIndices,
            targetSeatIndex = seat.seatIndex.toInt(),
            profile = currentProfileOrDefault(),
            preserveMuted = seat.isMuted,
          ).onSuccess {
            if (!seat.isMuted && hasAudioPermission) {
              _isMicMuted.value = false
              audioEngine.startCapture()
            } else if (seat.isMuted) {
              stopMicEngine()
            }
          }.onFailure { _events.tryEmit("सीट लेने में त्रुटि: ${it.message}") }
        }
        seat.isLocked && canModerate -> {
          repository.toggleSeatLock(room.id, seat.seatIndex.toInt(), lock = false)
        }
        seat.isLocked -> {
          _events.tryEmit("यह सीट लॉक की गई है।")
        }
        canModerate && seat.occupantUid.isNotEmpty() && seat.occupantUid != room.ownerId -> {
          repository.leaveSeat(room.id, seat.seatIndex.toInt())
          _events.tryEmit("${seat.occupantName} को सीट से हटाया गया।")
        }
      }
    }
  }

  fun leaveMySeat() {
    val roomId = _activeRoomId.value ?: return
    recordRoomUserActivity()
    val seatHint = activeRoomSeats.value.firstOrNull { it.occupantUid == currentUserId }?.seatIndex?.toInt()
    stopMicEngine()
    viewModelScope.launch {
      repository.vacateUserSeatsInRoom(roomId, seatHint)
    }
  }

  fun toggleSeatLock(seat: RoomSeat) {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    if (!isModerator(room)) return
    viewModelScope.launch {
      repository.toggleSeatLock(room.id, seat.seatIndex.toInt(), !seat.isLocked)
    }
  }

  fun toggleSeatMute(seat: RoomSeat, hasAudioPermission: Boolean, onNeedAudioPermission: () -> Unit) {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    if (seat.occupantUid == currentUserId) {
      toggleMic(hasAudioPermission, onNeedAudioPermission)
      return
    }
    if (!isModerator(room) || seat.occupantUid == room.ownerId || seat.occupantUid in _protectedAdminUids.value) {
      if (seat.occupantUid in _protectedAdminUids.value) {
        _events.tryEmit("सुपर एडमिन को म्यूट नहीं किया जा सकता।")
      }
      return
    }
    val nextMuted = !seat.isMuted
    viewModelScope.launch {
      repository.updateSeatAudioState(
        roomId = room.id,
        seatIndex = seat.seatIndex.toInt(),
        isMuted = nextMuted,
        isSpeaking = false,
      )
    }
  }

  fun kickSeatOccupant(seat: RoomSeat) {
    if (seat.occupantUid.isBlank()) return
    recordRoomUserActivity()
    kickRoomMember(
      targetUid = seat.occupantUid,
      targetName = seat.occupantName,
      targetAvatarUrl = seat.occupantAvatarUrl,
    )
  }

  fun kickRoomMember(
    targetUid: String,
    targetName: String,
    targetAvatarUrl: String,
    reason: String = "रूम नियम उल्लंघन",
  ) {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    if (!isRoomKickTargetAllowed(
        isActorModerator = isModerator(room),
        actorUid = currentUserId,
        roomOwnerId = room.ownerId,
        targetUid = targetUid,
        protectedAdminUids = _protectedAdminUids.value,
      )
    ) {
      when {
        targetUid == room.ownerId -> _events.tryEmit("रूम ओनर को किक आउट नहीं किया जा सकता।")
        targetUid in _protectedAdminUids.value -> _events.tryEmit("सुपर एडमिन को किसी भी रूम से किक आउट नहीं किया जा सकता।")
      }
      return
    }
    val actorProfile = currentProfileOrDefault()
    val actorRole = if (room.ownerId == currentUserId) "owner" else "manager"
    val seatHint = activeRoomSeats.value.firstOrNull { it.occupantUid == targetUid }?.seatIndex?.toInt()
    val safeTargetName = targetName.ifBlank { "सदस्य" }
    viewModelScope.launch {
      if (repository.isAdminUid(targetUid)) {
        _events.tryEmit("सुपर एडमिन को किसी भी रूम से किक आउट नहीं किया जा सकता।")
        return@launch
      }
      repository.vacateUserSeatsInRoom(room.id, seatHint, targetUid = targetUid)
      runCatching { repository.removeRoomPresence(room.id, targetUid) }
      runCatching { repository.deleteUserJoinMessagesInRoom(room.id, targetUid) }
      repository.createRoomKickLog(
        room = room,
        actor = actorProfile,
        actorRole = actorRole,
        targetUid = targetUid,
        targetName = safeTargetName,
        targetAvatarUrl = targetAvatarUrl,
        reason = reason,
      ).onSuccess {
        _events.tryEmit("$safeTargetName को रूम से किक आउट किया गया।")
      }.onFailure { err ->
        _events.tryEmit("किक आउट करने में त्रुटि: ${err.message}")
      }
    }
  }

  fun removeKickLog(log: RoomKickLog) {
    val room = activeRoom.value ?: return
    if (room.ownerId != currentUserId) {
      _events.tryEmit("सिर्फ़ रूम के मुख्य मालिक (ओनर) ही किक आउट लिस्ट से हटा सकते हैं।")
      return
    }
    viewModelScope.launch {
      repository.removeUserFromRoomKickList(
        roomId = room.id,
        logId = log.id,
        targetUid = log.targetUid,
      ).onSuccess {
        val name = log.targetName.ifBlank { "यूज़र" }
        _events.tryEmit("$name को किक आउट से हटा दिया गया — अब वे रूम में वापस आ सकते हैं।")
      }.onFailure { err ->
        _events.tryEmit("किक आउट हटाने में त्रुटि: ${err.message}")
      }
    }
  }

  fun sitOnFirstAvailableSeat(hasAudioPermission: Boolean, onNeedAudioPermission: () -> Unit) {
    val firstOpenSeat = activeRoomSeats.value.firstOrNull { it.occupantUid.isBlank() && !it.isLocked }
    if (firstOpenSeat == null) {
      _events.tryEmit("अभी कोई खाली सीट उपलब्ध नहीं है।")
      return
    }
    onSeatTapped(firstOpenSeat, hasAudioPermission, onNeedAudioPermission)
  }

  fun loadUserProfile(uid: String) {
    if (uid.isBlank()) return
    viewModelScope.launch {
      val fetched = repository.getUserProfile(uid) ?: return@launch
      _memberProfiles.update { it + (uid to fetched) }
    }
    loadUserReceivedGifts(uid)
  }

  fun loadUserReceivedGifts(uid: String) {
    val cleanUid = uid.trim()
    if (cleanUid.isBlank() || cleanUid.equals("all", ignoreCase = true)) return
    viewModelScope.launch {
      val fetched = repository.fetchReceivedGiftsForUser(cleanUid)
      _userReceivedGiftsMap.update { it + (cleanUid to fetched) }
    }
  }

  fun blockUser(
    uid: String,
    displayName: String,
    avatarUrl: String = "",
  ) {
    if (uid.isBlank() || uid == currentUserId) return
    val resolvedName = displayName.ifBlank { _memberProfiles.value[uid]?.displayName.orEmpty().ifBlank { "यूज़र" } }
    val resolvedAvatar = avatarUrl.ifBlank { _memberProfiles.value[uid]?.avatarUrl.orEmpty() }
    val updated = _localBlockedUserIds.value + uid
    _localBlockedUserIds.value = updated
    blockPrefs?.edit()?.putStringSet(KEY_BLOCKED_UIDS, updated)?.apply()
    val room = activeRoom.value
    val seatHint = activeRoomSeats.value.firstOrNull { it.occupantUid == uid }?.seatIndex?.toInt()
    viewModelScope.launch {
      repository.blockUser(
        blockedUid = uid,
        blockedName = resolvedName,
        blockedAvatarUrl = resolvedAvatar,
        blockedNumericId = SwarUserIdentity.numericIdForUid(uid),
      )
      if (room != null && room.ownerId == currentUserId) {
        if (seatHint != null) {
          runCatching { repository.leaveSeat(room.id, seatHint) }
        }
        runCatching { repository.removeRoomPresence(room.id, uid) }
        runCatching { repository.deleteUserJoinMessagesInRoom(room.id, uid) }
      }
    }
    _events.tryEmit("$resolvedName को ब्लॉक किया गया — अब वे आपके रूम और इनबॉक्स चैट में नहीं आ पाएंगे।")
  }

  fun unblockUser(uid: String, displayName: String) {
    if (uid.isBlank()) return
    val updated = _localBlockedUserIds.value - uid
    _localBlockedUserIds.value = updated
    blockPrefs?.edit()?.putStringSet(KEY_BLOCKED_UIDS, updated)?.apply()
    viewModelScope.launch {
      repository.unblockUser(uid)
    }
    val safeName = displayName.ifBlank { _memberProfiles.value[uid]?.displayName.orEmpty().ifBlank { "यूज़र" } }
    _events.tryEmit("$safeName को अनब्लॉक किया गया।")
  }

  fun toggleMic(hasAudioPermission: Boolean, onNeedAudioPermission: () -> Unit) {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    val mySeat = activeRoomSeats.value.firstOrNull { it.occupantUid == currentUserId }
    if (mySeat == null) {
      _events.tryEmit("बोलने के लिए पहले किसी खाली सीट पर बैठें।")
      return
    }
    if (!hasAudioPermission) {
      onNeedAudioPermission()
      return
    }
    val nextMuted = !_isMicMuted.value
    _isMicMuted.value = nextMuted
    audioEngine.updateSeatPublishState(isSeated = true, isMuted = nextMuted)
    if (!nextMuted && !audioEngine.isAgoraConfigured) {
      _events.tryEmit("लाइव मल्टी-यूज़र आवाज़ के लिए AI Studio Secrets में AGORA_APP_ID जोड़ें।")
    }
    viewModelScope.launch {
      repository.updateSeatAudioState(
        roomId = room.id,
        seatIndex = mySeat.seatIndex.toInt(),
        isMuted = nextMuted,
        isSpeaking = false,
      )
    }
  }

  fun onAudioPermissionGranted() {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    val mySeat = activeRoomSeats.value.firstOrNull { it.occupantUid == currentUserId } ?: return
    _isMicMuted.value = false
    audioEngine.updateSeatPublishState(isSeated = true, isMuted = false)
    audioEngine.refreshAudioRouting()
    viewModelScope.launch {
      repository.updateSeatAudioState(room.id, mySeat.seatIndex.toInt(), isMuted = false, isSpeaking = false)
    }
  }

  fun toggleSpeaker() {
    recordRoomUserActivity()
    val next = !_isSpeakerOn.value
    _isSpeakerOn.value = next
    audioEngine.setSpeakerphone(next)
    roomMusicPlayer.setSpeakerMuted(!next)
  }

  fun toggleMonitorLoopback() {
    recordRoomUserActivity()
    val next = !_isMonitorLoopbackOn.value
    _isMonitorLoopbackOn.value = next
    audioEngine.monitorLoopbackEnabled = next
  }

  private fun stopMicEngine() {
    _isMicMuted.value = true
    audioEngine.updateSeatPublishState(isSeated = false, isMuted = true)
  }

  // --- Room Real-Time Text Chat & Gifts ---

  fun sendRoomText(
    text: String,
    messageType: String = "text",
    emojiId: String = "",
    emojiImageUrl: String = "",
    emojiSymbol: String = "",
  ) {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    if (text.isBlank()) return
    val profile = currentProfileOrDefault()
    viewModelScope.launch {
      repository.sendRoomMessage(
        room = room,
        sender = profile,
        text = text,
        messageType = messageType,
        emojiId = emojiId,
        emojiImageUrl = emojiImageUrl,
        emojiSymbol = emojiSymbol,
      ).onSuccess {
        if (messageType in listOf("text", "emoji")) {
          runCatching {
            repository.createActivityLog(
              userEmail = currentUserEmail,
              userName = profile.displayName,
              userAvatarUrl = profile.avatarUrl,
              activityType = "room_chat",
              roomId = room.id,
              roomTitle = room.title,
              roomCode = room.roomCode,
              textContent = text,
              enteredAtMs = System.currentTimeMillis(),
            )
          }
        }
      }.onFailure {
        _events.tryEmit("संदेश भेजा नहीं जा सका")
      }
    }
  }

  fun updateRoomSettings(title: String, backgroundTheme: String, welcomeNotice: String) {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    viewModelScope.launch {
      repository.updateRoomSettings(room.id, title, backgroundTheme, welcomeNotice)
        .onSuccess { _events.tryEmit("रूम सेटिंग्स अपडेट हो गईं") }
        .onFailure { _events.tryEmit("सेटिंग्स अपडेट विफल") }
    }
  }

  fun updateRoomIdentity(
    title: String,
    welcomeNotice: String,
    newCoverUri: Uri?,
    newCoverLink: String,
  ) {
    val room = activeRoom.value ?: return
    if (room.ownerId != currentUserId) return
    viewModelScope.launch {
      var resolvedCover: String? = null
      if (newCoverUri != null) {
        _isUploadingMedia.value = true
        val upload = supabaseStorage.uploadMediaFromUri(
          uri = newCoverUri,
          folder = "covers",
          uid = currentUserId,
          isVideo = false,
        )
        _isUploadingMedia.value = false
        upload.onSuccess { resolvedCover = it }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "रूम DP अपलोड विफल रहा")
            return@launch
          }
      } else if (newCoverLink.isNotBlank()) {
        val link = VideoLinkResolver.extractFirstHttpUrl(newCoverLink).ifBlank { newCoverLink.trim() }
        if (!link.startsWith("http", ignoreCase = true)) {
          _events.tryEmit("कृपया मान्य रूम DP लिंक डालें।")
          return@launch
        }
        resolvedCover = link
      }
      repository.updateRoomIdentity(
        roomId = room.id,
        title = title,
        welcomeNotice = welcomeNotice,
        coverUrl = resolvedCover,
      ).onSuccess {
        _events.tryEmit("रूम DP और नाम अपडेट हो गए!")
      }.onFailure { err ->
        _events.tryEmit(err.message ?: "रूम जानकारी अपडेट विफल")
      }
    }
  }

  fun updateRoomTheme(
    backgroundTheme: String,
    customThemeUri: Uri?,
    customThemeLink: String,
  ) {
    val room = activeRoom.value ?: return
    if (room.ownerId != currentUserId) return
    viewModelScope.launch {
      var themeUrl = ""
      var effectiveTheme = backgroundTheme
      if (customThemeUri != null) {
        _isUploadingMedia.value = true
        val upload = supabaseStorage.uploadMediaFromUri(
          uri = customThemeUri,
          folder = "room_themes",
          uid = currentUserId,
          isVideo = false,
        )
        _isUploadingMedia.value = false
        upload.onSuccess {
          themeUrl = it
          effectiveTheme = "custom"
        }.onFailure { err ->
          _events.tryEmit(err.message ?: "थीम बैकग्राउंड अपलोड विफल रहा")
          return@launch
        }
      } else if (customThemeLink.isNotBlank()) {
        val link = VideoLinkResolver.extractFirstHttpUrl(customThemeLink).ifBlank { customThemeLink.trim() }
        if (!link.startsWith("http", ignoreCase = true)) {
          _events.tryEmit("कृपया मान्य बैकग्राउंड थीम लिंक डालें।")
          return@launch
        }
        themeUrl = link
        effectiveTheme = "custom"
      } else if (backgroundTheme == "custom" && room.themeBackgroundUrl.isNotBlank()) {
        themeUrl = room.themeBackgroundUrl
      }
      repository.updateRoomTheme(
        roomId = room.id,
        backgroundTheme = effectiveTheme,
        themeBackgroundUrl = themeUrl,
      ).onSuccess {
        _events.tryEmit("रूम थीम सभी सदस्यों के लिए अपडेट हो गई!")
      }.onFailure { err ->
        _events.tryEmit(err.message ?: "रूम थीम अपडेट विफल")
      }
    }
  }

  fun addRoomManagerByNumericId(numericIdInput: String) {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    if (room.ownerId != currentUserId) return
    val cleanId = numericIdInput.filter { it.isDigit() }
    if (cleanId.length != 10) {
      _events.tryEmit("कृपया सही 10-अंकों का यूज़र ID नंबर दर्ज करें।")
      return
    }
    if (room.managerUids.size >= 5) {
      _events.tryEmit("एक रूम में अधिकतम 5 मैनेजर ही बन सकते हैं।")
      return
    }
    viewModelScope.launch {
      val ownCanonicalId = SwarUserIdentity.numericIdForAccount(currentUserId, currentUserEmail)
      var targetUid = if (cleanId == ownCanonicalId) {
        currentUserId
      } else {
        _memberProfiles.value.keys.firstOrNull {
          SwarUserIdentity.numericIdForUid(it) == cleanId
        } ?: activeRoomPresence.value.firstOrNull {
          SwarUserIdentity.numericIdForUid(it.userId) == cleanId
        }?.userId ?: activeRoomSeats.value.firstOrNull {
          it.occupantUid.isNotBlank() && SwarUserIdentity.numericIdForUid(it.occupantUid) == cleanId
        }?.occupantUid
      }

      var resolvedName = ""
      if (targetUid == null) {
        val lookup = repository.findUserByNumericId(cleanId)
        if (lookup != null && lookup.userId.isNotBlank()) {
          targetUid = lookup.userId
          resolvedName = lookup.displayName
          if (targetUid !in _memberProfiles.value) {
            _memberProfiles.update {
              it + (targetUid to UserProfile(
                id = targetUid,
                userId = targetUid,
                displayName = lookup.displayName,
                avatarUrl = lookup.avatarUrl,
              ))
            }
          }
        }
      } else {
        resolvedName = _memberProfiles.value[targetUid]?.displayName.orEmpty()
      }

      if (targetUid.isNullOrBlank()) {
        _events.tryEmit("ID $cleanId वाला कोई सक्रिय यूज़र नहीं मिला।")
        return@launch
      }
      if (targetUid == room.ownerId) {
        _events.tryEmit("रूम होस्ट पहले से पूर्ण एडमिन हैं।")
        return@launch
      }
      if (targetUid in room.managerUids) {
        _events.tryEmit("यह यूज़र पहले से रूम मैनेजर है।")
        return@launch
      }

      val nextList = (room.managerUids + targetUid).distinct().take(5)
      repository.updateRoomManagers(room.id, nextList)
        .onSuccess {
          val label = resolvedName.ifBlank { "ID $cleanId" }
          _events.tryEmit("$label को रूम मैनेजर बनाया गया (${nextList.size}/5)।")
        }
        .onFailure { err ->
          _events.tryEmit(err.message ?: "मैनेजर जोड़ने में त्रुटि")
        }
    }
  }

  fun removeRoomManager(targetUid: String) {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    if (room.ownerId != currentUserId || targetUid.isBlank()) return
    val nextList = room.managerUids.filterNot { it == targetUid }
    viewModelScope.launch {
      repository.updateRoomManagers(room.id, nextList)
        .onSuccess { _events.tryEmit("मैनेजर हटाया गया।") }
        .onFailure { err -> _events.tryEmit(err.message ?: "मैनेजर हटाने में त्रुटि") }
    }
  }

  fun updateRoomPinLock(enabled: Boolean, pin: String) {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    if (room.ownerId != currentUserId) return
    val cleanPin = pin.filter { it.isDigit() }.take(8)
    if (enabled && cleanPin.length !in 4..8) {
      _events.tryEmit("रूम लॉक करने के लिए 4 से 8 अंकों का पिन कोड डालें।")
      return
    }
    viewModelScope.launch {
      repository.updateRoomPinLock(room.id, enabled, cleanPin)
        .onSuccess {
          _events.tryEmit(if (enabled) "🔒 रूम पिन लॉक सक्रिय हो गया ($cleanPin)।" else "🔓 रूम पिन लॉक हटा दिया गया।")
        }
        .onFailure { err ->
          _events.tryEmit(err.message ?: "रूम पिन अपडेट विफल")
        }
    }
  }

  fun resizeRoomSeats(targetCount: Int) {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    if (room.ownerId != currentUserId) return
    val clamped = targetCount.coerceIn(1, 22)
    viewModelScope.launch {
      repository.resizeRoomSeats(room, clamped)
        .onSuccess { _events.tryEmit("रूम की सीट संख्या $clamped कर दी गई।") }
        .onFailure { err -> _events.tryEmit(err.message ?: "सीट संख्या बदलने में त्रुटि") }
    }
  }

  fun scanAllMemoryCardMusic() {
    val ctx = appContext?.applicationContext ?: return
    recordRoomUserActivity()
    if (_isScanningMusic.value) return
    viewModelScope.launch {
      _isScanningMusic.value = true
      try {
        val savedTrees = musicTreePrefs?.getStringSet("tree_uris", emptySet()).orEmpty().toSet()
        val found = runCatching {
          DeviceMusicScanner.scanAllDeviceMusic(ctx, savedTrees)
        }.getOrElse { emptyList() }
        _scannedMusicTracks.value = found
        _hasScannedMusicOnce.value = true
      } finally {
        _isScanningMusic.value = false
      }
    }
  }

  fun addAndScanMusicFolderTree(treeUri: Uri) {
    val ctx = appContext?.applicationContext ?: return
    recordRoomUserActivity()
    DeviceMusicScanner.takePersistableFolderPermission(ctx, treeUri)
    val existing = musicTreePrefs?.getStringSet("tree_uris", emptySet()).orEmpty().toSet()
    musicTreePrefs?.edit()?.putStringSet("tree_uris", existing + treeUri.toString())?.apply()
    scanAllMemoryCardMusic()
  }

  fun playScannedMusicTrack(track: DeviceMusicTrack) {
    recordRoomUserActivity()
    viewModelScope.launch {
      roomMusicPlayer.playFromUri(track.uri, preferredTitle = track.title)
        .onSuccess { title ->
          _events.tryEmit("🎵 बज रहा है: $title")
        }
        .onFailure { err ->
          _events.tryEmit(err.message ?: "संगीत फ़ाइल चलाई नहीं जा सकी।")
        }
    }
  }

  fun playNextScannedTrack() {
    recordRoomUserActivity()
    val list = _scannedMusicTracks.value
    if (list.isEmpty()) return
    val currentUri = roomMusicPlayer.state.value.activeTrackUri
    val idx = list.indexOfFirst { it.uri.toString() == currentUri }
    val next = if (idx >= 0) list[(idx + 1) % list.size] else list.first()
    playScannedMusicTrack(next)
  }

  fun playPreviousScannedTrack() {
    recordRoomUserActivity()
    val list = _scannedMusicTracks.value
    if (list.isEmpty()) return
    val currentUri = roomMusicPlayer.state.value.activeTrackUri
    val idx = list.indexOfFirst { it.uri.toString() == currentUri }
    val prev = if (idx > 0) list[idx - 1] else list.last()
    playScannedMusicTrack(prev)
  }

  fun pickAndPlayRoomMusic(uri: Uri) {
    recordRoomUserActivity()
    viewModelScope.launch {
      roomMusicPlayer.playFromUri(uri)
        .onSuccess { title ->
          _events.tryEmit("🎵 बज रहा है: $title")
        }
        .onFailure { err ->
          _events.tryEmit(err.message ?: "संगीत फ़ाइल चलाई नहीं जा सकी।")
        }
    }
  }

  fun toggleRoomMusicPlayPause() {
    recordRoomUserActivity()
    roomMusicPlayer.togglePlayPause()
  }

  fun stopRoomMusic() {
    recordRoomUserActivity()
    roomMusicPlayer.stop()
  }

  fun setRoomMusicVolume(percent: Int) {
    recordRoomUserActivity()
    roomMusicPlayer.setVolume(percent)
  }

  // --- 1-on-1 Direct Messaging ---

  fun openConversation(conversationId: String) {
    _activeConversationId.value = conversationId
  }

  fun closeConversation() {
    _activeConversationId.value = null
  }

  fun startDirectChatWith(
    otherUid: String,
    otherName: String,
    otherAvatarUrl: String,
    onReady: (String) -> Unit,
  ) {
    if (otherUid.isBlank() || otherUid == currentUserId) return
    if (otherUid in blockedUserIds.value) {
      _events.tryEmit("आपने इस यूज़र को ब्लॉक किया हुआ है — चैट करने के लिए पहले अनब्लॉक करें।")
      return
    }
    if (otherUid in blockedByUserIds.value) {
      _events.tryEmit("इस यूज़र ने आपको ब्लॉक कर दिया है — आप उन्हें मैसेज नहीं कर सकते।")
      return
    }
    viewModelScope.launch {
      if (repository.isBlockedBetween(currentUserId, otherUid)) {
        _events.tryEmit("ब्लॉक होने के कारण इनबॉक्स चैट शुरू नहीं हो सकती।")
        return@launch
      }
      repository.startOrGetConversation(
        currentUser = currentProfileOrDefault(),
        otherUid = otherUid,
        otherName = otherName,
        otherAvatarUrl = otherAvatarUrl,
      ).onSuccess { convoId ->
        _activeConversationId.value = convoId
        onReady(convoId)
      }.onFailure {
        _events.tryEmit("चैट शुरू नहीं हो सकी")
      }
    }
  }

  fun sendDirectMessage(conversation: Conversation, text: String) {
    if (text.isBlank()) return
    val profile = currentProfileOrDefault()
    val targetUid = conversation.participantUids.firstOrNull { it != currentUserId }.orEmpty()
    if (targetUid in blockedUserIds.value || targetUid in blockedByUserIds.value) {
      val msg = if (targetUid in blockedUserIds.value) {
        "आपने इस यूज़र को ब्लॉक किया हुआ है — मैसेज भेजने के लिए पहले अनब्लॉक करें।"
      } else {
        "इस यूज़र ने आपको ब्लॉक कर दिया है — आप मैसेज नहीं भेज सकते।"
      }
      _events.tryEmit(msg)
      return
    }
    val targetName = conversation.participantNames[targetUid].orEmpty().ifBlank { "Swar Friend" }
    val targetNumericId = if (targetUid.isNotBlank()) SwarUserIdentity.numericIdForUid(targetUid) else ""
    viewModelScope.launch {
      if (repository.isBlockedBetween(currentUserId, targetUid)) {
        _events.tryEmit("ब्लॉक होने के कारण मैसेज नहीं भेजा जा सकता।")
        return@launch
      }
      repository.sendDirectMessage(
        conversationId = conversation.id,
        participantUids = conversation.participantUids,
        senderName = profile.displayName,
        text = text,
      ).onSuccess {
        runCatching {
          repository.createActivityLog(
            userEmail = currentUserEmail,
            userName = profile.displayName,
            userAvatarUrl = profile.avatarUrl,
            activityType = "inbox_chat",
            conversationId = conversation.id,
            targetUid = targetUid,
            targetNumericId = targetNumericId,
            targetName = targetName,
            textContent = text,
            enteredAtMs = System.currentTimeMillis(),
          )
        }
      }.onFailure {
        _events.tryEmit("संदेश भेजा नहीं जा सका")
      }
    }
  }

  fun sendDirectImageMessage(conversation: Conversation, imageUri: Uri) {
    val profile = currentProfileOrDefault()
    val targetUid = conversation.participantUids.firstOrNull { it != currentUserId }.orEmpty()
    if (targetUid in blockedUserIds.value || targetUid in blockedByUserIds.value) {
      _events.tryEmit("ब्लॉक होने के कारण फ़ोटो / चैट नहीं भेजी जा सकती।")
      return
    }
    val targetName = conversation.participantNames[targetUid].orEmpty().ifBlank { "Swar Friend" }
    val targetNumericId = if (targetUid.isNotBlank()) SwarUserIdentity.numericIdForUid(targetUid) else ""
    viewModelScope.launch {
      if (repository.isBlockedBetween(currentUserId, targetUid)) {
        _events.tryEmit("ब्लॉक होने के कारण फ़ोटो नहीं भेजी जा सकती।")
        return@launch
      }
      _isUploadingMedia.value = true
      val upload = supabaseStorage.uploadMediaFromUri(
        uri = imageUri,
        folder = "dm_media",
        uid = currentUserId,
        isVideo = false,
      )
      _isUploadingMedia.value = false
      upload.onSuccess { publicUrl ->
        val caption = "📷 फोटो / DP भेजा"
        repository.sendDirectMessage(
          conversationId = conversation.id,
          participantUids = conversation.participantUids,
          senderName = profile.displayName,
          text = caption,
          mediaUrl = publicUrl,
          mediaType = "image",
        ).onSuccess {
          runCatching {
            repository.createActivityLog(
              userEmail = currentUserEmail,
              userName = profile.displayName,
              userAvatarUrl = profile.avatarUrl,
              activityType = "inbox_media",
              conversationId = conversation.id,
              targetUid = targetUid,
              targetNumericId = targetNumericId,
              targetName = targetName,
              textContent = caption,
              mediaUrl = publicUrl,
              enteredAtMs = System.currentTimeMillis(),
            )
          }
          _events.tryEmit("फ़ोटो / DP इनबॉक्स में भेजा गया!")
        }.onFailure {
          _events.tryEmit("फ़ोटो संदेश भेजा नहीं जा सका")
        }
      }.onFailure { err ->
        _events.tryEmit(err.message ?: "फ़ोटो अपलोड विफल")
      }
    }
  }

  // --- First-Time Onboarding & Admin Audit Report / Block Management ---

  fun completeFirstTimeOnboarding(
    dobIso: String,
    locationResult: CapturedLocationResult,
    termsAccepted: Boolean,
    onSuccess: () -> Unit = {},
  ) {
    if (!locationResult.isValidCaptured) {
      _events.tryEmit("बिना लोकेशन प्राप्त हुए अंदर प्रवेश की अनुमति नहीं है। कृपया पहले लाइव लोकेशन प्राप्त करें।")
      return
    }
    val age = AuditDateLocationHelper.calculateAgeYears(dobIso)
    if (dobIso.isBlank() || age !in 18..120) {
      _events.tryEmit("कृपया 18+ उम्र और मान्य जन्मतिथि दर्ज करें (कम से कम 18 वर्ष आयु आवश्यक है)।")
      return
    }
    if (!termsAccepted) {
      _events.tryEmit("कृपया आगे बढ़ने से पहले नियम Accept बटन / बॉक्स को टिक करें।")
      return
    }
    viewModelScope.launch {
      _isSubmittingOnboarding.value = true
      try {
        val profile = currentProfileOrDefault()
        repository.saveOnboardingAuditProfile(
          userEmail = currentUserEmail,
          displayName = profile.displayName.ifBlank { initialDisplayName },
          avatarUrl = profile.avatarUrl.ifBlank { initialAvatarUrl },
          dobIso = dobIso,
          locationLabel = locationResult.label,
          locationLat = locationResult.lat,
          locationLng = locationResult.lng,
          locationStatus = locationResult.status,
          termsAccepted = true,
          onboardingCompleted = true,
        ).onSuccess {
          _events.tryEmit("सत्यापन पूरा हुआ! SwarRoom में आपका स्वागत है 🎉")
          onSuccess()
        }.onFailure { err ->
          _events.tryEmit(err.message ?: "जानकारी सहेजने में त्रुटि हुई")
        }
      } finally {
        _isSubmittingOnboarding.value = false
      }
    }
  }

  fun setUserBlockedByAdmin(
    targetUid: String,
    targetName: String,
    blocked: Boolean,
  ) {
    if (!isAdminUser) {
      _events.tryEmit("केवल एडमिन ही यूज़र को ब्लॉक/अनब्लॉक कर सकते हैं।")
      return
    }
    if (targetUid == currentUserId) {
      _events.tryEmit("आप स्वयं को ब्लॉक नहीं कर सकते।")
      return
    }
    viewModelScope.launch {
      repository.setUserBlockedByAdmin(targetUid, blocked)
        .onSuccess {
          val safeName = targetName.ifBlank { "यूज़र" }
          _events.tryEmit(
            if (blocked) "$safeName को एडमिन द्वारा ब्लॉक कर दिया गया।" else "$safeName को अनब्लॉक कर दिया गया।"
          )
        }
        .onFailure { err ->
          _events.tryEmit(err.message ?: "ब्लॉक स्थिति बदलने में त्रुटि")
        }
    }
  }

  fun refreshAndPurgeExpiredAuditLogs() {
    if (!isAdminUser || _isPurgingExpiredLogs.value) return
    viewModelScope.launch {
      _isPurgingExpiredLogs.value = true
      try {
        val mergedCount = runCatching {
          repository.consolidateDuplicateEmailAccountsAsAdmin().getOrDefault(0)
        }.getOrDefault(0)
        repository.purgeExpiredActivityLogs()
          .onSuccess { deletedCount ->
            val msg = when {
              mergedCount > 0 && deletedCount > 0 ->
                "$mergedCount डुप्लीकेट खाते एक Gmail ID में मर्ज हुए और $deletedCount एक्सपायर लॉग्स हटाए गए।"
              mergedCount > 0 ->
                "$mergedCount डुप्लीकेट खाते एक Gmail ID में मर्ज कर दिए गए।"
              deletedCount > 0 ->
                "7 महीने से पुराने $deletedCount लॉग्स ऑटो-डिलीट किए गए।"
              else ->
                "7 माह डेटा अपडेटेड है (कोई एक्सपायर लॉग नहीं मिला)।"
            }
            _events.tryEmit(msg)
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "पुराने लॉग हटाने में त्रुटि")
          }
      } finally {
        _isPurgingExpiredLogs.value = false
      }
    }
  }

  fun resetAllTestUsersAndRoomsAsAdmin(onComplete: () -> Unit = {}) {
    if (!isAdminUser) {
      _events.tryEmit("केवल एडमिन ही टेस्ट डेटा रीसेट कर सकते हैं।")
      return
    }
    if (_isResettingTestData.value) return

    viewModelScope.launch {
      _isResettingTestData.value = true
      try {
        // Leave any active room cleanly BEFORE deleting rooms/users to avoid stale presence/music races
        val currentRoomId = _activeRoomId.value
        val seatHint = activeRoomSeats.value.firstOrNull { it.occupantUid == currentUserId }?.seatIndex?.toInt()
        _activeFullScreenGift.value = null
        _activeRocketLaunchEvent.value = null
        pendingGiftQueue.clear()
        latestRoomRemoteEventIds.clear()
        activeRoomVisitToken++
        _presenceReadyForVisitToken.value = -1L
        _hasServerClockCalibration.value = false
        _serverClockOffsetMs.value = 0L
        hasServerClockCalibration = false
        serverClockOffsetMs = 0L
        _roomJoinedAtMs.value = 0L
        lastRoomActivityAtMs = 0L
        _isRoomMinimized.value = false
        _activeRoomId.value = null
        _activeConversationId.value = null
        stopMicEngine()
        roomMusicPlayer.stop()
        audioEngine.leaveRoomVoice()
        appContext?.let { ctx ->
          runCatching { ctx.stopService(Intent(ctx, SeatCleanupService::class.java)) }
          SeatPresenceTracker.clearSession(ctx)
        }
        if (currentRoomId != null) {
          runCatching { flushActiveRoomVisitDuration() }
          runCatching { vacateRoomPresence(currentRoomId, seatHint) }
        }

        repository.resetAllTestUsersAndRoomsAsAdmin()
          .onSuccess { summary ->
            _lastAdminResetSummary.value = summary
            _lastAdminCoinGrant.value = null
            _lastAdminLevelUpdate.value = null
            _memberProfiles.value = emptyMap()
            _claimedLevelTiers.value = emptySet()
            seenGiftEventIds.clear()
            seenMarqueeEventIds.clear()
            seenRocketLaunchIds.clear()
            seenKickLogIds.clear()
            _events.tryEmit(
              "ताज़ा शुरुआत तैयार! ${summary.deletedUsersCount} यूज़र प्रोफ़ाइल व ${summary.deletedRoomsCount} रूम डिलीट हुए। सभी अपलोड किए गए फ़्रेम, गिफ्ट, इमोजी और वीडियो सुरक्षित हैं।"
            )
            onComplete()
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "टेस्ट डेटा रीसेट करने में त्रुटि हुई।")
          }
      } finally {
        _isResettingTestData.value = false
      }
    }
  }

  fun deleteSingleTestUserAsAdmin(
    targetUid: String,
    targetName: String,
    onDeleted: () -> Unit = {},
  ) {
    if (!isAdminUser) {
      _events.tryEmit("केवल एडमिन ही यूज़र खाता डिलीट कर सकते हैं।")
      return
    }
    if (targetUid.isBlank()) return
    if (targetUid == currentUserId) {
      _events.tryEmit("अपना एडमिन खाता हटाने के लिए 'सभी टेस्ट यूज़र्स व रूम रीसेट करें' का उपयोग करें।")
      return
    }
    if (_isResettingTestData.value) return

    viewModelScope.launch {
      _isResettingTestData.value = true
      try {
        repository.deleteSingleTestUserAsAdmin(targetUid)
          .onSuccess {
            val safeName = targetName.ifBlank { "यूज़र" }
            _memberProfiles.update { it - targetUid }
            _events.tryEmit("$safeName का खाता, बायोडाटा और बनाए गए रूम डिलीट कर दिए गए।")
            onDeleted()
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "यूज़र डिलीट करने में त्रुटि हुई।")
          }
      } finally {
        _isResettingTestData.value = false
      }
    }
  }

  private fun canPerformRechargeAction(): Boolean = isAdminUser || _isRechargeAgent.value

  fun grantRechargeAgentByNumericId(numericId: String) {
    if (!isAdminUser) {
      _events.tryEmit("केवल सुपर एडमिन ही रिचार्ज एजेंट जोड़ सकते हैं।")
      return
    }
    val cleanId = numericId.filter { it.isDigit() }
    if (cleanId.length != 10) {
      _events.tryEmit("कृपया सही 10 अंकों की यूज़र ID दर्ज करें।")
      return
    }
    if (_isUpdatingRechargeAgent.value) return
    viewModelScope.launch {
      _isUpdatingRechargeAgent.value = true
      try {
        repository.grantRechargeAgentByNumericId(cleanId)
          .onSuccess { record ->
            _events.tryEmit("${record.displayName} (ID: ${record.numericId}) को केवल रिचार्ज करने का एक्सेस दिया गया!")
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "रिचार्ज एजेंट जोड़ने में त्रुटि हुई।")
          }
      } finally {
        _isUpdatingRechargeAgent.value = false
      }
    }
  }

  fun revokeRechargeAgent(agentUid: String) {
    if (!isAdminUser) {
      _events.tryEmit("केवल सुपर एडमिन ही रिचार्ज एजेंट हटा सकते हैं।")
      return
    }
    if (_isUpdatingRechargeAgent.value) return
    viewModelScope.launch {
      _isUpdatingRechargeAgent.value = true
      try {
        repository.revokeRechargeAgent(agentUid)
          .onSuccess {
            _events.tryEmit("रिचार्ज एजेंट एक्सेस हटा दिया गया।")
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "एजेंट हटाने में त्रुटि हुई।")
          }
      } finally {
        _isUpdatingRechargeAgent.value = false
      }
    }
  }

  fun lookupAdminCoinTargetPreview(numericId: String) {
    if (!canPerformRechargeAction()) {
      _events.tryEmit("केवल एडमिन या रिचार्ज एजेंट ही यूज़र वॉलेट देख सकते हैं।")
      return
    }
    val cleanId = numericId.filter { it.isDigit() }
    if (cleanId.length != 10) {
      _events.tryEmit("कृपया सही 10 अंकों की ID दर्ज करें।")
      return
    }
    viewModelScope.launch {
      repository.fetchUserWalletPreviewByNumericId(cleanId)
        .onSuccess { summary ->
          _lastAdminCoinGrant.value = summary
        }
        .onFailure { err ->
          _events.tryEmit(err.message ?: "यूज़र वॉलेट जानकारी नहीं मिल सकी।")
        }
    }
  }

  fun grantCoinsByNumericId(
    numericId: String,
    rawAmount: String,
  ) {
    if (!canPerformRechargeAction()) {
      _events.tryEmit("केवल एडमिन या रिचार्ज एजेंट ही कोइंस जोड़ सकते हैं।")
      return
    }
    val cleanId = numericId.filter { it.isDigit() }
    if (cleanId.length != 10) {
      _events.tryEmit("कृपया सही 10 अंकों की ID दर्ज करें।")
      return
    }
    val amount = rawAmount.filter { it.isDigit() }.toLongOrNull()
    if (amount == null || amount !in 1L..999_999_999_999L) {
      _events.tryEmit("कृपया 1 से 999999999999 के बीच कोइंस संख्या दर्ज करें।")
      return
    }
    if (_isGrantingAdminCoins.value) return
    viewModelScope.launch {
      _isGrantingAdminCoins.value = true
      try {
        repository.addCoinsByNumericId(cleanId, amount)
          .onSuccess { summary ->
            _lastAdminCoinGrant.value = summary
            val safeName = summary.displayName.ifBlank { "यूज़र" }
            _events.tryEmit(
              "$safeName (ID: ${summary.numericId}) के खाते में ${summary.addedCoins} कोइंस जोड़े गए! नया बैलेंस: ${summary.newBalance} कोइंस"
            )
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "कोइंस जोड़ने में त्रुटि हुई।")
          }
      } finally {
        _isGrantingAdminCoins.value = false
      }
    }
  }

  fun setUserLevelByNumericId(
    numericId: String,
    targetLevel: Int,
  ) {
    if (!isAdminUser) {
      _events.tryEmit("केवल एडमिन ही यूज़र लेवल बदल सकते हैं।")
      return
    }
    val cleanId = numericId.filter { it.isDigit() }
    if (cleanId.length != 10) {
      _events.tryEmit("कृपया सही 10 अंकों की ID दर्ज करें।")
      return
    }
    val clampedLevel = targetLevel.coerceIn(1, 120)
    if (_isUpdatingAdminLevel.value) return
    viewModelScope.launch {
      _isUpdatingAdminLevel.value = true
      try {
        repository.setUserLevelByNumericId(cleanId, clampedLevel)
          .onSuccess { summary ->
            _lastAdminLevelUpdate.value = summary
            _lastAdminCoinGrant.value?.takeIf { it.numericId == summary.numericId }?.let { prev ->
              _lastAdminCoinGrant.value = prev.copy(
                currentHp = summary.newHp,
                currentLevel = summary.newLevel,
              )
            }
            val safeName = summary.displayName.ifBlank { "यूज़र" }
            _events.tryEmit(
              "$safeName (ID: ${summary.numericId}) का लेवल LV.${summary.previousLevel} से LV.${summary.newLevel} (${SwarUserIdentity.formatIndianNumber(summary.newHp)} HP) सेट किया गया!"
            )
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "यूज़र लेवल बदलने में त्रुटि हुई।")
          }
      } finally {
        _isUpdatingAdminLevel.value = false
      }
    }
  }

  fun recordSvipRechargeByNumericId(
    numericId: String,
    rawAmountInr: String,
    rawBonusCoins: String = "0",
    note: String = "",
  ) {
    if (!canPerformRechargeAction()) {
      _events.tryEmit("केवल एडमिन या रिचार्ज एजेंट ही असली ₹ रीचार्ज (SVIP) क्रेडिट कर सकते हैं।")
      return
    }
    val cleanId = numericId.filter { it.isDigit() }
    if (cleanId.length != 10) {
      _events.tryEmit("कृपया सही 10 अंकों की ID दर्ज करें।")
      return
    }
    val amountInr = rawAmountInr.filter { it.isDigit() }.toLongOrNull()
    if (amountInr == null || amountInr !in 1L..99_999_999L) {
      _events.tryEmit("कृपया ₹1 से ₹9,99,99,999 के बीच सही ₹ राशि दर्ज करें।")
      return
    }
    val bonusCoins = rawBonusCoins.filter { it.isDigit() }.toLongOrNull() ?: 0L
    if (_isRecordingSvipRecharge.value) return
    viewModelScope.launch {
      _isRecordingSvipRecharge.value = true
      try {
        repository.recordInrRechargeByNumericId(
          numericId = cleanId,
          amountInr = amountInr,
          bonusCoins = bonusCoins.coerceIn(0L, 999_999_999_999L),
          note = note,
        )
          .onSuccess { summary ->
            _lastAdminCoinGrant.value = summary
            val safeName = summary.displayName.ifBlank { "यूज़र" }
            val svipLabel = if (summary.svipLevel > 0L) "SVIP ${summary.svipLevel}" else "SVIP 0"
            val coinsSuffix = if (summary.addedCoins > 0L) " + ${summary.addedCoins} कॉइंस" else ""
            _events.tryEmit(
              "$safeName (ID: ${summary.numericId}) के खाते में ${SvipSystem.formatInr(summary.addedInr)}$coinsSuffix रीचार्ज किया गया • सक्रिय स्तर: $svipLabel"
            )
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "₹ रीचार्ज क्रेडिट करने में त्रुटि हुई।")
          }
      } finally {
        _isRecordingSvipRecharge.value = false
      }
    }
  }

  fun claimSvipGoldReward() {
    if (_isClaimingSvipReward.value) return
    viewModelScope.launch {
      _isClaimingSvipReward.value = true
      try {
        repository.claimSvipGoldReward()
          .onSuccess { rewardCoins ->
            _events.tryEmit("बधाई हो! ${SwarUserIdentity.formatIndianNumber(rewardCoins)} कॉइंस इनाम वॉलेट में जुड़ गए!")
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "SVIP कॉइन इनाम क्लेम नहीं हो सका।")
          }
      } finally {
        _isClaimingSvipReward.value = false
      }
    }
  }

  fun equipCosmetic(
    frameLevel: Long? = null,
    typingLevel: Long? = null,
    entryVideoLevel: Long? = null,
  ) {
    val profile = currentProfileOrDefault()
    val userLevel = SwarUserIdentity.levelForProfile(profile).level
    val activeSvip = com.example.data.model.SvipSystem.statusForProfile(profile).activeLevel

    fun validateChoice(levelChoice: Long?, allowSvip: Boolean): Long? {
      if (levelChoice == null) return null
      if (levelChoice <= 0L) return levelChoice.coerceIn(-1L, 0L)
      if (allowSvip) {
        val svipRequested = SwarUserIdentity.decodeSvipBagChoice(levelChoice)
        if (svipRequested != null) {
          if (svipRequested > activeSvip) {
            _events.tryEmit("यह स्टाइल SVIP $svipRequested पर अनलॉक होगा।")
            return null
          }
          return levelChoice
        }
      }
      val tier = SwarUserIdentity.levelTiers.firstOrNull { it.badgeLevel == levelChoice.toInt() }
      if (tier == null || userLevel < tier.minLevel) {
        _events.tryEmit("यह स्टाइल LV.${tier?.minLevel ?: levelChoice} पर अनलॉक होगा।")
        return null
      }
      return tier.badgeLevel.toLong()
    }

    val safeFrame = validateChoice(frameLevel, allowSvip = true)
    val safeTyping = validateChoice(typingLevel, allowSvip = true)
    val safeEntry = validateChoice(entryVideoLevel, allowSvip = true)
    if (safeFrame == null && safeTyping == null && safeEntry == null) return

    val cpFrameOverride = safeFrame?.let { if (it < 0L) -1L else 0L }
    val cpTypingOverride = safeTyping?.let { if (it < 0L) -1L else 0L }
    val cpEntryOverride = safeEntry?.let { if (it < 0L) -1L else 0L }

    viewModelScope.launch {
      repository.updateEquippedCosmetics(
        frameLevel = safeFrame,
        typingLevel = safeTyping,
        entryVideoLevel = safeEntry,
        cpFrameLevel = cpFrameOverride,
        cpTypingLevel = cpTypingOverride,
        cpEntryVideoLevel = cpEntryOverride,
      ).onSuccess {
        val svipFrame = safeFrame?.let { SwarUserIdentity.decodeSvipBagChoice(it) }
        val svipTyping = safeTyping?.let { SwarUserIdentity.decodeSvipBagChoice(it) }
        val svipEntry = safeEntry?.let { SwarUserIdentity.decodeSvipBagChoice(it) }
        val msg = when {
          safeFrame == 0L -> "DP फ्रेम हटाकर सादा किया गया ✓"
          safeFrame == -1L -> "DP फ्रेम ऑटो (सर्वोच्च) पर सेट किया गया ✓"
          svipFrame != null -> "SVIP $svipFrame DP फ्रेम पहना गया ✓"
          safeFrame != null -> "LV.$safeFrame DP फ्रेम पहना गया ✓"
          safeTyping == 0L -> "टाइपिंग पट्टी सादा (डिफ़ॉल्ट) की गई ✓"
          safeTyping == -1L -> "टाइपिंग पट्टी ऑटो (सर्वोच्च) पर सेट की गई ✓"
          svipTyping != null -> "SVIP $svipTyping गोल्डन टाइपिंग पट्टी पहनी गई ✓"
          safeTyping != null -> "LV.$safeTyping गोल्डन टाइपिंग पट्टी पहनी गई ✓"
          safeEntry == 0L -> "एंट्री पट्टी बंद (सादा प्रवेश) की गई ✓"
          safeEntry == -1L -> "एंट्री पट्टी ऑटो (सर्वोच्च) पर सेट की गई ✓"
          svipEntry != null -> "SVIP $svipEntry शाही एंट्री पट्टी सक्रिय की गई ✓"
          safeEntry != null -> "LV.$safeEntry शाही एंट्री पट्टी सक्रिय की गई ✓"
          else -> "स्टाइल अपडेट हो गया ✓"
        }
        _events.tryEmit(msg)
      }.onFailure { err ->
        _events.tryEmit(err.message ?: "स्टाइल बदलने में त्रुटि")
      }
    }
  }

  fun toggleEntryVideoMuted() {
    val next = !_isEntryVideoMuted.value
    _isEntryVideoMuted.value = next
    appContext?.let { LocalMediaCacheManager.setEntryVideoMuted(it, next) }
    _events.tryEmit(if (next) "एंट्री वीडियो की आवाज़ म्यूट की गई 🔇" else "एंट्री वीडियो की आवाज़ चालू की गई 🔊")
  }

  fun toggleServerSaverEnabled(@Suppress("UNUSED_PARAMETER") enabled: Boolean) {
    // Underground Server Saver & Local Phone Cache stays locked ON to prevent tampering
    _isServerSaverEnabled.value = true
    appContext?.let { LocalMediaCacheManager.setServerSaverEnabled(it, true) }
    audioEngine.setServerSaverEnabled(true)
  }

  fun refreshLocalCacheStats() {
    val ctx = appContext ?: return
    viewModelScope.launch(Dispatchers.IO) {
      _localCacheStats.value = LocalMediaCacheManager.calculateCacheStats(ctx)
    }
  }

  fun clearLocalMediaCache() {
    val ctx = appContext ?: return
    if (_isClearingCache.value) return
    viewModelScope.launch {
      _isClearingCache.value = true
      try {
        val freed = withContext(Dispatchers.IO) {
          val bytes = LocalMediaCacheManager.clearAllLocalCaches(ctx)
          _localCacheStats.value = LocalMediaCacheManager.calculateCacheStats(ctx)
          bytes
        }
        _events.tryEmit(
          "लोकल कैश साफ़ किया गया (${LocalCacheStats.formatBytesReadable(freed)} मुक्त)"
        )
      } finally {
        _isClearingCache.value = false
      }
    }
  }

  // --- Supabase Storage Media: DP & Moments (Video / Photo) ---

  fun uploadAndSaveAvatarDp(uri: Uri) {
    viewModelScope.launch {
      val previousAvatarUrl = currentProfileOrDefault().avatarUrl
      _isUploadingMedia.value = true
      val result = try {
        supabaseStorage.uploadMediaFromUri(
          uri = uri,
          folder = "dp",
          uid = currentUserId,
          isVideo = false,
        )
      } finally {
        _isUploadingMedia.value = false
      }
      result.onSuccess { publicUrl ->
        val profile = currentProfileOrDefault()
        repository.updateUserProfile(
          displayName = profile.displayName,
          handle = profile.handle,
          bio = profile.bio,
          gender = profile.gender,
          clubTag = profile.clubTag,
          avatarUrl = publicUrl,
        ).onSuccess {
          val activeId = _activeRoomId.value
          if (activeId != null) {
            repository.updateUserSeatProfile(activeId, profile.displayName, publicUrl)
          }
          runCatching {
            repository.upsertNumericIdLookup(profile.displayName, publicUrl, userEmail = currentUserEmail)
          }
          if (previousAvatarUrl.isNotBlank() && previousAvatarUrl != publicUrl) {
            supabaseStorage.deleteMediaByPublicUrl(previousAvatarUrl)
              .onSuccess { deleted ->
                if (deleted) {
                  _events.tryEmit("DP अपडेट हो गई और पुरानी DP Supabase से डिलीट हो गई!")
                } else {
                  _events.tryEmit("DP Supabase Storage पर सफलतापूर्वक अपडेट हो गई!")
                }
              }
              .onFailure { err ->
                Log.w(TAG, "Old DP delete failed", err)
                _events.tryEmit("नई DP सेव हुई, पर पुरानी DP हटाने में त्रुटि: ${err.message}")
              }
          } else {
            _events.tryEmit("DP Supabase Storage पर सफलतापूर्वक अपडेट हो गई!")
          }
        }.onFailure {
          _events.tryEmit("प्रोफ़ाइल URL सहेजने में त्रुटि हुई।")
        }
      }.onFailure { err ->
        _events.tryEmit(err.message ?: "DP अपलोड विफल")
      }
    }
  }

  fun uploadMomentPost(uri: Uri, isVideo: Boolean, caption: String) {
    viewModelScope.launch {
      _isUploadingMedia.value = true
      if (isVideo) {
        _events.tryEmit("वीडियो ऑटोमैटिक कम MB में कम्प्रेश व अपलोड हो रहा है...")
      }
      val result = supabaseStorage.uploadMediaFromUri(
        uri = uri,
        folder = "moments",
        uid = currentUserId,
        isVideo = isVideo,
      )
      _isUploadingMedia.value = false
      result.onSuccess { mediaUrl ->
        repository.createMomentPost(
          author = currentProfileOrDefault(),
          caption = caption.ifBlank { if (isVideo) "नया वीडियो मोमेंट" else "नई तस्वीर" },
          mediaUrl = mediaUrl,
          mediaType = if (isVideo) "video" else "image",
        ).onSuccess {
          _events.tryEmit("मोमेंट Supabase Storage पर अपलोड हो गया!")
        }.onFailure {
          _events.tryEmit("मोमेंट पोस्ट सहेजने में त्रुटि")
        }
      }.onFailure { err ->
        _events.tryEmit(err.message ?: "मीडिया अपलोड विफल")
      }
    }
  }

  fun likeMoment(momentId: String) {
    viewModelScope.launch {
      repository.likeMoment(momentId)
    }
  }

  fun deleteMoment(momentId: String) {
    val targetMoment = (moments.value as? UiState.Success)?.data?.firstOrNull { it.id == momentId }
    viewModelScope.launch {
      repository.deleteMoment(momentId)
        .onSuccess {
          val mediaUrl = targetMoment?.mediaUrl.orEmpty()
          if (mediaUrl.isNotBlank()) {
            supabaseStorage.deleteMediaByPublicUrl(mediaUrl)
              .onFailure { err -> Log.w(TAG, "Moment Supabase cleanup failed", err) }
          }
          _events.tryEmit("मोमेंट डिलीट हो गया।")
        }
        .onFailure { err ->
          _events.tryEmit(err.message ?: "मोमेंट डिलीट नहीं हो सका")
        }
    }
  }

  fun updateProfileDetails(
    displayName: String,
    handle: String,
    bio: String,
    gender: String,
    clubTag: String,
    newAvatarUri: Uri? = null,
  ) {
    val cleanName = displayName.trim().take(40).ifBlank { "Swar User" }
    viewModelScope.launch {
      val previousAvatarUrl = currentProfileOrDefault().avatarUrl
      var uploadedAvatarUrl: String? = null
      var avatarUploadError: String? = null

      if (newAvatarUri != null) {
        _isUploadingMedia.value = true
        val uploadResult = try {
          supabaseStorage.uploadMediaFromUri(
            uri = newAvatarUri,
            folder = "dp",
            uid = currentUserId,
            isVideo = false,
          )
        } finally {
          _isUploadingMedia.value = false
        }
        uploadResult
          .onSuccess { publicUrl -> uploadedAvatarUrl = publicUrl }
          .onFailure { err -> avatarUploadError = err.message ?: "DP अपलोड विफल" }
      }

      val resolvedAvatarUrl = uploadedAvatarUrl ?: previousAvatarUrl
      repository.updateUserProfile(
        displayName = cleanName,
        handle = handle,
        bio = bio,
        gender = gender,
        clubTag = clubTag,
        avatarUrl = uploadedAvatarUrl,
      ).onSuccess {
        val activeId = _activeRoomId.value
        if (activeId != null) {
          repository.updateUserSeatProfile(activeId, cleanName, resolvedAvatarUrl)
        }
        runCatching {
          repository.upsertNumericIdLookup(cleanName, resolvedAvatarUrl, userEmail = currentUserEmail)
        }
        if (uploadedAvatarUrl != null && previousAvatarUrl.isNotBlank() && previousAvatarUrl != uploadedAvatarUrl) {
          supabaseStorage.deleteMediaByPublicUrl(previousAvatarUrl)
            .onFailure { err -> Log.w(TAG, "Old DP delete failed", err) }
        }
        when {
          uploadedAvatarUrl != null -> _events.tryEmit("प्रोफ़ाइल और DP सबमिट हो गई!")
          avatarUploadError != null -> _events.tryEmit("नाम सेव हुआ, पर $avatarUploadError")
          else -> _events.tryEmit("प्रोफ़ाइल सबमिट हो गई!")
        }
      }.onFailure {
        _events.tryEmit(avatarUploadError ?: "प्रोफ़ाइल अपडेट विफल")
      }
    }
  }

  // --- Admin-Only Emoji & Gift Catalog Additions + Gift Sending + Coins ---

  fun addCustomEmoji(
    label: String,
    category: String,
    symbol: String,
    imageUri: Uri?,
    emojiLinkUrl: String = "",
    onSuccess: () -> Unit,
  ) {
    if (!isAdminUser) {
      val msg = "केवल एडमिन Gmail (chndra3735@gmail.com) से ही नया इमोजी जोड़ा जा सकता है।"
      _emojiUploadError.value = msg
      _events.tryEmit(msg)
      return
    }
    _emojiUploadError.value = null
    viewModelScope.launch {
      val context = appContext
      if (imageUri != null && context != null && runCatching { MediaCompressor.isZipArchive(context, imageUri) }.getOrDefault(false)) {
        _isUploadingMedia.value = true
        try {
          val entries = MediaCompressor.extractZipEntries(context, imageUri, maxCount = 20)
          if (entries.isEmpty()) {
            val msg = "इस ZIP फ़ाइल में कोई मान्य GIF या इमेज (.gif, .png, .jpg, .webp) नहीं मिली।"
            _emojiUploadError.value = msg
            _events.tryEmit(msg)
            return@launch
          }
          var addedCount = 0
          var lastError: String? = null
          try {
            entries.forEachIndexed { index, entry ->
              val upload = supabaseStorage.uploadMediaFromUri(
                uri = entry.tempUri,
                folder = "emojis",
                uid = currentUserId,
                isVideo = false,
              )
              upload.onSuccess { url ->
                val resolvedLabel = if (entries.size == 1 && label.isNotBlank()) {
                  label
                } else {
                  entry.label.ifBlank { "${label.ifBlank { "स्टिकर" }} ${index + 1}" }
                }
                repository.addEmojiToCatalog(
                  label = resolvedLabel,
                  category = category,
                  symbol = symbol,
                  imageUrl = url,
                ).onSuccess {
                  addedCount++
                }.onFailure { err ->
                  lastError = err.message
                }
              }.onFailure { err ->
                lastError = err.message
              }
            }
          } finally {
            entries.forEach { runCatching { it.tempFile.delete() } }
          }
          if (addedCount > 0) {
            _emojiUploadError.value = null
            _events.tryEmit(
              if (addedCount == 1) "नया इमोजी सभी यूज़र्स के लिए जोड़ दिया गया! 🎉"
              else "$addedCount इमोजी ZIP से सफलतापूर्वक जोड़ दिए गए! 🎉"
            )
            onSuccess()
          } else {
            val msg = lastError ?: "ZIP इमोजी अपलोड विफल"
            _emojiUploadError.value = msg
            _events.tryEmit(msg)
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          val msg = e.message ?: "ZIP फ़ाइल प्रोसेस करने में त्रुटि"
          _emojiUploadError.value = msg
          _events.tryEmit(msg)
        } finally {
          _isUploadingMedia.value = false
        }
        return@launch
      }

      var uploadedImageUrl = ""
      if (imageUri != null) {
        _isUploadingMedia.value = true
        val upload = supabaseStorage.uploadMediaFromUri(
          uri = imageUri,
          folder = "emojis",
          uid = currentUserId,
          isVideo = false,
        )
        _isUploadingMedia.value = false
        upload.onSuccess { uploadedImageUrl = it }
          .onFailure { err ->
            val msg = err.message ?: "इमोजी इमेज अपलोड विफल"
            _emojiUploadError.value = msg
            _events.tryEmit(msg)
            return@launch
          }
      } else if (emojiLinkUrl.trim().isNotBlank()) {
        val cleanEmojiLink = com.example.data.repository.VideoLinkResolver.extractFirstHttpUrl(emojiLinkUrl)
        if (!cleanEmojiLink.startsWith("http://", ignoreCase = true) &&
          !cleanEmojiLink.startsWith("https://", ignoreCase = true)
        ) {
          val msg = "कृपया https:// या http:// से शुरू होने वाला मान्य इमोजी लिंक दर्ज करें।"
          _emojiUploadError.value = msg
          _events.tryEmit(msg)
          return@launch
        }
        _isUploadingMedia.value = true
        val resolvedEmoji = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
          com.example.data.repository.VideoLinkResolver.resolveImageUrl(cleanEmojiLink)
        }
        _isUploadingMedia.value = false
        resolvedEmoji.onSuccess { resolvedUrl ->
          uploadedImageUrl = resolvedUrl.takeIf { it.length <= 800 }.orEmpty()
          if (uploadedImageUrl.isBlank()) {
            val msg = "इमोजी लिंक बहुत लंबा है (800 अक्षरों से कम होना चाहिए) — कृपया सीधा GIF/इमेज लिंक डालें।"
            _emojiUploadError.value = msg
            _events.tryEmit(msg)
            return@launch
          }
        }.onFailure { err ->
          val msg = (err.message ?: "इमोजी लिंक पढ़ा नहीं जा सका।")
            .replace("DP फोटो", "इमोजी इमेज/GIF")
            .replace("DP लिंक", "इमोजी लिंक")
          _emojiUploadError.value = msg
          _events.tryEmit(msg)
          return@launch
        }
      }

      repository.addEmojiToCatalog(
        label = label,
        category = category,
        symbol = symbol,
        imageUrl = uploadedImageUrl,
      ).onSuccess {
        _emojiUploadError.value = null
        _events.tryEmit("नया इमोजी सभी यूज़र्स के लिए जोड़ दिया गया! 🎉")
        onSuccess()
      }.onFailure { err ->
        val msg = err.message ?: "इमोजी जोड़ने में त्रुटि"
        _emojiUploadError.value = msg
        _events.tryEmit(msg)
      }
    }
  }

  fun addCustomGift(
    name: String,
    category: String,
    emoji: String,
    coinCost: Long,
    thumbnailUri: Uri?,
    dpLinkUrl: String = "",
    videoLinkUrl: String = "",
    onSuccess: () -> Unit,
  ) {
    if (!isAdminUser) {
      val msg = "केवल एडमिन Gmail (chndra3735@gmail.com) से ही नया गिफ्ट जोड़ा जा सकता है।"
      _giftUploadError.value = msg
      _events.tryEmit(msg)
      return
    }
    _giftUploadError.value = null
    viewModelScope.launch {
      var thumbUrl = ""
      var videoUrl = ""

      if (thumbnailUri != null) {
        _isUploadingMedia.value = true
        val upload = supabaseStorage.uploadMediaFromUri(
          uri = thumbnailUri,
          folder = "gifts",
          uid = currentUserId,
          isVideo = false,
        )
        _isUploadingMedia.value = false
        upload.onSuccess { thumbUrl = it }
          .onFailure { err ->
            val msg = err.message ?: "गिफ्ट फोटो / थंबनेल अपलोड विफल"
            _giftUploadError.value = msg
            _events.tryEmit(msg)
            return@launch
          }
      } else if (dpLinkUrl.trim().isNotBlank()) {
        val cleanDpLink = com.example.data.repository.VideoLinkResolver.extractFirstHttpUrl(dpLinkUrl)
        _isUploadingMedia.value = true
        val resolvedDp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
          com.example.data.repository.VideoLinkResolver.resolveImageUrl(cleanDpLink)
        }
        _isUploadingMedia.value = false
        resolvedDp.onSuccess { resolvedUrl ->
          thumbUrl = resolvedUrl.takeIf { it.length <= 800 }.orEmpty()
          if (thumbUrl.isBlank()) {
            val msg = "DP फोटो लिंक बहुत लंबा है (800 अक्षरों से कम होना चाहिए) — कृपया गैलरी से DP चुनें।"
            _giftUploadError.value = msg
            _events.tryEmit(msg)
            return@launch
          }
        }.onFailure { err ->
          val msg = err.message ?: "गिफ्ट DP लिंक पढ़ा नहीं जा सका।"
          _giftUploadError.value = msg
          _events.tryEmit(msg)
          return@launch
        }
      }

      val cleanVideoLink = com.example.data.repository.VideoLinkResolver.extractFirstHttpUrl(videoLinkUrl)
      if (cleanVideoLink.isNotBlank()) {
        if (!cleanVideoLink.startsWith("http://", ignoreCase = true) &&
          !cleanVideoLink.startsWith("https://", ignoreCase = true)
        ) {
          val msg = "कृपया https:// या http:// से शुरू होने वाला मान्य वीडियो लिंक दर्ज करें।"
          _giftUploadError.value = msg
          _events.tryEmit(msg)
          return@launch
        }
        val canonicalInitial =
          com.example.data.repository.VideoLinkResolver.instagramCanonicalReelUrl(cleanVideoLink)
            ?: cleanVideoLink
        videoUrl = if (canonicalInitial.length <= 780) canonicalInitial else cleanVideoLink.take(780)

        if (com.example.data.repository.VideoLinkResolver.isSocialOrPageVideoUrl(cleanVideoLink)) {
          _isUploadingMedia.value = true
          val resolved = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
              com.example.data.repository.VideoLinkResolver.resolvePlayableVideo(cleanVideoLink)
            }
          }
          _isUploadingMedia.value = false
          when (resolved) {
            is com.example.data.repository.VideoLinkResolution.Success -> {
              if (resolved.canonicalPageUrl.isNotBlank() && resolved.canonicalPageUrl.length <= 780) {
                videoUrl = resolved.canonicalPageUrl
              }
              if (thumbUrl.isBlank() && resolved.thumbnailUrl.isNotBlank() && resolved.thumbnailUrl.length <= 800) {
                thumbUrl = resolved.thumbnailUrl
              }
            }
            is com.example.data.repository.VideoLinkResolution.Failure -> {
              if (resolved.canonicalPageUrl.isNotBlank() && resolved.canonicalPageUrl.length <= 780) {
                videoUrl = resolved.canonicalPageUrl
              }
              if (thumbUrl.isBlank() && resolved.fallbackImageUrl.isNotBlank() && resolved.fallbackImageUrl.length <= 800) {
                thumbUrl = resolved.fallbackImageUrl
              }
            }
            null -> Unit
          }
        }
      }

      val mediaType = when {
        videoUrl.isNotBlank() -> "video"
        thumbUrl.isNotBlank() -> "image"
        else -> "emoji"
      }
      val mediaUrl = videoUrl.ifBlank { thumbUrl }

      repository.addGiftToCatalog(
        name = name,
        category = category,
        emoji = emoji,
        thumbnailUrl = thumbUrl,
        mediaUrl = mediaUrl,
        mediaType = mediaType,
        coinCost = coinCost,
      ).onSuccess {
        _giftUploadError.value = null
        _events.tryEmit("नया गिफ्ट और DP सभी यूज़र्स के लिए लाइव हो गए! 🎁")
        onSuccess()
      }.onFailure { err ->
        val msg = err.message ?: "गिफ्ट जोड़ने में त्रुटि"
        _giftUploadError.value = msg
        _events.tryEmit(msg)
      }
    }
  }

  fun updateCustomEmoji(
    existing: EmojiCatalogItem,
    label: String,
    category: String,
    symbol: String,
    newImageUri: Uri?,
    newEmojiLinkUrl: String = "",
    removeExistingImage: Boolean,
    onSuccess: () -> Unit,
  ) {
    if (!isAdminUser) {
      val msg = "केवल एडमिन Gmail (chndra3735@gmail.com) से ही इमोजी अपडेट किया जा सकता है।"
      _emojiUploadError.value = msg
      _events.tryEmit(msg)
      return
    }
    if (existing.id.isBlank() || existing.id.startsWith("def_")) {
      val msg = "डिफ़ॉल्ट इमोजी बदला नहीं जा सकता।"
      _emojiUploadError.value = msg
      _events.tryEmit(msg)
      return
    }
    _emojiUploadError.value = null
    viewModelScope.launch {
      val oldImageUrl = existing.imageUrl
      var finalImageUrl = if (removeExistingImage) "" else oldImageUrl
      if (newImageUri != null) {
        _isUploadingMedia.value = true
        val upload = supabaseStorage.uploadMediaFromUri(
          uri = newImageUri,
          folder = "emojis",
          uid = currentUserId,
          isVideo = false,
        )
        _isUploadingMedia.value = false
        upload.onSuccess { finalImageUrl = it }
          .onFailure { err ->
            val msg = err.message ?: "नई इमोजी इमेज अपलोड विफल"
            _emojiUploadError.value = msg
            _events.tryEmit(msg)
            return@launch
          }
      } else if (!removeExistingImage && newEmojiLinkUrl.trim().isNotBlank() && newEmojiLinkUrl.trim() != oldImageUrl) {
        val cleanEmojiLink = com.example.data.repository.VideoLinkResolver.extractFirstHttpUrl(newEmojiLinkUrl)
        if (!cleanEmojiLink.startsWith("http://", ignoreCase = true) &&
          !cleanEmojiLink.startsWith("https://", ignoreCase = true)
        ) {
          val msg = "कृपया https:// या http:// से शुरू होने वाला मान्य इमोजी लिंक दर्ज करें।"
          _emojiUploadError.value = msg
          _events.tryEmit(msg)
          return@launch
        }
        _isUploadingMedia.value = true
        val resolvedEmoji = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
          com.example.data.repository.VideoLinkResolver.resolveImageUrl(cleanEmojiLink)
        }
        _isUploadingMedia.value = false
        resolvedEmoji.onSuccess { resolvedUrl ->
          val validated = resolvedUrl.takeIf { it.length <= 800 }.orEmpty()
          if (validated.isBlank()) {
            val msg = "इमोजी लिंक बहुत लंबा है (800 अक्षरों से कम होना चाहिए)।"
            _emojiUploadError.value = msg
            _events.tryEmit(msg)
            return@launch
          }
          finalImageUrl = validated
        }.onFailure { err ->
          val msg = (err.message ?: "इमोजी लिंक पढ़ा नहीं जा सका।")
            .replace("DP फोटो", "इमोजी इमेज/GIF")
            .replace("DP लिंक", "इमोजी लिंक")
          _emojiUploadError.value = msg
          _events.tryEmit(msg)
          return@launch
        }
      }

      repository.updateEmojiInCatalog(
        emojiId = existing.id,
        label = label,
        category = category,
        symbol = symbol,
        imageUrl = finalImageUrl,
      ).onSuccess {
        _emojiUploadError.value = null
        if (oldImageUrl.isNotBlank() && oldImageUrl != finalImageUrl) {
          supabaseStorage.deleteMediaByPublicUrl(oldImageUrl)
            .onFailure { err -> Log.w(TAG, "Old emoji image delete warning", err) }
        }
        _events.tryEmit("इमोजी अपडेट हो गया! ✨")
        onSuccess()
      }.onFailure { err ->
        val msg = err.message ?: "इमोजी अपडेट करने में त्रुटि"
        _emojiUploadError.value = msg
        _events.tryEmit(msg)
      }
    }
  }

  fun deleteCustomEmoji(
    item: EmojiCatalogItem,
    onSuccess: () -> Unit,
  ) {
    if (!isAdminUser) {
      _events.tryEmit("केवल एडमिन ही इमोजी डिलीट कर सकते हैं।")
      return
    }
    if (item.id.isBlank()) {
      _events.tryEmit("अमान्य इमोजी चयनित है।")
      return
    }
    if (item.id.startsWith("def_")) {
      _hiddenEmojiIds.update { prev ->
        val updated = prev + item.id
        catalogHiddenPrefs?.edit()?.putStringSet(KEY_HIDDEN_EMOJIS, updated)?.apply()
        updated
      }
      _events.tryEmit("इमोजी '${item.label}' पैनल से हटा दिया गया!")
      onSuccess()
      return
    }
    viewModelScope.launch {
      _isUploadingMedia.value = true
      repository.deleteEmojiFromCatalog(item.id)
        .onSuccess {
          _hiddenEmojiIds.update { it + item.id }
          _isUploadingMedia.value = false
          _events.tryEmit("इमोजी पैनल से पूरी तरह डिलीट हो गया!")
          onSuccess()
          val oldImageUrl = item.imageUrl
          if (oldImageUrl.isNotBlank()) {
            viewModelScope.launch {
              supabaseStorage.deleteMediaByPublicUrl(oldImageUrl)
                .onFailure { err -> Log.w(TAG, "Emoji storage delete warning", err) }
            }
          }
        }
        .onFailure { err ->
          _isUploadingMedia.value = false
          _events.tryEmit(err.message ?: "इमोजी डिलीट करने में त्रुटि")
        }
    }
  }

  fun updateCustomGift(
    existing: GiftCatalogItem,
    name: String,
    category: String,
    emoji: String,
    coinCost: Long,
    newThumbnailUri: Uri?,
    newDpLinkUrl: String = "",
    newVideoLinkUrl: String = "",
    removeExistingThumbnail: Boolean,
    removeExistingVideo: Boolean,
    onSuccess: () -> Unit,
  ) {
    if (!isAdminUser) {
      val msg = "केवल एडमिन Gmail (chndra3735@gmail.com) से ही गिफ्ट अपडेट किया जा सकता है।"
      _giftUploadError.value = msg
      _events.tryEmit(msg)
      return
    }
    if (existing.id.isBlank() || existing.id.startsWith("def_")) {
      val msg = "डिफ़ॉल्ट गिफ्ट बदला नहीं जा सकता।"
      _giftUploadError.value = msg
      _events.tryEmit(msg)
      return
    }
    _giftUploadError.value = null
    viewModelScope.launch {
      val oldThumbUrl = existing.thumbnailUrl
      val oldVideoUrl = if (existing.mediaType == "video") existing.mediaUrl else ""

      var finalThumbUrl = if (removeExistingThumbnail) "" else oldThumbUrl
      var finalVideoUrl = if (removeExistingVideo) "" else oldVideoUrl

      if (newThumbnailUri != null) {
        _isUploadingMedia.value = true
        val upload = supabaseStorage.uploadMediaFromUri(
          uri = newThumbnailUri,
          folder = "gifts",
          uid = currentUserId,
          isVideo = false,
        )
        _isUploadingMedia.value = false
        upload.onSuccess { finalThumbUrl = it }
          .onFailure { err ->
            val msg = err.message ?: "नया थंबनेल अपलोड विफल"
            _giftUploadError.value = msg
            _events.tryEmit(msg)
            return@launch
          }
      } else if (newDpLinkUrl.trim().isNotBlank() && newDpLinkUrl.trim() != oldThumbUrl) {
        val cleanDpLink = com.example.data.repository.VideoLinkResolver.extractFirstHttpUrl(newDpLinkUrl)
        _isUploadingMedia.value = true
        val resolvedDp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
          com.example.data.repository.VideoLinkResolver.resolveImageUrl(cleanDpLink)
        }
        _isUploadingMedia.value = false
        resolvedDp.onSuccess { resolvedUrl ->
          finalThumbUrl = resolvedUrl.takeIf { it.length <= 800 }.orEmpty()
          if (finalThumbUrl.isBlank()) {
            val msg = "DP फोटो लिंक बहुत लंबा है (800 अक्षरों से कम होना चाहिए) — कृपया गैलरी से DP चुनें।"
            _giftUploadError.value = msg
            _events.tryEmit(msg)
            return@launch
          }
        }.onFailure { err ->
          val msg = err.message ?: "नया DP लिंक पढ़ा नहीं जा सका।"
          _giftUploadError.value = msg
          _events.tryEmit(msg)
          return@launch
        }
      }

      val cleanVideoLink = com.example.data.repository.VideoLinkResolver.extractFirstHttpUrl(newVideoLinkUrl)
      if (cleanVideoLink.isNotBlank() && cleanVideoLink != oldVideoUrl) {
        if (!cleanVideoLink.startsWith("http://", ignoreCase = true) &&
          !cleanVideoLink.startsWith("https://", ignoreCase = true)
        ) {
          val msg = "कृपया https:// या http:// से शुरू होने वाला मान्य वीडियो लिंक दर्ज करें।"
          _giftUploadError.value = msg
          _events.tryEmit(msg)
          return@launch
        }
        val canonicalInitial =
          com.example.data.repository.VideoLinkResolver.instagramCanonicalReelUrl(cleanVideoLink)
            ?: cleanVideoLink
        finalVideoUrl = if (canonicalInitial.length <= 780) canonicalInitial else cleanVideoLink.take(780)

        if (com.example.data.repository.VideoLinkResolver.isSocialOrPageVideoUrl(cleanVideoLink)) {
          _isUploadingMedia.value = true
          val resolved = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
              com.example.data.repository.VideoLinkResolver.resolvePlayableVideo(cleanVideoLink)
            }
          }
          _isUploadingMedia.value = false
          when (resolved) {
            is com.example.data.repository.VideoLinkResolution.Success -> {
              if (resolved.canonicalPageUrl.isNotBlank() && resolved.canonicalPageUrl.length <= 780) {
                finalVideoUrl = resolved.canonicalPageUrl
              }
              if (finalThumbUrl.isBlank() && resolved.thumbnailUrl.isNotBlank() && resolved.thumbnailUrl.length <= 800) {
                finalThumbUrl = resolved.thumbnailUrl
              }
            }
            is com.example.data.repository.VideoLinkResolution.Failure -> {
              if (resolved.canonicalPageUrl.isNotBlank() && resolved.canonicalPageUrl.length <= 780) {
                finalVideoUrl = resolved.canonicalPageUrl
              }
              if (finalThumbUrl.isBlank() && resolved.fallbackImageUrl.isNotBlank() && resolved.fallbackImageUrl.length <= 800) {
                finalThumbUrl = resolved.fallbackImageUrl
              }
            }
            null -> Unit
          }
        }
      } else if (removeExistingVideo) {
        finalVideoUrl = ""
      }

      val finalMediaType = when {
        finalVideoUrl.isNotBlank() -> "video"
        finalThumbUrl.isNotBlank() -> "image"
        else -> "emoji"
      }
      val finalMediaUrl = finalVideoUrl.ifBlank { finalThumbUrl }

      repository.updateGiftInCatalog(
        giftId = existing.id,
        name = name,
        category = category,
        emoji = emoji,
        thumbnailUrl = finalThumbUrl,
        mediaUrl = finalMediaUrl,
        mediaType = finalMediaType,
        coinCost = coinCost,
      ).onSuccess {
        val obsoleteUrls = buildList {
          if (oldThumbUrl.isNotBlank() && oldThumbUrl != finalThumbUrl && oldThumbUrl != finalMediaUrl) {
            add(oldThumbUrl)
          }
          if (oldVideoUrl.isNotBlank() && oldVideoUrl != finalVideoUrl && oldVideoUrl != finalThumbUrl) {
            add(oldVideoUrl)
          }
        }
        if (obsoleteUrls.isNotEmpty()) {
          supabaseStorage.deleteMediaByPublicUrls(obsoleteUrls)
            .onFailure { err -> Log.w(TAG, "Replaced gift media delete warning", err) }
        }
        _giftUploadError.value = null
        _events.tryEmit("गिफ्ट सफलतापूर्वक अपडेट हो गया! 🎁")
        onSuccess()
      }.onFailure { err ->
        val msg = err.message ?: "गिफ्ट अपडेट करने में त्रुटि"
        _giftUploadError.value = msg
        _events.tryEmit(msg)
      }
    }
  }

  fun deleteCustomGift(
    gift: GiftCatalogItem,
    onSuccess: () -> Unit,
  ) {
    if (!isAdminUser) {
      _events.tryEmit("केवल एडमिन ही गिफ्ट डिलीट कर सकते हैं।")
      return
    }
    if (gift.id.isBlank()) {
      _events.tryEmit("अमान्य गिफ्ट चयनित है।")
      return
    }
    val mediaUrls = listOf(gift.thumbnailUrl, gift.mediaUrl)
      .map { it.trim() }
      .filter { it.isNotBlank() }
      .distinct()
    purgeDeletedGiftEverywhere(giftId = gift.id, mediaUrls = mediaUrls)

    if (gift.id.startsWith("def_")) {
      _hiddenGiftIds.update { prev ->
        val updated = prev + gift.id
        catalogHiddenPrefs?.edit()?.putStringSet(KEY_HIDDEN_GIFTS, updated)?.apply()
        updated
      }
      _events.tryEmit("गिफ्ट '${gift.name}' और इसका लिंक पैनल से हटा दिया गया!")
      onSuccess()
      return
    }
    viewModelScope.launch {
      _isUploadingMedia.value = true
      try {
        repository.deleteGiftFromCatalog(gift.id, mediaUrls)
          .onSuccess {
            _hiddenGiftIds.update { prev ->
              val updated = prev + gift.id
              catalogHiddenPrefs?.edit()?.putStringSet(KEY_HIDDEN_GIFTS, updated)?.apply()
              updated
            }
            var storageMessage = "गिफ्ट '${gift.name}' व इसका लिंक हर जगह से रियल-टाइम डिलीट हो गए!"
            if (mediaUrls.isNotEmpty()) {
              supabaseStorage.deleteMediaByPublicUrls(mediaUrls)
                .onSuccess { deletedCount ->
                  storageMessage = if (deletedCount > 0) {
                    "गिफ्ट '${gift.name}', DP और वीडियो लिंक स्टोरेज व हर रूम से डिलीट हो गए!"
                  } else {
                    "गिफ्ट '${gift.name}' और लिंक हर जगह से रियल-टाइम डिलीट हो गए!"
                  }
                }
                .onFailure { err ->
                  Log.w(TAG, "Gift storage delete warning", err)
                  storageMessage = "गिफ्ट पैनल से डिलीट हो गया!"
                }
            }
            _events.tryEmit(storageMessage)
            onSuccess()
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "गिफ्ट डिलीट करने में त्रुटि")
          }
      } finally {
        _isUploadingMedia.value = false
      }
    }
  }

  fun saveLevelTierConfig(
    badgeLevel: Int,
    entryVideoLink: String,
    entryVideoUri: Uri?,
    frameLink: String,
    frameImageUri: Uri?,
    rewardCoins: Long,
    badgeLink: String,
    badgeImageUri: Uri?,
    typingBannerLink: String = "",
    typingBannerImageUri: Uri? = null,
    onDone: () -> Unit = {},
  ) {
    if (!isAdminUser) {
      _events.tryEmit("केवल एडमिन Gmail (chndra3735@gmail.com) से ही स्तर कार्ड सेटिंग बदली जा सकती है।")
      return
    }
    viewModelScope.launch {
      _isUploadingMedia.value = true
      try {
        var finalEntryUrl = VideoLinkResolver.extractFirstHttpUrl(entryVideoLink)
        if (entryVideoUri != null) {
          val up = supabaseStorage.uploadMediaFromUri(
            uri = entryVideoUri,
            folder = "level_entries",
            uid = currentUserId,
            isVideo = true,
          )
          up.onSuccess { finalEntryUrl = it }
            .onFailure { err ->
              _events.tryEmit(err.message ?: "एंट्री वीडियो अपलोड विफल")
              return@launch
            }
        } else if (finalEntryUrl.isNotBlank()) {
          val canonical = VideoLinkResolver.instagramCanonicalReelUrl(finalEntryUrl) ?: finalEntryUrl
          finalEntryUrl = canonical.take(780)
        }

        var finalFrameUrl = VideoLinkResolver.extractFirstHttpUrl(frameLink)
        if (frameImageUri != null) {
          val up = supabaseStorage.uploadMediaFromUri(
            uri = frameImageUri,
            folder = "level_frames",
            uid = currentUserId,
            isVideo = false,
          )
          up.onSuccess { finalFrameUrl = it }
            .onFailure { err ->
              _events.tryEmit(err.message ?: "फ्रेम अपलोड विफल")
              return@launch
            }
        } else if (finalFrameUrl.isNotBlank() && finalFrameUrl.length <= 800 &&
          !finalFrameUrl.lowercase().let {
            it.contains(".gif") || it.contains(".png") || it.contains(".webp") || it.contains(".jpg") || it.contains(".jpeg") || it.contains("supabase.co")
          }
        ) {
          kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            VideoLinkResolver.resolveImageUrl(finalFrameUrl)
          }.onSuccess { resolved ->
            if (resolved.length <= 800) finalFrameUrl = resolved
          }
        }

        var finalBadgeUrl = VideoLinkResolver.extractFirstHttpUrl(badgeLink)
        if (badgeImageUri != null) {
          val up = supabaseStorage.uploadMediaFromUri(
            uri = badgeImageUri,
            folder = "level_badges",
            uid = currentUserId,
            isVideo = false,
          )
          up.onSuccess { finalBadgeUrl = it }
            .onFailure { err ->
              _events.tryEmit(err.message ?: "बैज अपलोड विफल")
              return@launch
            }
        } else if (finalBadgeUrl.isNotBlank() && finalBadgeUrl.length <= 800 &&
          !finalBadgeUrl.lowercase().let {
            it.contains(".gif") || it.contains(".png") || it.contains(".webp") || it.contains(".jpg") || it.contains(".jpeg") || it.contains("supabase.co")
          }
        ) {
          kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            VideoLinkResolver.resolveImageUrl(finalBadgeUrl)
          }.onSuccess { resolved ->
            if (resolved.length <= 800) finalBadgeUrl = resolved
          }
        }

        var finalTypingBannerUrl = ""
        if (SwarUserIdentity.isTypingBoxTier(badgeLevel)) {
          finalTypingBannerUrl = VideoLinkResolver.extractFirstHttpUrl(typingBannerLink)
          if (typingBannerImageUri != null) {
            val up = supabaseStorage.uploadMediaFromUri(
              uri = typingBannerImageUri,
              folder = "level_typing_banners",
              uid = currentUserId,
              isVideo = false,
            )
            up.onSuccess { finalTypingBannerUrl = it }
              .onFailure { err ->
                _events.tryEmit(err.message ?: "टाइपिंग पट्टी अपलोड विफल")
                return@launch
              }
          } else if (finalTypingBannerUrl.isNotBlank() && finalTypingBannerUrl.length <= 800 &&
            !finalTypingBannerUrl.lowercase().let {
              it.contains(".gif") || it.contains(".png") || it.contains(".webp") || it.contains(".jpg") || it.contains(".jpeg") || it.contains("supabase.co")
            }
          ) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
              VideoLinkResolver.resolveImageUrl(finalTypingBannerUrl)
            }.onSuccess { resolved ->
              if (resolved.length <= 800) finalTypingBannerUrl = resolved
            }
          }
        }

        repository.upsertLevelConfig(
          badgeLevel = badgeLevel,
          entryVideoUrl = finalEntryUrl.take(800),
          avatarFrameUrl = finalFrameUrl.take(800),
          rewardCoins = rewardCoins.coerceIn(0L, 999999L),
          profileBadgeUrl = finalBadgeUrl.take(800),
          typingBannerUrl = finalTypingBannerUrl.take(800),
        ).onSuccess {
          _events.tryEmit("LV.$badgeLevel कार्ड सेटिंग सभी यूज़र्स के लिए लाइव सेव हो गई! ✨")
          onDone()
        }.onFailure { err ->
          _events.tryEmit(err.message ?: "स्तर सेटिंग सेव करने में त्रुटि")
        }
      } finally {
        _isUploadingMedia.value = false
      }
    }
  }

  fun saveCpLevelTierConfig(
    cpLevel: Int,
    entryVideoLink: String,
    entryVideoUri: Uri?,
    frameLink: String,
    frameImageUri: Uri?,
    typingBannerLink: String,
    typingBannerImageUri: Uri?,
    badgeLink: String,
    badgeImageUri: Uri?,
    seatCollisionLink: String,
    seatCollisionImageUri: Uri?,
    collisionStyle: String,
    rewardCoins: Long,
    onDone: () -> Unit = {},
  ) {
    if (!isAdminUser) {
      _events.tryEmit("केवल एडमिन Gmail (chndra3735@gmail.com) से ही CP स्तर कार्ड सेटिंग बदली जा सकती है।")
      return
    }
    viewModelScope.launch {
      _isUploadingMedia.value = true
      try {
        suspend fun resolveOrUploadImage(rawLink: String, uri: Uri?, folder: String, errorLabel: String): String? {
          var url = VideoLinkResolver.extractFirstHttpUrl(rawLink)
          if (uri != null) {
            val up = supabaseStorage.uploadMediaFromUri(
              uri = uri,
              folder = folder,
              uid = currentUserId,
              isVideo = false,
            )
            up.onSuccess { url = it }
              .onFailure { err ->
                _events.tryEmit(err.message ?: "$errorLabel अपलोड विफल")
                return null
              }
          } else if (url.isNotBlank() && url.length <= 800 &&
            !url.lowercase().let {
              it.contains(".gif") || it.contains(".png") || it.contains(".webp") || it.contains(".jpg") || it.contains(".jpeg") || it.contains("supabase.co")
            }
          ) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
              VideoLinkResolver.resolveImageUrl(url)
            }.onSuccess { resolved ->
              if (resolved.length <= 800) url = resolved
            }
          }
          return url
        }

        var finalEntryUrl = VideoLinkResolver.extractFirstHttpUrl(entryVideoLink)
        if (entryVideoUri != null) {
          val up = supabaseStorage.uploadMediaFromUri(
            uri = entryVideoUri,
            folder = "cp_entries",
            uid = currentUserId,
            isVideo = true,
          )
          up.onSuccess { finalEntryUrl = it }
            .onFailure { err ->
              _events.tryEmit(err.message ?: "CP एंट्री वीडियो अपलोड विफल")
              return@launch
            }
        } else if (finalEntryUrl.isNotBlank()) {
          finalEntryUrl = (VideoLinkResolver.instagramCanonicalReelUrl(finalEntryUrl) ?: finalEntryUrl).take(780)
        }

        val finalFrameUrl = resolveOrUploadImage(frameLink, frameImageUri, "cp_frames", "CP फ्रेम") ?: return@launch
        val finalTypingUrl = resolveOrUploadImage(typingBannerLink, typingBannerImageUri, "cp_typing", "CP टाइपिंग पट्टी") ?: return@launch
        val finalBadgeUrl = resolveOrUploadImage(badgeLink, badgeImageUri, "cp_badges", "CP बैज") ?: return@launch
        val finalCollisionUrl = resolveOrUploadImage(seatCollisionLink, seatCollisionImageUri, "cp_collisions", "सीट टकराव एनीमेशन") ?: return@launch

        repository.upsertCpLevelConfig(
          cpLevel = cpLevel.coerceIn(1, SwarUserIdentity.MAX_CP_LEVEL),
          entryVideoUrl = finalEntryUrl.take(800),
          avatarFrameUrl = finalFrameUrl.take(800),
          typingBannerUrl = finalTypingUrl.take(800),
          badgeUrl = finalBadgeUrl.take(800),
          seatCollisionUrl = finalCollisionUrl.take(800),
          collisionStyle = collisionStyle,
          rewardCoins = rewardCoins.coerceIn(0L, 999999L),
        ).onSuccess {
          _events.tryEmit("CP Lv.$cpLevel कार्ड व टकराव सेटिंग लाइव सेव हो गई! 💞")
          onDone()
        }.onFailure { err ->
          _events.tryEmit(err.message ?: "CP कार्ड सेटिंग सेव करने में त्रुटि")
        }
      } finally {
        _isUploadingMedia.value = false
      }
    }
  }

  fun saveSvipTierConfig(
    svipLevel: Int,
    frameLink: String,
    frameImageUri: Uri? = null,
    badgeLink: String,
    badgeImageUri: Uri? = null,
    rewardCoins: Long = 0L,
    onDone: () -> Unit = {},
  ) {
    if (!isAdminUser) {
      _events.tryEmit("केवल एडमिन ही SVIP फ्रेम व ब्याज अपलोड कर सकते हैं।")
      return
    }
    if ((frameImageUri != null || badgeImageUri != null) && !supabaseStorage.isConfigured()) {
      _events.tryEmit("गैलरी से इमेज अपलोड करने के लिए Supabase स्टोरेज कॉन्फ़िगर आवश्यक है — लिंक डालकर सीधे सेव कर सकते हैं।")
      return
    }
    viewModelScope.launch {
      _isUploadingMedia.value = true
      try {
        suspend fun resolveOrUploadImage(
          rawLink: String,
          uri: Uri?,
          folder: String,
          errorLabel: String,
        ): String? {
          var url = VideoLinkResolver.extractFirstHttpUrl(rawLink)
          if (uri != null) {
            val up = supabaseStorage.uploadMediaFromUri(
              uri = uri,
              folder = folder,
              uid = currentUserId,
              isVideo = false,
            )
            up.onSuccess { url = it }
              .onFailure { err ->
                _events.tryEmit(err.message ?: "$errorLabel अपलोड विफल")
                return null
              }
          } else if (url.isNotBlank() && url.length <= 800 &&
            !url.lowercase().let {
              it.contains(".gif") || it.contains(".png") || it.contains(".webp") || it.contains(".jpg") || it.contains(".jpeg") || it.contains("supabase.co")
            }
          ) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
              VideoLinkResolver.resolveImageUrl(url)
            }.onSuccess { resolved ->
              if (resolved.length <= 800) url = resolved
            }
          }
          return url
        }

        val finalFrameUrl = resolveOrUploadImage(frameLink, frameImageUri, "svip_frames", "SVIP फ्रेम") ?: return@launch
        val finalBadgeUrl = resolveOrUploadImage(badgeLink, badgeImageUri, "svip_badges", "SVIP ब्याज") ?: return@launch

        val safeRewardCoins = rewardCoins.coerceIn(0L, 999_999_999L)
        repository.upsertSvipConfig(
          svipLevel = svipLevel.coerceIn(1, SvipSystem.MAX_SVIP_LEVEL),
          avatarFrameUrl = finalFrameUrl.take(800),
          badgeUrl = finalBadgeUrl.take(800),
          rewardCoins = safeRewardCoins,
        ).onSuccess {
          val coinText = if (safeRewardCoins > 0L) " • इनाम: ${SwarUserIdentity.formatIndianNumber(safeRewardCoins)} कॉइंस" else ""
          _events.tryEmit("SVIP $svipLevel सेटिंग सेव हो गई$coinText 👑")
          onDone()
        }.onFailure { err ->
          _events.tryEmit(err.message ?: "SVIP सेटिंग सेव करने में त्रुटि")
        }
      } finally {
        _isUploadingMedia.value = false
      }
    }
  }

  fun equipCpCosmetic(
    cpFrameLevel: Long? = null,
    cpTypingLevel: Long? = null,
    cpEntryVideoLevel: Long? = null,
    cpCollisionLevel: Long? = null,
  ) {
    val profile = (userProfile.value as? UiState.Success)?.data ?: return
    val nextFrame = (cpFrameLevel ?: profile.equippedCpFrameLevel).coerceIn(-1L, 20L)
    val nextTyping = (cpTypingLevel ?: profile.equippedCpTypingLevel).coerceIn(-1L, 20L)
    val nextEntry = (cpEntryVideoLevel ?: profile.equippedCpEntryVideoLevel).coerceIn(-1L, 20L)
    val nextCollision = (cpCollisionLevel ?: profile.equippedCpCollisionLevel).coerceIn(-1L, 20L)
    viewModelScope.launch {
      repository.updateEquippedCpCosmetics(
        cpFrameLevel = nextFrame,
        cpTypingLevel = nextTyping,
        cpEntryVideoLevel = nextEntry,
        cpCollisionLevel = nextCollision,
        clearRocketFrame = (cpFrameLevel != null && cpFrameLevel > 0L),
        clearBaseFrame = (cpFrameLevel != null && cpFrameLevel > 0L),
        clearBaseTyping = (cpTypingLevel != null && cpTypingLevel > 0L),
        clearBaseEntry = (cpEntryVideoLevel != null && cpEntryVideoLevel > 0L),
      )
        .onSuccess {
          val msg = if (nextFrame == 0L && nextTyping == 0L && nextEntry == 0L && nextCollision == 0L) {
            "CP स्टाइल सादा सेट किया गया"
          } else {
            "CP स्टाइल सफलतापूर्वक लागू हो गया 💞"
          }
          _events.tryEmit(msg)
        }
        .onFailure { err ->
          _events.tryEmit(err.message ?: "CP स्टाइल बदलने में त्रुटि")
        }
    }
  }

  fun saveRocketTierConfig(
    rocketLevel: Int,
    frameLink: String,
    frameImageUri: Uri? = null,
    onDone: () -> Unit = {},
  ) {
    if (!isAdminUser) {
      _events.tryEmit("केवल एडमिन Gmail (chndra3735@gmail.com) से ही रॉकेट फ्रेम लिंक सेव किया जा सकता है।")
      return
    }
    val safeLevel = rocketLevel.coerceIn(1, 5)
    viewModelScope.launch {
      _isUploadingMedia.value = true
      try {
        var finalFrameUrl = VideoLinkResolver.extractFirstHttpUrl(frameLink)
        if (frameImageUri != null) {
          val up = supabaseStorage.uploadMediaFromUri(
            uri = frameImageUri,
            folder = "rocket_frames",
            uid = currentUserId,
            isVideo = false,
          )
          up.onSuccess { finalFrameUrl = it }
            .onFailure { err ->
              _events.tryEmit(err.message ?: "रॉकेट फ्रेम अपलोड विफल")
              return@launch
            }
        } else if (finalFrameUrl.isNotBlank() && finalFrameUrl.length <= 800 &&
          !finalFrameUrl.lowercase().let {
            it.contains(".gif") || it.contains(".png") || it.contains(".webp") || it.contains(".jpg") || it.contains(".jpeg") || it.contains("supabase.co")
          }
        ) {
          kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            VideoLinkResolver.resolveImageUrl(finalFrameUrl)
          }.onSuccess { resolved ->
            if (resolved.length <= 800) finalFrameUrl = resolved
          }
        }

        val cleanUrl = finalFrameUrl.trim().take(800)
        repository.upsertRocketTierConfig(safeLevel, cleanUrl)
          .onSuccess {
            val msg = if (cleanUrl.isBlank()) {
              "रॉकेट LV.$safeLevel फ्रेम लिंक हटा दिया गया।"
            } else {
              "रॉकेट LV.$safeLevel इनाम फ्रेम लिंक सेव हो गया! विजेताओं को ऑटो-मिलेगा 👑"
            }
            _events.tryEmit(msg)
            onDone()
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "रॉकेट फ्रेम सेव करने में त्रुटि")
          }
      } finally {
        _isUploadingMedia.value = false
      }
    }
  }

  fun equipRocketFrame(rocketLevel: Long) {
    val profile = currentProfileOrDefault()
    val safeLevel = rocketLevel.coerceIn(0L, 5L)
    if (safeLevel in 1L..5L) {
      val wonUrl = profile.awardedRocketFrames[safeLevel.toString()]?.trim().orEmpty()
      if (wonUrl.isBlank()) {
        _events.tryEmit("रॉकेट LV.$safeLevel फ्रेम टॉप-3 विजेता बनने पर मिलेगा।")
        return
      }
    }
    viewModelScope.launch {
      repository.updateEquippedRocketFrame(safeLevel)
        .onSuccess {
          val msg = if (safeLevel == 0L) {
            "रॉकेट फ्रेम उतारा गया ✓"
          } else {
            "रॉकेट LV.$safeLevel विजेता फ्रेम पहना गया 👑"
          }
          _events.tryEmit(msg)
        }
        .onFailure { err ->
          _events.tryEmit(err.message ?: "रॉकेट फ्रेम बदलने में त्रुटि")
        }
    }
  }

  fun claimLevelTierReward(badgeLevel: Int) {
    val profile = (userProfile.value as? UiState.Success)?.data ?: return
    val userLevel = SwarUserIdentity.levelForProfile(profile).level
    val tier = SwarUserIdentity.levelTiers.firstOrNull { it.badgeLevel == badgeLevel } ?: return
    if (userLevel < tier.minLevel) {
      _events.tryEmit("यह इनाम LV.${tier.minLevel} खुलने पर अनलॉक होगा।")
      return
    }
    val reward = levelConfigs.value[badgeLevel]?.rewardCoins ?: 0L
    if (reward <= 0L) {
      _events.tryEmit("इस स्तर पर अभी कोई कॉइन बोनस सेट नहीं है।")
      return
    }
    if (badgeLevel in _claimedLevelTiers.value || !claimingTiersInFlight.add(badgeLevel)) {
      _events.tryEmit("इस स्तर का कॉइन इनाम पहले ही मिल चुका है।")
      return
    }
    viewModelScope.launch {
      try {
        repository.claimLevelRewardCoins(badgeLevel, reward)
          .onSuccess { granted ->
            if (granted > 0L) {
              _claimedLevelTiers.update { it + badgeLevel }
              _events.tryEmit("🎉 LV.$badgeLevel बोनस: +$granted कॉइंस आपके वॉलेट में जुड़ गए!")
            } else {
              _claimedLevelTiers.update { it + badgeLevel }
              _events.tryEmit("यह इनाम पहले ही प्राप्त हो चुका है।")
            }
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "इनाम कॉइंस लेने में त्रुटि")
          }
      } finally {
        claimingTiersInFlight.remove(badgeLevel)
      }
    }
  }

  fun sendEmojiReaction(item: EmojiCatalogItem) {
    recordRoomUserActivity()
    if (SwarCatalogDefaults.isCpLoveEmojiCategory(item.category)) {
      val ownCp = SwarUserIdentity.findAcceptedCpForUser(currentUserId, acceptedCpLinks.value)
      if (ownCp == null) {
        _events.tryEmit("🔒 'प्यार' इमोजी केवल जुड़ी हुई दो CP / दोस्त ID के लिए अनलॉक होते हैं। पहले प्रोफ़ाइल → CP में ID जोड़ें!")
        return
      }
    }
    val display = buildString {
      if (item.symbol.isNotBlank()) append(item.symbol).append(" ")
      append(item.label)
    }.trim().ifBlank { "इमोजी" }
    sendRoomText(
      text = display,
      messageType = "emoji",
      emojiId = item.id,
      emojiImageUrl = item.imageUrl,
      emojiSymbol = item.symbol,
    )
  }

  fun sendGift(
    gift: GiftCatalogItem,
    recipientUid: String,
    recipientName: String,
    quantity: Int,
  ) {
    val room = activeRoom.value ?: return
    recordRoomUserActivity()
    if (SwarCatalogDefaults.isCpLuckyGiftCategory(gift.category)) {
      val cpPartnerMatch = SwarUserIdentity.areAcceptedCpPartners(
        currentUserId,
        recipientUid,
        acceptedCpLinks.value,
      )
      if (cpPartnerMatch == null) {
        val ownCp = SwarUserIdentity.findAcceptedCpForUser(currentUserId, acceptedCpLinks.value)
        val msg = if (ownCp == null) {
          "लकी गिफ्ट केवल जुड़ी हुई CP जोड़ी ही भेज सकती है। पहले प्रोफ़ाइल → CP में जाकर जोड़ी बनाएं।"
        } else {
          "लकी गिफ्ट केवल आपके CP पार्टनर (${ownCp.partnerNameFor(currentUserId)}) को ही भेजा जा सकता है!"
        }
        _events.tryEmit(msg)
        return
      }
    }
    viewModelScope.launch {
      repository.sendGiftTransaction(
        room = room,
        sender = currentProfileOrDefault(),
        recipientUid = recipientUid,
        recipientName = recipientName,
        gift = gift,
        quantity = quantity,
        nowMs = System.currentTimeMillis() + serverClockOffsetMs,
      ).onSuccess { event ->
        // Snapshot observer also receives this event; mark & enqueue strictly for the active room
        if (_activeRoomId.value == event.roomId && seenGiftEventIds.add(event.id)) {
          enqueueFullScreenGift(event)
          triggerOrQueueMarquee(event)
        }
        if (event.recipientUid.isNotBlank() &&
          !event.recipientUid.equals("all", ignoreCase = true) &&
          event.recipientUid != currentUserId
        ) {
          _userReceivedGiftsMap.update { currentMap ->
            val existing = currentMap[event.recipientUid].orEmpty()
            if (existing.any { it.id == event.id }) currentMap
            else currentMap + (event.recipientUid to (listOf(event) + existing))
          }
        }
        if (event.diamondsAwarded > 0L) {
          _events.tryEmit("🎁 ${event.recipientName} को ${event.giftName} गिफ्ट भेजा गया!")
        }
      }.onFailure { err ->
        _events.tryEmit(err.message ?: "गिफ्ट भेजा नहीं जा सका")
      }
    }
  }

  fun exchangeDiamondsToCoins(requestedDiamonds: Long) {
    if (_isExchangingDiamonds.value) return
    if (requestedDiamonds <= 0L) {
      _events.tryEmit("बदलने के लिए कम से कम 1 💎 डायमंड चुनें")
      return
    }
    viewModelScope.launch {
      _isExchangingDiamonds.value = true
      try {
        repository.exchangeDiamondsToCoins(requestedDiamonds)
          .onSuccess { result ->
            _lastDiamondExchange.value = result
            _events.tryEmit(
              "💎 ${SwarUserIdentity.formatIndianNumber(result.exchangedDiamonds)} डायमंड → 🪙 +${SwarUserIdentity.formatIndianNumber(result.addedCoins)} कॉइंस में बदले गए!"
            )
          }
          .onFailure { err ->
            _events.tryEmit(unwrapFirestoreMessage(err, "डायमंड को कॉइंस में नहीं बदला जा सका"))
          }
      } finally {
        _isExchangingDiamonds.value = false
      }
    }
  }

  fun dismissRocketLaunchOverlay() {
    _activeRocketLaunchEvent.value = null
  }

  fun checkForAppUpdate(manual: Boolean = true) {
    val repoSlug = _configuredGithubRepo.value.ifBlank {
      GitHubUpdateChecker.extractRepoSlug(BuildConfig.GITHUB_REPO).orEmpty()
    }
    if (repoSlug.isBlank()) {
      if (manual) {
        val msg = "GitHub रिपॉजिटरी लिंक अभी सेट नहीं है। एडमिन प्रोफ़ाइल में लिंक सेव करें या GitHub Actions से APK बिल्ड करें।"
        _updateCheckError.value = msg
        _events.tryEmit(msg)
      }
      return
    }
    if (_isCheckingUpdate.value) return
    viewModelScope.launch {
      _isCheckingUpdate.value = true
      _updateCheckError.value = null
      try {
        GitHubUpdateChecker.checkLatestRelease(
          repoInput = repoSlug,
          currentVersionName = BuildConfig.VERSION_NAME,
          currentVersionCode = BuildConfig.VERSION_CODE,
        ).onSuccess { info ->
          _appUpdateInfo.value = info
          if (manual) {
            if (info.hasUpdate) {
              _dismissedUpdateTag.value = null
              _events.tryEmit("नया अपडेट ${info.latestVersionTag} उपलब्ध है!")
            } else {
              _events.tryEmit("ऐप पहले से नवीनतम वर्ज़न (v${BuildConfig.VERSION_NAME}) पर है।")
            }
          }
        }.onFailure { err ->
          val msg = err.message ?: "अपडेट जांच विफल रही"
          if (manual) {
            _updateCheckError.value = msg
            _events.tryEmit(msg)
          } else {
            Log.w(TAG, "Auto update check skipped: $msg")
          }
        }
      } finally {
        _isCheckingUpdate.value = false
      }
    }
  }

  fun saveGithubRepoLink(rawLink: String) {
    if (!isAdminUser) {
      _events.tryEmit("केवल एडमिन Gmail (chndra3735@gmail.com) से ही GitHub लिंक बदला जा सकता है।")
      return
    }
    val slug = GitHubUpdateChecker.extractRepoSlug(rawLink)
    if (slug == null) {
      val msg = "कृपया मान्य GitHub लिंक दर्ज करें (जैसे: https://github.com/username/SwarRoom)।"
      _updateCheckError.value = msg
      _events.tryEmit(msg)
      return
    }
    viewModelScope.launch {
      _isCheckingUpdate.value = true
      _updateCheckError.value = null
      repository.saveAppUpdateConfig("https://github.com/$slug")
        .onSuccess {
          _configuredGithubRepo.value = slug
          updatePrefs?.edit()?.putString(KEY_GITHUB_REPO, slug)?.apply()
          _isCheckingUpdate.value = false
          _events.tryEmit("GitHub लिंक ($slug) सभी यूज़र्स के लिए सेव हो गया! अपडेट जांच शुरू...")
          checkForAppUpdate(manual = true)
        }
        .onFailure { err ->
          _isCheckingUpdate.value = false
          val msg = err.message ?: "GitHub लिंक सेव करने में त्रुटि"
          _updateCheckError.value = msg
          _events.tryEmit(msg)
        }
    }
  }

  fun dismissUpdatePrompt() {
    _dismissedUpdateTag.value = _appUpdateInfo.value?.latestVersionTag
  }

  fun claimDailyBonusCoins() {
    viewModelScope.launch {
      repository.claimBonusCoins(500L)
        .onSuccess { newBalance ->
          _events.tryEmit("🪙 +500 कॉइंस जुड़े! नया बैलेंस: $newBalance")
        }
        .onFailure {
          _events.tryEmit("कॉइंस जोड़ने में त्रुटि")
        }
    }
  }

  fun applyLuckyGameCoinDelta(delta: Long) {
    if (delta == 0L) return
    viewModelScope.launch {
      repository.applyLuckyGameCoinDelta(delta)
        .onFailure { err ->
          _events.tryEmit(unwrapFirestoreMessage(err, "कॉइन अपडेट नहीं हो सके।"))
        }
    }
  }

  fun rechargeWalletPack(pack: com.example.data.model.WalletRechargePack) {
    if (!isAdminUser) {
      _events.tryEmit("कॉइंस रिचार्ज केवल एडमिन पैनल द्वारा ही किया जाता है। अपनी 10-अंकीय ID एडमिन को भेजें।")
      return
    }
    if (_isRechargingCoins.value) return
    viewModelScope.launch {
      _isRechargingCoins.value = true
      try {
        repository.rechargeWalletPack(pack)
          .onSuccess { newBalance ->
            val formattedBalance = com.example.data.model.WalletRechargeCatalog.formatCommaCoins(newBalance)
            _events.tryEmit("🪙 ${pack.priceLabel} रिचार्ज सफल! +${pack.displayCoins} कॉइंस जुड़े (कुल: $formattedBalance)")
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "रिचार्ज पूरा करने में त्रुटि हुई")
          }
      } finally {
        _isRechargingCoins.value = false
      }
    }
  }

  fun adminRechargeWalletPackById(
    numericId: String,
    pack: com.example.data.model.WalletRechargePack,
  ) {
    if (!canPerformRechargeAction()) {
      _events.tryEmit("केवल एडमिन या रिचार्ज एजेंट ही यूज़र्स को रिचार्ज पैक क्रेडिट कर सकते हैं।")
      return
    }
    val cleanId = numericId.filter { it.isDigit() }
    if (cleanId.length != 10) {
      _events.tryEmit("कृपया सही 10 अंकों की ID दर्ज करें।")
      return
    }
    if (_isGrantingAdminCoins.value) return
    viewModelScope.launch {
      _isGrantingAdminCoins.value = true
      try {
        repository.addCoinsByNumericId(cleanId, pack.coins)
          .onSuccess { summary ->
            _lastAdminCoinGrant.value = summary
            val safeName = summary.displayName.ifBlank { "यूज़र" }
            val formattedNew = com.example.data.model.WalletRechargeCatalog.formatCommaCoins(summary.newBalance)
            _events.tryEmit(
              "🪙 $safeName (ID: ${summary.numericId}) में ${pack.priceLabel} पैक (+${pack.displayCoins} कॉइंस) रिचार्ज हो गया! नया बैलेंस: $formattedNew"
            )
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "रिचार्ज पैक क्रेडिट करने में त्रुटि हुई।")
          }
      } finally {
        _isGrantingAdminCoins.value = false
      }
    }
  }

  fun uploadRechargeScreenshot(
    imageUri: Uri,
    pack: WalletRechargePack? = null,
    note: String = "",
    deleteTempFileAfter: File? = null,
  ) {
    if (_isUploadingRechargeScreenshot.value) return
    if (!supabaseStorage.isConfigured()) {
      deleteTempFileAfter?.let { runCatching { it.delete() } }
      _events.tryEmit("मीडिया स्टोरेज कॉन्फ़िगर नहीं है — स्क्रीनशॉट अपलोड नहीं हो सका।")
      return
    }
    viewModelScope.launch {
      _isUploadingRechargeScreenshot.value = true
      try {
        val uploadResult = supabaseStorage.uploadMediaFromUri(
          uri = imageUri,
          folder = "recharge_receipts",
          uid = currentUserId,
          isVideo = false,
        )
        val uploadedUrl = uploadResult.getOrElse { err ->
          _events.tryEmit(err.message ?: "स्क्रीनशॉट अपलोड नहीं हो सका — कृपया दोबारा प्रयास करें।")
          return@launch
        }
        val finalNote = note.trim().ifBlank {
          if (deleteTempFileAfter != null) "शेयर शीट से अपलोड किया गया" else "गूगल बटुआ से अपलोड किया गया"
        }
        repository.submitRechargeReceipt(
          profile = currentProfileOrDefault(),
          userEmail = currentUserEmail,
          screenshotUrl = uploadedUrl,
          pack = pack,
          note = finalNote,
        ).onSuccess { receipt ->
          _lastUploadedReceipt.value = receipt
          _events.tryEmit(
            "✅ पेमेंट स्क्रीनशॉट एडमिन पैनल में अपलोड हो गया! (ID: ${receipt.numericId})"
          )
        }.onFailure { err ->
          _events.tryEmit(err.message ?: "स्क्रीनशॉट एडमिन पैनल तक भेजा नहीं जा सका।")
        }
      } finally {
        _isUploadingRechargeScreenshot.value = false
        deleteTempFileAfter?.let { file ->
          withContext(Dispatchers.IO) { runCatching { file.delete() } }
        }
      }
    }
  }

  fun markRechargeReceiptStatusAsAdmin(
    receiptId: String,
    status: String,
    note: String? = null,
  ) {
    if (!isAdminUser) return
    viewModelScope.launch {
      repository.updateRechargeReceiptStatusAsAdmin(receiptId, status, note)
        .onSuccess {
          val msg = when (status) {
            "credited" -> "✅ स्क्रीनशॉट 'पूर्ण / रिचार्ज हो गया' चिह्नित किया गया।"
            "rejected" -> "स्क्रीनशॉट अस्वीकृत चिह्नित किया गया।"
            else -> "स्क्रीनशॉट स्टेटस अपडेट हो गया।"
          }
          _events.tryEmit(msg)
        }
        .onFailure { err ->
          _events.tryEmit(err.message ?: "स्टेटस अपडेट करने में त्रुटि हुई।")
        }
    }
  }

  fun deleteRechargeReceiptAsAdmin(receipt: RechargeScreenshotReceipt) {
    if (!isAdminUser) return
    viewModelScope.launch {
      repository.deleteRechargeReceiptAsAdmin(receipt.id)
        .onSuccess {
          if (receipt.screenshotUrl.isNotBlank()) {
            runCatching { supabaseStorage.deleteMediaByPublicUrl(receipt.screenshotUrl) }
          }
          _events.tryEmit("🗑️ स्क्रीनशॉट (ID: ${receipt.numericId}) एडमिन पैनल से हटाया गया।")
        }
        .onFailure { err ->
          _events.tryEmit(err.message ?: "स्क्रीनशॉट हटाने में त्रुटि हुई।")
        }
    }
  }

  fun refreshOwnNumericId() {
    val profile = currentProfileOrDefault()
    val ownId = SwarUserIdentity.numericIdForAccount(currentUserId, currentUserEmail)
    viewModelScope.launch {
      repository.upsertNumericIdLookup(profile.displayName, profile.avatarUrl, userEmail = currentUserEmail)
        .onSuccess {
          _events.tryEmit("आपका 10-अंकीय CP ID सिंक व तैयार है: $ownId")
        }
        .onFailure { err ->
          _events.tryEmit(err.message ?: "ID सिंक करने में त्रुटि")
        }
    }
  }

  fun sendCpRequestByNumericId(
    recipientNumericId: String,
    bondTitle: String = "दोस्त",
    onSuccess: () -> Unit = {},
  ) {
    if (_isSubmittingCpAction.value) return
    val profile = currentProfileOrDefault()
    viewModelScope.launch {
      _isSubmittingCpAction.value = true
      try {
        repository.upsertNumericIdLookup(profile.displayName, profile.avatarUrl, userEmail = currentUserEmail)
        repository.sendCpRequest(
          senderProfile = profile,
          recipientNumericId = recipientNumericId,
          bondTitle = bondTitle,
        ).onSuccess { rel ->
          val partnerName = rel.partnerNameFor(currentUserId)
          _events.tryEmit("💌 $partnerName को CP अनुरोध भेज दिया गया! स्वीकार करते ही दोनों ID जुड़ जाएंगी।")
          onSuccess()
        }.onFailure { err ->
          _events.tryEmit(err.message ?: "CP अनुरोध भेजा नहीं जा सका")
        }
      } finally {
        _isSubmittingCpAction.value = false
      }
    }
  }

  fun acceptCpRequest(cp: CpRelationship) {
    if (_isSubmittingCpAction.value) return
    val profile = currentProfileOrDefault()
    viewModelScope.launch {
      _isSubmittingCpAction.value = true
      try {
        repository.upsertNumericIdLookup(profile.displayName, profile.avatarUrl, userEmail = currentUserEmail)
        repository.acceptCpRequest(cp.id, profile)
          .onSuccess {
            val partnerName = cp.partnerNameFor(currentUserId)
            _events.tryEmit("💖 बधाई हो! आप और $partnerName अब एक CP जोड़ी में जुड़ गए हैं!")
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "CP अनुरोध स्वीकार नहीं हो सका")
          }
      } finally {
        _isSubmittingCpAction.value = false
      }
    }
  }

  fun declineOrBreakCp(cp: CpRelationship) {
    if (_isSubmittingCpAction.value) return
    val wasAccepted = cp.status == "accepted"
    val wasIncoming = cp.status == "pending" && cp.recipientUid == currentUserId
    viewModelScope.launch {
      _isSubmittingCpAction.value = true
      try {
        repository.declineOrBreakCp(cp.id)
          .onSuccess {
            val msg = when {
              wasAccepted -> "CP जोड़ी अलग हो गई है।"
              wasIncoming -> "CP अनुरोध अस्वीकार कर दिया गया।"
              else -> "भेजा गया CP अनुरोध वापस ले लिया गया।"
            }
            _events.tryEmit(msg)
          }
          .onFailure { err ->
            _events.tryEmit(err.message ?: "CP कार्रवाई पूरी नहीं हो सकी")
          }
      } finally {
        _isSubmittingCpAction.value = false
      }
    }
  }

  private fun unwrapFirestoreMessage(error: Throwable, fallback: String): String {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val rootError = firestoreError ?: error
    Log.w(TAG, "Stream error", rootError)
    return rootError.message ?: fallback
  }

  override fun onCleared() {
    super.onCleared()
    val pendingLogId = activeVisitLogId
    val enteredMs = activeVisitEnteredAtMs
    activeVisitLogId = null
    activeVisitEnteredAtMs = 0L
    if (!pendingLogId.isNullOrBlank() && enteredMs > 0L) {
      val exitedMs = System.currentTimeMillis()
      val durSec = ((exitedMs - enteredMs) / 1000L).coerceAtLeast(1L)
      kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
        runCatching { repository.updateRoomVisitDuration(pendingLogId, exitedMs, durSec) }
      }
    }
    registeredNetworkCallback?.let { cb ->
      runCatching { registeredConnectivityManager?.unregisterNetworkCallback(cb) }
    }
    registeredNetworkCallback = null
    registeredConnectivityManager = null
    appContext?.let { ctx ->
      SeatPresenceTracker.cleanupSynchronously(ctx, timeoutMs = 800L)
    }
    SeatPresenceTracker.registerAudioDisconnect(null)
    roomMusicPlayer.release()
    audioEngine.release()
  }

  companion object {
    private const val TAG = "SwarRoomVM"
    private const val STOP_TIMEOUT_MS = 5000L
    private const val ADMIN_EMAIL = "chndra3735@gmail.com"
    private const val KEY_BLOCKED_UIDS = "blocked_uids"
    private const val KEY_RECENT_ROOM_IDS = "recent_room_ids"
    private const val MAX_RECENT_ROOMS = 30
    private const val KEY_HIDDEN_EMOJIS = "hidden_emojis"
    private const val KEY_HIDDEN_GIFTS = "hidden_gifts"
    private const val KEY_GITHUB_REPO = "github_repo_slug"
    const val HEARTBEAT_INTERVAL_MS = 7_000L
    const val PRESENCE_STALE_MS = 25_000L
    const val SEAT_STALE_MS = 28_000L
    const val IDLE_AUTO_DISCONNECT_MS = 15L * 60L * 1000L

    fun shouldAutoDisconnectForInactivity(
      lastActivityAtMs: Long,
      nowMs: Long,
      idleTimeoutMs: Long = IDLE_AUTO_DISCONNECT_MS,
    ): Boolean {
      // Disabled so silent/screen-locked users stay connected until explicit Power-Off exit.
      return false
    }

    fun isTimestampFresh(
      tsMillis: Long?,
      estimatedServerNowMs: Long,
      staleThresholdMs: Long = PRESENCE_STALE_MS,
    ): Boolean {
      if (tsMillis == null) return true
      return (estimatedServerNowMs - tsMillis) <= staleThresholdMs
    }

    fun filterLiveRoomMessages(
      messages: List<RoomMessage>,
      blockedUids: Set<String>,
      liveMemberUids: Set<String>,
      roomJoinedAtMs: Long,
      sessionJoinWindowMs: Long = 1_500L,
      pendingWriteIds: Set<String> = emptySet(),
      localJoinedAtMs: Long = roomJoinedAtMs,
      isInitialCacheUnverified: Boolean = false,
    ): List<RoomMessage> {
      return messages.filter { msg ->
        if (msg.senderUid in blockedUids) return@filter false
        if (msg.id.isNotBlank() && msg.id in pendingWriteIds) {
          val pendingCreatedMs = msg.createdAt?.toDate()?.time
          return@filter pendingCreatedMs == null ||
            localJoinedAtMs <= 0L ||
            pendingCreatedMs >= localJoinedAtMs - sessionJoinWindowMs
        }
        if (isInitialCacheUnverified) return@filter false
        if (msg.messageType == "join") {
          if (msg.senderUid !in liveMemberUids) return@filter false
          if (roomJoinedAtMs > 0L) {
            val createdMs = msg.createdAt?.toDate()?.time
            if (createdMs != null && createdMs < roomJoinedAtMs - sessionJoinWindowMs) {
              return@filter false
            }
          }
          return@filter true
        }
        if (roomJoinedAtMs > 0L) {
          val createdMs = msg.createdAt?.toDate()?.time ?: return@filter false
          if (createdMs < roomJoinedAtMs) {
            return@filter false
          }
        }
        true
      }
    }

    fun shouldPlayRoomGiftEvent(
      event: GiftEvent,
      activeRoomId: String?,
      joinedAtLocalMs: Long,
      serverClockOffsetMs: Long,
      hasServerClockCalibration: Boolean,
      isPostInitialRoomSnapshot: Boolean,
    ): Boolean {
      if (activeRoomId.isNullOrBlank() || event.roomId != activeRoomId) return false
      if (isPostInitialRoomSnapshot) return true
      val createdMs = event.createdAt?.toDate()?.time ?: return true
      if (joinedAtLocalMs <= 0L) return true
      return if (hasServerClockCalibration) {
        val estimatedServerJoinMs = joinedAtLocalMs + serverClockOffsetMs
        createdMs >= estimatedServerJoinMs - 15_000L
      } else {
        createdMs >= joinedAtLocalMs - 300_000L
      }
    }
    fun isRoomKickTargetAllowed(
      isActorModerator: Boolean,
      actorUid: String,
      roomOwnerId: String,
      targetUid: String,
      protectedAdminUids: Set<String>,
    ): Boolean {
      if (!isActorModerator) return false
      if (targetUid.isBlank() || targetUid == actorUid) return false
      if (targetUid == roomOwnerId) return false
      if (targetUid in protectedAdminUids) return false
      return true
    }

    fun filterAndSortLobbyRooms(
      rooms: List<VoiceRoom>,
      selectedTab: String,
      searchQuery: String,
      currentUserId: String,
      isAdminUser: Boolean,
      protectedAdminUids: Set<String>,
      activeRoomId: String?,
      followedUserIds: Set<String>,
      recentRoomIds: List<String>,
    ): List<VoiceRoom> {
      fun isPinnedAdmin(room: VoiceRoom): Boolean =
        room.ownerId in protectedAdminUids || (isAdminUser && room.ownerId == currentUserId)

      val q = searchQuery.trim()
      val matchingQuery = rooms.filter { room ->
        q.isEmpty() ||
          room.title.contains(q, ignoreCase = true) ||
          room.roomCode.contains(q, ignoreCase = true)
      }

      return when (selectedTab) {
        "फॉलोइंग" -> matchingQuery
          .filter { it.ownerId in followedUserIds }
          .sortedWith(
            compareByDescending<VoiceRoom> { isPinnedAdmin(it) }
              .thenByDescending { it.listenerCount }
              .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L },
          )

        "हाल ही का" -> {
          val orderMap = recentRoomIds.withIndex().associate { (idx, id) -> id to idx }
          matchingQuery
            .filter { it.id in orderMap }
            .sortedBy { orderMap[it.id] ?: Int.MAX_VALUE }
        }

        else -> matchingQuery
          .filter { room ->
            isPinnedAdmin(room) ||
              room.listenerCount > 0L ||
              (activeRoomId != null && room.id == activeRoomId)
          }
          .sortedWith(
            compareByDescending<VoiceRoom> { isPinnedAdmin(it) }
              .thenByDescending { it.listenerCount }
              .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L },
          )
      }
    }
  }
}
