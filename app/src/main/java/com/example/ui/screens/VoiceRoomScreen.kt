package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.audio.VoiceAudioEngine
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.zIndex
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.DeviceMusicTrack
import com.example.audio.RoomMusicState
import com.example.data.model.BlockedUserRecord
import com.example.data.model.CpLevelTierConfig
import com.example.data.model.CpRelationship
import com.example.data.model.EmojiCatalogItem
import com.example.data.model.EntryPattiCategory
import com.example.data.model.GiftCatalogItem
import com.example.data.model.GiftEvent
import com.example.data.model.LevelTierConfig
import com.example.data.model.ResolvedEntryAppearance
import com.example.data.model.RocketLaunchEvent
import com.example.data.model.RocketTierConfig
import com.example.data.model.RoomKickLog
import com.example.data.model.RoomMessage
import com.example.data.model.RoomPresenceMember
import com.example.data.model.RoomRocketState
import com.example.data.model.RoomSeat
import com.example.data.model.SvipSystem
import com.example.data.model.SvipTierConfig
import com.example.data.model.SwarUserIdentity
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.data.model.WalletRechargePack
import com.example.ui.components.AdjacentCpFloatingCrest
import com.example.ui.components.AdjacentCpSeatBridgeCanvas
import com.example.ui.components.BlockedUsersListDialog
import com.example.ui.components.CpLevelCardsShowcaseDialog
import com.example.ui.components.CrossRoomGiftMarqueeStrip
import com.example.ui.components.EmojiPanelSheet
import com.example.ui.components.FramedUserAvatar
import com.example.ui.components.FullScreenGiftOverlay
import com.example.ui.components.FullScreenRocketLaunchOverlay
import com.example.ui.components.GiftPanelSheet
import com.example.ui.components.JointCpProfileCard
import com.example.ui.components.LevelCardsShowcaseDialog
import com.example.ui.components.OrnateWingedLevelCrest
import com.example.ui.components.ProfileSideBadgesShowcaseCard
import com.example.ui.components.ReceivedGiftsMedalDialog
import com.example.ui.components.RocketDetailsDialog
import com.example.ui.components.LuckyJackpotCompactWidget
import com.example.ui.components.LuckyJackpotGameSheet
import com.example.ui.components.RoomRocketCompactWidget
import com.example.ui.components.RoomSettingsSheet
import com.example.ui.components.RoyalGoldenEntryBanner
import com.example.ui.components.SvipBadgePill
import com.example.ui.components.TypingBannerChatBubble
import com.example.ui.components.UserAvatar
import androidx.compose.material.icons.filled.Favorite
import com.example.ui.theme.SwarCoral
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarGold
import com.example.ui.theme.SwarMint
import com.example.ui.theme.SwarViolet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class ActiveSeatEmoji(
  val messageId: String,
  val emojiId: String = "",
  val symbol: String,
  val imageUrl: String,
)

internal data class ActiveJoinEntryEvent(
  val keyId: String,
  val senderUid: String,
  val senderName: String,
  val senderAvatarUrl: String,
)

internal fun resolveSeatEmojiReaction(
  msg: RoomMessage,
  emojiCatalog: List<EmojiCatalogItem>,
  fallbackKeyId: String = msg.id,
): ActiveSeatEmoji {
  val matchedById = msg.emojiId.takeIf { it.isNotBlank() }?.let { id ->
    emojiCatalog.firstOrNull { it.id == id }
  }
  val hasDirectIdentity =
    msg.emojiId.isNotBlank() || msg.emojiImageUrl.isNotBlank() || msg.emojiSymbol.isNotBlank()
  val legacyMatchedByText = if (!hasDirectIdentity) {
    emojiCatalog.firstOrNull { item ->
      val expected = buildString {
        if (item.symbol.isNotBlank()) append(item.symbol).append(" ")
        append(item.label)
      }.trim()
      expected == msg.text || item.label == msg.text
    }
  } else {
    null
  }
  val matchedItem = matchedById ?: legacyMatchedByText
  val resolvedEmojiId = msg.emojiId.ifBlank { matchedItem?.id.orEmpty() }
  val resolvedImageUrl = msg.emojiImageUrl.ifBlank { matchedItem?.imageUrl.orEmpty() }
  val resolvedSymbol = msg.emojiSymbol.ifBlank {
    matchedItem?.symbol?.ifBlank { "" }
      ?: msg.text.substringBefore(" ").ifBlank { "😊" }
  }
  return ActiveSeatEmoji(
    messageId = fallbackKeyId,
    emojiId = resolvedEmojiId,
    symbol = resolvedSymbol,
    imageUrl = resolvedImageUrl,
  )
}

private data class RoomProfileTarget(
  val uid: String,
  val displayName: String,
  val avatarUrl: String,
  val seat: RoomSeat? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceRoomScreen(
  room: VoiceRoom,
  seats: List<RoomSeat>,
  messages: List<RoomMessage>,
  currentUserId: String,
  isAdminUser: Boolean,
  isUploadingMedia: Boolean,
  userCoins: Long,
  emojiCatalog: List<EmojiCatalogItem>,
  giftCatalog: List<GiftCatalogItem>,
  latestMarqueeGift: GiftEvent?,
  activeFullScreenGift: GiftEvent?,
  isMicMuted: Boolean,
  isSpeakerOn: Boolean,
  isMonitorLoopbackOn: Boolean,
  micAudioLevel: Float,
  onLeaveRoom: () -> Unit,
  onSeatTapped: (RoomSeat, Boolean, () -> Unit) -> Unit,
  onLeaveSeat: () -> Unit,
  onToggleSeatLock: (RoomSeat) -> Unit,
  onToggleMic: (Boolean, () -> Unit) -> Unit,
  onAudioPermissionGranted: () -> Unit,
  onToggleSpeaker: () -> Unit,
  onToggleMonitorLoopback: () -> Unit,
  onSendMessage: (String, String) -> Unit,
  onSendEmoji: (EmojiCatalogItem) -> Unit,
  onAddCustomEmoji: (String, String, String, Uri?, String, () -> Unit) -> Unit,
  onUpdateCustomEmoji: (EmojiCatalogItem, String, String, String, Uri?, String, Boolean, () -> Unit) -> Unit,
  onDeleteCustomEmoji: (EmojiCatalogItem, () -> Unit) -> Unit,
  onSendGift: (GiftCatalogItem, String, String, Int) -> Unit,
  onAddCustomGift: (String, String, String, Long, Uri?, String, String, () -> Unit) -> Unit,
  onUpdateCustomGift: (GiftCatalogItem, String, String, String, Long, Uri?, String, String, Boolean, Boolean, () -> Unit) -> Unit,
  onDeleteCustomGift: (GiftCatalogItem, () -> Unit) -> Unit,
  onDismissFullScreenGift: () -> Unit,
  onClearMarqueeGift: (String) -> Unit = {},
  onClaimBonusCoins: () -> Unit,
  onUpdateRoomSettings: (String, String, String) -> Unit,
  onStartDirectChat: (uid: String, name: String, avatar: String) -> Unit,
  onShowToast: (String) -> Unit,
  currentUserName: String = "",
  currentUserAvatar: String = "",
  currentUserEmail: String = "",
  onToggleSeatMute: (RoomSeat, Boolean, () -> Unit) -> Unit = { _, _, _ -> },
  onMinimizeRoom: () -> Unit = {},
  userProfiles: Map<String, UserProfile> = emptyMap(),
  blockedUserIds: Set<String> = emptySet(),
  onRequestUserProfile: (String) -> Unit = {},
  onBlockUser: (uid: String, name: String) -> Unit = { _, _ -> },
  onUnblockUser: (uid: String, name: String) -> Unit = { _, _ -> },
  onKickSeatOccupant: (RoomSeat) -> Unit = { seat -> onSeatTapped(seat, true) {} },
  onSitOnAvailableSeat: (Boolean, () -> Unit) -> Unit = { hasPerm, requestPerm ->
    val open = seats.firstOrNull { it.occupantUid.isBlank() && !it.isLocked }
    if (open != null) {
      onSeatTapped(open, hasPerm, requestPerm)
    } else {
      onShowToast("अभी कोई खाली सीट उपलब्ध नहीं है।")
    }
  },
  isAgoraConnected: Boolean = false,
  agoraStatusText: String = "",
  giftUploadError: String? = null,
  onClearGiftUploadError: () -> Unit = {},
  emojiUploadError: String? = null,
  onClearEmojiUploadError: () -> Unit = {},
  levelConfigs: Map<Int, LevelTierConfig> = emptyMap(),
  claimedLevelTiers: Set<Int> = emptySet(),
  onSaveLevelTierConfig: (
    badgeLevel: Int,
    entryVideoLink: String,
    entryVideoUri: Uri?,
    frameLink: String,
    frameUri: Uri?,
    rewardCoins: Long,
    badgeLink: String,
    badgeUri: Uri?,
    typingBannerLink: String,
    typingBannerUri: Uri?,
    onDone: () -> Unit,
  ) -> Unit = { _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
  onClaimLevelTierReward: (Int) -> Unit = {},
  livePresenceMembers: List<RoomPresenceMember> = emptyList(),
  kickLogs: List<RoomKickLog> = emptyList(),
  roomMusicState: RoomMusicState = RoomMusicState(),
  scannedMusicTracks: List<DeviceMusicTrack> = emptyList(),
  isScanningMusic: Boolean = false,
  onUpdateRoomIdentity: (title: String, welcomeNotice: String, newCoverUri: Uri?, newCoverLink: String) -> Unit = { title, notice, _, _ ->
    onUpdateRoomSettings(title, room.backgroundTheme, notice)
  },
  onUpdateRoomTheme: (backgroundTheme: String, customThemeUri: Uri?, customThemeLink: String) -> Unit = { theme, _, _ ->
    onUpdateRoomSettings(room.title, theme, room.welcomeNotice)
  },
  onAddRoomManagerById: (String) -> Unit = {},
  onRemoveRoomManager: (String) -> Unit = {},
  onUpdateRoomPinLock: (Boolean, String) -> Unit = { _, _ -> },
  onResizeRoomSeats: (Int) -> Unit = {},
  onPickRoomMusic: (Uri) -> Unit = {},
  onToggleRoomMusicPlayPause: () -> Unit = {},
  onStopRoomMusic: () -> Unit = {},
  onRoomMusicVolumeChange: (Int) -> Unit = {},
  onScanMemoryCardMusic: () -> Unit = {},
  onSelectMusicFolderTree: (Uri) -> Unit = {},
  onPlayScannedMusicTrack: (DeviceMusicTrack) -> Unit = { track -> onPickRoomMusic(track.uri) },
  onPlayNextMusic: () -> Unit = {},
  onPlayPreviousMusic: () -> Unit = {},
  onKickRoomMember: (targetUid: String, targetName: String, targetAvatarUrl: String) -> Unit = { uid, _, _ ->
    seats.firstOrNull { it.occupantUid == uid }?.let { onKickSeatOccupant(it) }
  },
  acceptedCpLinks: List<CpRelationship> = emptyList(),
  onSendCpRequestById: (recipientNumericId: String, bondTitle: String) -> Unit = { _, _ -> },
  userHp: Long = 0L,
  roomRocketState: RoomRocketState? = null,
  activeRocketLaunch: RocketLaunchEvent? = null,
  onDismissRocketLaunch: () -> Unit = {},
  ownEquippedFrameLevel: Long = -1L,
  ownEquippedTypingLevel: Long = -1L,
  ownEquippedEntryVideoLevel: Long = -1L,
  onEquipCosmetic: (frameLevel: Long?, typingLevel: Long?, entryVideoLevel: Long?) -> Unit = { _, _, _ -> },
  isEntryVideoMuted: Boolean = false,
  onToggleEntryVideoMuted: () -> Unit = {},
  cpLevelConfigs: Map<Int, CpLevelTierConfig> = emptyMap(),
  ownEquippedCpFrameLevel: Long = -1L,
  ownEquippedCpTypingLevel: Long = -1L,
  ownEquippedCpEntryVideoLevel: Long = -1L,
  ownEquippedCpCollisionLevel: Long = -1L,
  onSaveCpTierConfig: (
    cpLevel: Int,
    entryVideoLink: String,
    entryVideoUri: Uri?,
    frameLink: String,
    frameUri: Uri?,
    typingBannerLink: String,
    typingBannerUri: Uri?,
    badgeLink: String,
    badgeUri: Uri?,
    seatCollisionLink: String,
    seatCollisionUri: Uri?,
    collisionStyle: String,
    rewardCoins: Long,
    onDone: () -> Unit,
  ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
  onEquipCpCosmetic: (
    cpFrameLevel: Long?,
    cpTypingLevel: Long?,
    cpEntryVideoLevel: Long?,
    cpCollisionLevel: Long?,
  ) -> Unit = { _, _, _, _ -> },
  rocketTierConfigs: Map<Int, RocketTierConfig> = emptyMap(),
  ownAwardedRocketFrames: Map<String, String> = emptyMap(),
  ownEquippedRocketFrameLevel: Long = 0L,
  onSaveRocketTierConfig: (
    rocketLevel: Int,
    frameLink: String,
    frameUri: Uri?,
    onDone: () -> Unit,
  ) -> Unit = { _, _, _, onDone -> onDone() },
  onRemoveKickLog: (RoomKickLog) -> Unit = {},
  blockedUsersList: List<BlockedUserRecord> = emptyList(),
  ownSvipLevel: Int = 0,
  onUserRoomActivity: () -> Unit = {},
  isRechargingCoins: Boolean = false,
  onRechargePack: ((WalletRechargePack) -> Unit)? = null,
  isBluetoothAudioRoute: Boolean = false,
  isWiredHeadsetAudioRoute: Boolean = false,
  onRefreshAudioRouting: () -> Unit = {},
  svipConfigs: Map<Int, SvipTierConfig> = emptyMap(),
  rocketClockNowMs: Long = System.currentTimeMillis(),
  isUploadingRechargeScreenshot: Boolean = false,
  lastUploadedReceiptUrl: String = "",
  onUploadPaymentScreenshot: ((Uri, WalletRechargePack?) -> Unit)? = null,
  myReceivedGifts: List<GiftEvent> = emptyList(),
  userReceivedGiftsMap: Map<String, List<GiftEvent>> = emptyMap(),
  protectedAdminUids: Set<String> = emptySet(),
  micAudioTuning: com.example.audio.VoiceAudioEngine.MicAudioTuning = com.example.audio.VoiceAudioEngine.MicAudioTuning(),
  onUpdateMicAudioTuning: (com.example.audio.VoiceAudioEngine.MicAudioTuning) -> Unit = {},
  onResetMicAudioTuning: () -> Unit = {},
  followedUserIds: Set<String> = emptySet(),
  onToggleFollowUser: (uid: String, name: String, avatar: String) -> Unit = { _, _, _ -> },
  onApplyGameCoinDelta: ((Long) -> Unit)? = null,
) {
  val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
  val coroutineScope = rememberCoroutineScope()
  var showExitOptionsDialog by remember { mutableStateOf(false) }

  BackHandler(enabled = drawerState.isOpen) {
    coroutineScope.launch { drawerState.close() }
  }
  BackHandler(enabled = !drawerState.isOpen) {
    showExitOptionsDialog = true
  }

  val context = LocalContext.current
  val hasAudioPermission = remember(context) {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var promptedBluetoothPermission by remember { mutableStateOf(false) }
  val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
    onResult = { granted ->
      if (granted) {
        onRefreshAudioRouting()
      } else {
        onShowToast(context.getString(R.string.bluetooth_permission_needed))
      }
    },
  )
  val requestBluetoothIfNeeded = remember(context) {
    {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !VoiceAudioEngine.hasBluetoothAudioPermission(context) &&
        VoiceAudioEngine.isBluetoothAudioDeviceConnected(context) &&
        !promptedBluetoothPermission
      ) {
        promptedBluetoothPermission = true
        bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
      }
    }
  }
  val audioPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
    onResult = { granted ->
      hasAudioPermission.value = granted
      if (granted) {
        onAudioPermissionGranted()
        requestBluetoothIfNeeded()
      } else {
        onShowToast(context.getString(R.string.mic_permission_needed))
      }
    },
  )

  LaunchedEffect(room.id) {
    onRefreshAudioRouting()
    requestBluetoothIfNeeded()
  }

  DisposableEffect(context, room.id) {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val deviceCallback = object : AudioDeviceCallback() {
      override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
        onRefreshAudioRouting()
        requestBluetoothIfNeeded()
      }

      override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
        onRefreshAudioRouting()
      }
    }
    runCatching {
      audioManager?.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
    }
    onDispose {
      runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
    }
  }

  var showComposer by remember { mutableStateOf(false) }
  var composerText by remember { mutableStateOf("") }
  var showEmojiPanel by remember { mutableStateOf(false) }
  var showGiftPanel by remember { mutableStateOf(false) }
  var showSettingsDialog by remember { mutableStateOf(false) }
  var showMicTuningSheet by remember { mutableStateOf(false) }
  var showBlockedUsersDialog by remember { mutableStateOf(false) }
  var showRocketDetailsDialog by remember { mutableStateOf(false) }
  var showLuckyGameSheet by remember { mutableStateOf(false) }
  var selectedSeatForSheet by remember { mutableStateOf<RoomSeat?>(null) }
  var selectedProfileTarget by remember { mutableStateOf<RoomProfileTarget?>(null) }
  val effectiveOwnHp = userHp.coerceAtLeast(0L)

  val visibleMessages = remember(messages, blockedUserIds) {
    if (blockedUserIds.isEmpty()) messages
    else messages.filter { it.senderUid !in blockedUserIds }
  }

  val isHost = room.ownerId == currentUserId
  val isManager = currentUserId in room.managerUids
  val isModerator = isHost || isManager
  val configuredSeatCount = room.seatCount.toInt().coerceIn(1, 22)
  val visibleSeats = remember(seats, configuredSeatCount) {
    seats.filter { it.seatIndex in 0L until configuredSeatCount.toLong() }.sortedBy { it.seatIndex }
  }
  val topSeats = remember(visibleSeats, configuredSeatCount, room) {
    val indices = if (configuredSeatCount >= 2) listOf(0L, 1L) else listOf(0L)
    indices.map { idx ->
      visibleSeats.firstOrNull { it.seatIndex == idx } ?: RoomSeat(
        id = "seat_$idx",
        roomId = room.id,
        roomOwnerId = room.ownerId,
        isRoomPublic = room.isPublic,
        seatIndex = idx,
      )
    }
  }
  val guestSeats = remember(visibleSeats) { visibleSeats.filter { it.seatIndex >= 2L } }
  val seatedMembers = remember(visibleSeats) { visibleSeats.filter { it.occupantUid.isNotBlank() } }
  LaunchedEffect(seatedMembers) {
    seatedMembers.forEach { seat ->
      val uid = seat.occupantUid
      if (uid.isNotBlank() && uid != currentUserId && uid !in userProfiles) {
        onRequestUserProfile(uid)
      }
    }
  }
  val seatedUids = remember(seatedMembers) { seatedMembers.map { it.occupantUid }.toSet() }
  val totalSeatCount = configuredSeatCount
  val isCurrentUserSeated = currentUserId in seatedUids
  val hostView = LocalView.current
  DisposableEffect(hostView, isCurrentUserSeated) {
    hostView.keepScreenOn = isCurrentUserSeated
    onDispose {
      hostView.keepScreenOn = false
    }
  }
  val liveAllUids = remember(seatedUids, livePresenceMembers, currentUserId, blockedUserIds) {
    buildSet {
      addAll(seatedUids.filter { it.isNotBlank() && it !in blockedUserIds })
      livePresenceMembers.forEach { member ->
        if (member.userId.isNotBlank() && member.userId !in blockedUserIds) {
          add(member.userId)
        }
      }
      if (currentUserId.isNotBlank()) add(currentUserId)
    }
  }
  val totalInRoom = liveAllUids.size.toLong().coerceAtLeast(1L)
  val audienceCount = (totalInRoom - seatedMembers.size).coerceAtLeast(0L)
  val liveListeners = remember(livePresenceMembers, seatedUids, currentUserId, blockedUserIds) {
    livePresenceMembers
      .filter {
        it.userId.isNotBlank() &&
          it.userId !in seatedUids &&
          it.userId != currentUserId &&
          it.userId !in blockedUserIds
      }
      .distinctBy { it.userId }
  }
  val listState = rememberLazyListState()
  val activeSeatReactions = remember(room.id) { mutableStateMapOf<String, ActiveSeatEmoji>() }
  val seenEmojiIds = remember(room.id) { mutableSetOf<String>() }
  var initialEmojiBatchChecked by remember(room.id) { mutableStateOf(false) }

  var activeFloatingJoinEntry by remember(room.id) { mutableStateOf<ActiveJoinEntryEvent?>(null) }
  val seenJoinEntryIds = remember(room.id) { mutableSetOf<String>() }
  var initialJoinBatchChecked by remember(room.id) { mutableStateOf(false) }

  fun openSeatOrProfileSheet(seat: RoomSeat) {
    if (seat.occupantUid.isNotBlank()) {
      selectedProfileTarget = RoomProfileTarget(
        uid = seat.occupantUid,
        displayName = seat.occupantName,
        avatarUrl = seat.occupantAvatarUrl,
        seat = seat,
      )
    } else {
      selectedSeatForSheet = seat
    }
  }

  LaunchedEffect(visibleMessages.size) {
    if (visibleMessages.isNotEmpty()) {
      listState.animateScrollToItem(visibleMessages.lastIndex)
    }
  }

  LaunchedEffect(visibleMessages, emojiCatalog) {
    val emojiMessages = visibleMessages.filter { it.messageType == "emoji" && it.senderUid.isNotBlank() }
    val now = System.currentTimeMillis()
    if (!initialEmojiBatchChecked && visibleMessages.isNotEmpty()) {
      initialEmojiBatchChecked = true
      emojiMessages.forEachIndexed { index, msg ->
        val keyId = msg.id.ifBlank {
          "${msg.senderUid}_${msg.emojiId}_${msg.emojiImageUrl}_${msg.text}_${msg.createdAt?.seconds ?: 0L}_$index"
        }
        val createdMs = msg.createdAt?.toDate()?.time
        val isJustSent = createdMs == null || (now - createdMs) <= 5000L
        if (!isJustSent) {
          seenEmojiIds.add(keyId)
        }
      }
    }

    emojiMessages.forEachIndexed { index, msg ->
      val keyId = msg.id.ifBlank {
        "${msg.senderUid}_${msg.emojiId}_${msg.emojiImageUrl}_${msg.text}_${msg.createdAt?.seconds ?: 0L}_$index"
      }
      if (seenEmojiIds.add(keyId)) {
        val createdMs = msg.createdAt?.toDate()?.time
        if (createdMs == null || (now - createdMs) <= 15000L) {
          val reaction = resolveSeatEmojiReaction(
            msg = msg,
            emojiCatalog = emojiCatalog,
            fallbackKeyId = keyId,
          )
          activeSeatReactions[msg.senderUid] = reaction
          coroutineScope.launch {
            delay(2800L)
            if (activeSeatReactions[msg.senderUid]?.messageId == reaction.messageId) {
              activeSeatReactions.remove(msg.senderUid)
            }
          }
        }
      }
    }
  }

  LaunchedEffect(visibleMessages) {
    val joinMessages = visibleMessages.filter { it.messageType == "join" && it.senderUid.isNotBlank() }
    val now = System.currentTimeMillis()
    if (!initialJoinBatchChecked && visibleMessages.isNotEmpty()) {
      initialJoinBatchChecked = true
      joinMessages.forEachIndexed { index, msg ->
        val keyId = msg.id.ifBlank {
          "join_${msg.senderUid}_${msg.createdAt?.seconds ?: 0L}_$index"
        }
        val createdMs = msg.createdAt?.toDate()?.time
        val isRecentJoin = createdMs == null || (now - createdMs) <= 10_000L
        if (!isRecentJoin) {
          seenJoinEntryIds.add(keyId)
        }
      }
    }

    joinMessages.forEachIndexed { index, msg ->
      val keyId = msg.id.ifBlank {
        "join_${msg.senderUid}_${msg.createdAt?.seconds ?: 0L}_$index"
      }
      if (seenJoinEntryIds.add(keyId)) {
        val createdMs = msg.createdAt?.toDate()?.time
        if (createdMs == null || (now - createdMs) <= 15_000L) {
          if (msg.senderUid != currentUserId && msg.senderUid !in userProfiles) {
            onRequestUserProfile(msg.senderUid)
          }
          val entryEvt = ActiveJoinEntryEvent(
            keyId = keyId,
            senderUid = msg.senderUid,
            senderName = msg.senderName,
            senderAvatarUrl = msg.senderAvatarUrl,
          )
          activeFloatingJoinEntry = entryEvt
          coroutineScope.launch {
            delay(4_800L)
            if (activeFloatingJoinEntry?.keyId == entryEvt.keyId) {
              activeFloatingJoinEntry = null
            }
          }
        }
      }
    }
  }

  ModalNavigationDrawer(
    drawerState = drawerState,
    drawerContent = {
      RoomParticipantsDrawerSheet(
        room = room,
        totalSeatCount = totalSeatCount,
        totalInRoom = totalInRoom,
        audienceCount = audienceCount,
        seatedMembers = seatedMembers,
        isCurrentUserSeated = isCurrentUserSeated,
        currentUserId = currentUserId,
        currentUserName = currentUserName,
        currentUserAvatar = currentUserAvatar,
        currentUserEmail = currentUserEmail,
        userHp = effectiveOwnHp,
        ownSvipLevel = ownSvipLevel,
        svipConfigs = svipConfigs,
        userProfiles = userProfiles,
        liveListeners = liveListeners,
        onOwnProfileClick = {
          coroutineScope.launch { drawerState.close() }
          val mySeat = seatedMembers.firstOrNull { it.occupantUid == currentUserId }
          selectedProfileTarget = RoomProfileTarget(
            uid = currentUserId,
            displayName = currentUserName.ifBlank { "आप" },
            avatarUrl = currentUserAvatar,
            seat = mySeat,
          )
        },
        onSeatMemberClick = { seat ->
          coroutineScope.launch { drawerState.close() }
          openSeatOrProfileSheet(seat)
        },
        onListenerMemberClick = { uid, name, avatar ->
          coroutineScope.launch { drawerState.close() }
          selectedProfileTarget = RoomProfileTarget(
            uid = uid,
            displayName = name,
            avatarUrl = avatar,
            seat = seatedMembers.firstOrNull { it.occupantUid == uid },
          )
        },
        isModerator = isModerator,
        blockedUsersCount = blockedUsersList.size,
        onOpenBlockedUsers = {
          coroutineScope.launch { drawerState.close() }
          showBlockedUsersDialog = true
        },
        onOpenSettings = {
          coroutineScope.launch { drawerState.close() }
          if (isModerator) {
            showSettingsDialog = true
          }
        },
        onOpenMicAudioTuning = {
          coroutineScope.launch { drawerState.close() }
          showMicTuningSheet = true
        },
        onLeaveRoom = {
          coroutineScope.launch { drawerState.close() }
          onLeaveRoom()
        },
        onClose = { coroutineScope.launch { drawerState.close() } },
      )
    },
  ) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .pointerInput(room.id) {
        awaitPointerEventScope {
          while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.any { it.changedToDownIgnoreConsumed() }) {
              onUserRoomActivity()
            }
          }
        }
      },
  ) {
    // Full-bleed atmospheric background (Preset themes OR Host Custom Theme Background visible to everyone)
    when {
      room.themeBackgroundUrl.isNotBlank() -> {
        AsyncImage(
          model = room.themeBackgroundUrl,
          contentDescription = "रूम थीम बैकग्राउंड",
          modifier = Modifier
            .fillMaxSize()
            .testTag("room_custom_theme_background"),
          contentScale = ContentScale.Crop,
        )
      }
      room.backgroundTheme == "neon" -> {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(Color(0xFF0A0624), Color(0xFF1E0B4B), Color(0xFF062C42))
              )
            ),
        )
      }
      room.backgroundTheme == "sunset" -> {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(Color(0xFF3A0F2E), Color(0xFF6B1E3D), Color(0xFF1F0C29))
              )
            ),
        )
      }
      else -> {
        val bgRes = when (room.backgroundTheme) {
          "aurora" -> R.drawable.img_room_bg_aurora
          else -> R.drawable.img_room_bg_stadium
        }
        Image(
          painter = painterResource(id = bgRes),
          contentDescription = null,
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
      }
    }
    if (room.themeBackgroundUrl.isBlank() && room.coverUrl.isNotBlank()) {
      AsyncImage(
        model = room.coverUrl,
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        alpha = 0.45f,
      )
    }
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(Color(0x99120A26), Color(0x66160D30), Color(0xCC0D071D))
          )
        )
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding(),
    ) {
      // Top Room Bar (Screenshot 1 layout)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Top Room DP — clickable to open Real-Time Side Menu (On-Seat + Listeners)
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable { coroutineScope.launch { drawerState.open() } }
            .testTag("room_dp_menu_button"),
          contentAlignment = Alignment.Center,
        ) {
          UserAvatar(
            url = room.coverUrl.ifBlank { room.ownerAvatarUrl },
            name = room.title.ifBlank { room.ownerName },
            size = 42.dp,
            borderColor = SwarGold,
            borderWidth = 1.5.dp,
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column(
          modifier = Modifier
            .weight(1f)
            .clickable { coroutineScope.launch { drawerState.open() } },
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.WorkspacePremium,
              contentDescription = null,
              tint = SwarGold,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = room.title,
              style = MaterialTheme.typography.titleSmall,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "ID: ${room.roomCode}",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFFD0C9EC),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = "रूम में कुल सदस्य",
                tint = Color(0xFFD0C9EC),
                modifier = Modifier.size(12.dp),
              )
              Spacer(modifier = Modifier.width(2.dp))
              Text(
                text = "$totalInRoom",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD0C9EC),
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }

        if (room.isPinLocked && room.roomPin.isNotBlank()) {
          Surface(
            color = Color(0x55FFB800),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .border(1.dp, SwarGold.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
              .testTag("room_top_lock_badge"),
          ) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = "रूम पिन लॉक सक्रिय",
              tint = SwarGold,
              modifier = Modifier
                .padding(5.dp)
                .size(14.dp),
            )
          }
          Spacer(modifier = Modifier.width(6.dp))
        }

        if (roomMusicState.isPrepared) {
          Surface(
            onClick = {
              if (isModerator) {
                showSettingsDialog = true
              } else {
                onShowToast("रूम संगीत: ${roomMusicState.trackTitle.ifBlank { "चल रहा है" }}")
              }
            },
            color = Color(0x5500E5B4),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .border(1.dp, SwarMint.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
              .testTag("room_top_music_badge"),
          ) {
            Icon(
              imageVector = Icons.Filled.MusicNote,
              contentDescription = "रूम संगीत नियंत्रण",
              tint = SwarMint,
              modifier = Modifier
                .padding(5.dp)
                .size(14.dp),
            )
          }
          Spacer(modifier = Modifier.width(6.dp))
        }

        if (room.clubTag.isNotBlank()) {
          Surface(
            color = Color(0x88173F3B),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.border(1.dp, SwarMint.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
          ) {
            Text(
              text = room.clubTag,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          Spacer(modifier = Modifier.width(6.dp))
        }

        IconButton(
          onClick = { showMicTuningSheet = true },
          modifier = Modifier.testTag("room_mic_tuning_button"),
        ) {
          Icon(
            Icons.Filled.Tune,
            contentDescription = "माइक आवाज़ सेटिंग (Bass • Treble • Boost)",
            tint = if (micAudioTuning.voicePriorityMax || micAudioTuning.micBoostPercent > 100 || micAudioTuning.bassDb != 0 || micAudioTuning.trebleDb != 0 || micAudioTuning.echoEnabled) {
              SwarGold
            } else {
              Color.White
            },
          )
        }
        if (isModerator) {
          IconButton(
            onClick = { showSettingsDialog = true },
            modifier = Modifier.testTag("room_settings_button"),
          ) {
            Icon(Icons.Filled.Settings, contentDescription = "रूम सेटिंग्स", tint = Color.White)
          }
        }
        IconButton(onClick = { onShowToast("रूम ID कॉपी हो गई: ${room.roomCode}") }) {
          Icon(Icons.Filled.Share, contentDescription = "रूम साझा करें", tint = Color.White)
        }
        IconButton(
          onClick = { showExitOptionsDialog = true },
          modifier = Modifier.testTag("leave_room_button"),
        ) {
          Icon(Icons.Filled.PowerSettingsNew, contentDescription = "रूम विकल्प", tint = Color.White)
        }
      }

      // Cross-Room Right-to-Left Gift Announcement Strip
      if (latestMarqueeGift != null) {
        CrossRoomGiftMarqueeStrip(
          event = latestMarqueeGift,
          onFinished = { onClearMarqueeGift(latestMarqueeGift.id) },
        )
      }

      // Official Royal Recharge & Support Banner (shown in admin-owned rooms for all visitors)
      val showOfficialSupportBanner = room.ownerId in protectedAdminUids ||
        (isAdminUser && room.ownerId == currentUserId)
      if (showOfficialSupportBanner) {
        com.example.ui.components.OfficialRoomSupportBanner(
          onContactClick = if (room.ownerId != currentUserId && room.ownerId.isNotBlank()) {
            {
              val ownerName = SwarUserIdentity.sanitizePublicDisplayName(room.ownerName, fallback = "Support")
              onStartDirectChat(room.ownerId, ownerName, room.ownerAvatarUrl)
            }
          } else {
            null
          },
        )
      }

      // Top 2 Host / Co-Host Seats Centered Side-by-Side (with Adjacent CP Animation Bridge if paired)
      val hostPairCp = if (topSeats.size >= 2) {
        SwarUserIdentity.areAcceptedCpPartners(
          topSeats[0].occupantUid,
          topSeats[1].occupantUid,
          acceptedCpLinks,
        )
      } else null
      val hostPairInfo = remember(hostPairCp?.cpXp, hostPairCp?.acceptedAtMs) {
        hostPairCp?.let { SwarUserIdentity.cpLevelInfoFor(it.cpXp, it.acceptedAtMs) }
      }
      val hostLeftColChoice = if (topSeats.size >= 2) {
        val uid = topSeats[0].occupantUid
        if (uid == currentUserId) ownEquippedCpCollisionLevel else (userProfiles[uid]?.equippedCpCollisionLevel ?: -1L)
      } else -1L
      val hostRightColChoice = if (topSeats.size >= 2) {
        val uid = topSeats[1].occupantUid
        if (uid == currentUserId) ownEquippedCpCollisionLevel else (userProfiles[uid]?.equippedCpCollisionLevel ?: -1L)
      } else -1L
      val hostColChoice = when {
        hostLeftColChoice > 0L -> hostLeftColChoice
        hostRightColChoice > 0L -> hostRightColChoice
        hostLeftColChoice == 0L && hostRightColChoice == 0L -> 0L
        else -> -1L
      }
      val hostCollisionCfg = remember(hostPairInfo?.level, cpLevelConfigs, hostColChoice) {
        hostPairInfo?.let { SwarUserIdentity.resolvedCpCollisionConfig(it.level, cpLevelConfigs, hostColChoice) }
      }
      val hostCollisionStyle = hostCollisionCfg?.collisionStyle?.ifBlank {
        hostPairInfo?.let { SwarUserIdentity.cpTierForLevel(it.level).defaultCollisionStyle } ?: "heart_clash"
      } ?: (hostPairInfo?.let { SwarUserIdentity.cpTierForLevel(it.level).defaultCollisionStyle } ?: "heart_clash")

      fun resolveCombinedFrameForUid(uid: String, baseLevel: Int, baseEquippedFrame: Long): String {
        val cpRel = SwarUserIdentity.findAcceptedCpForUser(uid, acceptedCpLinks)
        val cpLvl = cpRel?.let { SwarUserIdentity.cpLevelInfoFor(it.cpXp, it.acceptedAtMs).level } ?: 0
        val cpChoice = if (uid == currentUserId) ownEquippedCpFrameLevel else (userProfiles[uid]?.equippedCpFrameLevel ?: -1L)
        val rocketFrames = if (uid == currentUserId) ownAwardedRocketFrames else (userProfiles[uid]?.awardedRocketFrames ?: emptyMap())
        val rocketChoice = if (uid == currentUserId) ownEquippedRocketFrameLevel else (userProfiles[uid]?.equippedRocketFrameLevel ?: 0L)
        val svipLvl = if (uid == currentUserId) {
          maxOf(ownSvipLevel, SvipSystem.statusForProfile(userProfiles[uid]).activeLevel)
        } else {
          SvipSystem.statusForProfile(userProfiles[uid]).activeLevel
        }
        return SwarUserIdentity.resolvedCombinedFrameUrl(
          baseLevel = baseLevel,
          levelConfigs = levelConfigs,
          equippedFrameLevel = baseEquippedFrame,
          cpLevel = cpLvl,
          cpLevelConfigs = cpLevelConfigs,
          equippedCpFrameLevel = cpChoice,
          awardedRocketFrames = rocketFrames,
          equippedRocketFrameLevel = rocketChoice,
          svipLevel = svipLvl,
          svipConfigs = svipConfigs,
        )
      }

      fun resolveCombinedTypingForUid(
        uid: String,
        baseLevel: Int,
        baseEquippedTyping: Long,
        senderSvipLevel: Int,
      ): com.example.data.model.ResolvedTypingAppearance {
        val cpRel = SwarUserIdentity.findAcceptedCpForUser(uid, acceptedCpLinks)
        val cpLvl = cpRel?.let { SwarUserIdentity.cpLevelInfoFor(it.cpXp, it.acceptedAtMs).level } ?: 0
        val cpChoice = if (uid == currentUserId) ownEquippedCpTypingLevel else (userProfiles[uid]?.equippedCpTypingLevel ?: -1L)
        return SwarUserIdentity.resolvedUniversalTypingAppearance(
          senderLevel = baseLevel,
          svipLevel = senderSvipLevel,
          cpLevel = cpLvl,
          levelConfigs = levelConfigs,
          cpLevelConfigs = cpLevelConfigs,
          equippedTypingLevel = baseEquippedTyping,
          equippedCpTypingLevel = cpChoice,
        )
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
      ) {
        if (hostPairInfo != null) {
          AdjacentCpSeatBridgeCanvas(
            info = hostPairInfo,
            startCenterFractionX = 0.34f,
            endCenterFractionX = 0.66f,
            customCollisionUrl = hostCollisionCfg?.seatCollisionUrl.orEmpty(),
            collisionStyle = hostCollisionStyle,
            modifier = Modifier.matchParentSize(),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          topSeats.forEach { topSeat ->
            val occUid = topSeat.occupantUid
            val occFrameUrl = if (occUid.isNotBlank()) {
              val occHp = if (occUid == currentUserId) {
                effectiveOwnHp
              } else {
                SwarUserIdentity.effectiveHpForProfile(userProfiles[occUid])
              }
              val occEquippedFrame = if (occUid == currentUserId) {
                ownEquippedFrameLevel
              } else {
                userProfiles[occUid]?.equippedFrameLevel ?: -1L
              }
              resolveCombinedFrameForUid(
                uid = occUid,
                baseLevel = SwarUserIdentity.levelForCoins(occHp).level,
                baseEquippedFrame = occEquippedFrame,
              )
            } else ""
            val occSvipLevel = if (occUid.isBlank()) {
              0
            } else if (occUid == currentUserId) {
              maxOf(ownSvipLevel, SvipSystem.statusForProfile(userProfiles[occUid]).activeLevel)
            } else {
              SvipSystem.statusForProfile(userProfiles[occUid]).activeLevel
            }
            val isCpPartnerSeated = SwarUserIdentity.findAcceptedCpForUser(occUid, acceptedCpLinks) != null
            HostSeatBadge(
              seat = topSeat,
              emptyLabel = if (topSeat.seatIndex == 0L) "होस्ट सीट 1" else "होस्ट सीट 2",
              localLevel = if (topSeat.occupantUid == currentUserId) micAudioLevel else 0f,
              frameUrl = occFrameUrl,
              activeEmoji = topSeat.occupantUid.takeIf { it.isNotBlank() }?.let { activeSeatReactions[it] },
              isCpLinked = isCpPartnerSeated,
              svipLevel = occSvipLevel,
              onClick = { openSeatOrProfileSheet(topSeat) },
            )
          }
        }
        if (hostPairInfo != null && topSeats.size >= 2) {
          AdjacentCpFloatingCrest(
            info = hostPairInfo,
            tag = "cp_adjacent_bridge_${topSeats[0].seatIndex}_${topSeats[1].seatIndex}",
            modifier = Modifier
              .align(Alignment.TopCenter)
              .padding(top = 2.dp),
          )
        }
      }

      // Multi-Seat Voice Grid (5 columns per row with smooth cross-seat CP Aura Animation when friends sit side-by-side)
      val seatRows = remember(guestSeats) { guestSeats.chunked(5) }
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        seatRows.forEach { rowSeats ->
          val adjacentPairs = remember(rowSeats, acceptedCpLinks) {
            buildList {
              for (col in 0 until (rowSeats.size - 1)) {
                val left = rowSeats[col]
                val right = rowSeats[col + 1]
                val rel = SwarUserIdentity.areAcceptedCpPartners(
                  left.occupantUid,
                  right.occupantUid,
                  acceptedCpLinks,
                )
                if (rel != null) {
                  add(Triple(col, rel, left.seatIndex to right.seatIndex))
                }
              }
            }
          }
          Box(modifier = Modifier.fillMaxWidth()) {
            adjacentPairs.forEach { (col, rel, _) ->
              val info = remember(rel.cpXp, rel.acceptedAtMs) {
                SwarUserIdentity.cpLevelInfoFor(rel.cpXp, rel.acceptedAtMs)
              }
              val leftUid = rowSeats.getOrNull(col)?.occupantUid.orEmpty()
              val rightUid = rowSeats.getOrNull(col + 1)?.occupantUid.orEmpty()
              val lChoice = if (leftUid == currentUserId) ownEquippedCpCollisionLevel else (userProfiles[leftUid]?.equippedCpCollisionLevel ?: -1L)
              val rChoice = if (rightUid == currentUserId) ownEquippedCpCollisionLevel else (userProfiles[rightUid]?.equippedCpCollisionLevel ?: -1L)
              val pairColChoice = when {
                lChoice > 0L -> lChoice
                rChoice > 0L -> rChoice
                lChoice == 0L && rChoice == 0L -> 0L
                else -> -1L
              }
              val pairCollisionCfg = remember(info.level, cpLevelConfigs, pairColChoice) {
                SwarUserIdentity.resolvedCpCollisionConfig(info.level, cpLevelConfigs, pairColChoice)
              }
              val pairCollisionStyle = pairCollisionCfg?.collisionStyle?.ifBlank {
                SwarUserIdentity.cpTierForLevel(info.level).defaultCollisionStyle
              } ?: SwarUserIdentity.cpTierForLevel(info.level).defaultCollisionStyle
              AdjacentCpSeatBridgeCanvas(
                info = info,
                startCenterFractionX = (col + 0.5f) / 5f,
                endCenterFractionX = (col + 1.5f) / 5f,
                customCollisionUrl = pairCollisionCfg?.seatCollisionUrl.orEmpty(),
                collisionStyle = pairCollisionStyle,
                modifier = Modifier.matchParentSize(),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.Top,
            ) {
              for (col in 0 until 5) {
                if (col < rowSeats.size) {
                  val seat = rowSeats[col]
                  val occUid = seat.occupantUid
                  val occFrameUrl = if (occUid.isNotBlank()) {
                    val occHp = if (occUid == currentUserId) {
                      effectiveOwnHp
                    } else {
                      SwarUserIdentity.effectiveHpForProfile(userProfiles[occUid])
                    }
                    val occEquippedFrame = if (occUid == currentUserId) {
                      ownEquippedFrameLevel
                    } else {
                      userProfiles[occUid]?.equippedFrameLevel ?: -1L
                    }
                    resolveCombinedFrameForUid(
                      uid = occUid,
                      baseLevel = SwarUserIdentity.levelForCoins(occHp).level,
                      baseEquippedFrame = occEquippedFrame,
                    )
                  } else ""
                  val occSvipLevel = if (occUid.isBlank()) {
                    0
                  } else if (occUid == currentUserId) {
                    maxOf(ownSvipLevel, SvipSystem.statusForProfile(userProfiles[occUid]).activeLevel)
                  } else {
                    SvipSystem.statusForProfile(userProfiles[occUid]).activeLevel
                  }
                  val isCpPartnerSeated = SwarUserIdentity.findAcceptedCpForUser(occUid, acceptedCpLinks) != null
                  Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter,
                  ) {
                    GuestSeatTile(
                      seat = seat,
                      localLevel = if (seat.occupantUid == currentUserId) micAudioLevel else 0f,
                      frameUrl = occFrameUrl,
                      activeEmoji = seat.occupantUid.takeIf { it.isNotBlank() }?.let { activeSeatReactions[it] },
                      isCpLinked = isCpPartnerSeated,
                      svipLevel = occSvipLevel,
                      onClick = { openSeatOrProfileSheet(seat) },
                    )
                  }
                } else {
                  Spacer(modifier = Modifier.weight(1f))
                }
              }
            }

            adjacentPairs.forEach { (col, rel, seatIndices) ->
              val info = remember(rel.cpXp, rel.acceptedAtMs) {
                SwarUserIdentity.cpLevelInfoFor(rel.cpXp, rel.acceptedAtMs)
              }
              val midFraction = (col + 1f) / 5f
              val horizontalBias = (midFraction * 2f - 1f).coerceIn(-0.9f, 0.9f)
              AdjacentCpFloatingCrest(
                info = info,
                tag = "cp_adjacent_bridge_${seatIndices.first}_${seatIndices.second}",
                modifier = Modifier
                  .align(androidx.compose.ui.BiasAlignment(horizontalBias, -0.95f)),
              )
            }
          }
        }
      }

      // Real-time Room Chat Stream + Rocket Widget positioned directly above Gift Box
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(172.dp)
          .padding(horizontal = 12.dp),
      ) {
        LazyColumn(
          state = listState,
          modifier = Modifier
            .fillMaxSize()
            .padding(end = 94.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          item(key = "welcome_banner") {
            Surface(
              color = Color(0x66000000),
              shape = RoundedCornerShape(14.dp),
            ) {
              Text(
                text = room.welcomeNotice,
                style = MaterialTheme.typography.bodySmall,
                color = SwarCyan,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              )
            }
          }
          items(visibleMessages, key = { it.id.ifBlank { "${it.senderUid}_${it.text.hashCode()}" } }) { msg ->
            if (msg.senderUid.isNotBlank() && msg.senderUid != currentUserId && msg.senderUid !in userProfiles) {
              LaunchedEffect(msg.senderUid) {
                onRequestUserProfile(msg.senderUid)
              }
            }
            val senderHp = if (msg.senderUid == currentUserId) {
              effectiveOwnHp
            } else {
              SwarUserIdentity.effectiveHpForProfile(userProfiles[msg.senderUid])
            }
            val senderLevel = SwarUserIdentity.levelForCoins(senderHp).level
            val senderEquippedTyping = if (msg.senderUid == currentUserId) {
              ownEquippedTypingLevel
            } else {
              userProfiles[msg.senderUid]?.equippedTypingLevel ?: -1L
            }
            val senderSvipLevel = if (msg.senderUid == currentUserId) {
              maxOf(ownSvipLevel, SvipSystem.statusForProfile(userProfiles[msg.senderUid]).activeLevel)
            } else {
              SvipSystem.statusForProfile(userProfiles[msg.senderUid]).activeLevel
            }
            val senderAppearance = if (msg.messageType == "text") {
              resolveCombinedTypingForUid(msg.senderUid, senderLevel, senderEquippedTyping, senderSvipLevel)
            } else {
              null
            }
            val resolvedEmojiThumbUrl = if (msg.messageType == "emoji") {
              resolveSeatEmojiReaction(msg = msg, emojiCatalog = emojiCatalog).imageUrl
            } else {
              ""
            }
            RoomMessageBubble(
              message = msg,
              typingBannerUrl = senderAppearance?.bannerUrl.orEmpty(),
              emojiImageUrl = resolvedEmojiThumbUrl,
              senderLevel = if (msg.messageType == "text") senderLevel else 0,
              svipLevel = senderSvipLevel,
              cpLevel = senderAppearance?.cpLevel ?: 0,
              onClick = if (msg.senderUid.isNotBlank()) {
                {
                  selectedProfileTarget = RoomProfileTarget(
                    uid = msg.senderUid,
                    displayName = msg.senderName,
                    avatarUrl = msg.senderAvatarUrl,
                    seat = seatedMembers.firstOrNull { it.occupantUid == msg.senderUid },
                  )
                }
              } else null,
            )
          }
        }

        val effectiveRoomRocketState = remember(roomRocketState, rocketClockNowMs) {
          SwarUserIdentity.effectiveRocketState(roomRocketState, rocketClockNowMs)
        }
        Column(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(bottom = 2.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          LuckyJackpotCompactWidget(
            onClick = { showLuckyGameSheet = true },
            syncedNowMs = rocketClockNowMs,
          )
          RoomRocketCompactWidget(
            rocketState = effectiveRoomRocketState,
            nowMs = rocketClockNowMs,
            onOpenDetails = { showRocketDetailsDialog = true },
          )
        }
      }

      // Quick reaction space handled by EmojiPanelSheet modal below

      // Live Text Message Composer (expands cleanly above bottom bar)
      val ownLevel = remember(effectiveOwnHp) { SwarUserIdentity.levelForCoins(effectiveOwnHp).level }
      val ownTypingAppearance = remember(
        ownLevel,
        ownSvipLevel,
        levelConfigs,
        ownEquippedTypingLevel,
        cpLevelConfigs,
        acceptedCpLinks,
        ownEquippedCpTypingLevel,
      ) {
        resolveCombinedTypingForUid(currentUserId, ownLevel, ownEquippedTypingLevel, ownSvipLevel)
      }
      AnimatedVisibility(visible = showComposer) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xD9120B26))
            .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (ownTypingAppearance.bannerUrl.isNotBlank()) {
            val previewBadgeTag = when {
              ownTypingAppearance.svipLevel > 0 -> "SVIP${ownTypingAppearance.svipLevel} • LV.$ownLevel"
              ownTypingAppearance.cpLevel > 0 -> "CP Lv.${ownTypingAppearance.cpLevel} • LV.$ownLevel"
              else -> "LV.$ownLevel"
            }
            TypingBannerChatBubble(
              senderName = currentUserName.ifBlank { "आप" },
              messageText = composerText.ifBlank { "${ownTypingAppearance.rankTitle} ✨" },
              badgeTag = previewBadgeTag,
              bannerUrl = ownTypingAppearance.bannerUrl,
              senderLevel = ownTypingAppearance.senderLevel,
              svipLevel = ownTypingAppearance.svipLevel,
              cpLevel = ownTypingAppearance.cpLevel,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("room_live_typing_preview"),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = composerText,
              onValueChange = { composerText = it.take(500) },
              placeholder = { Text("लाइव संदेश लिखें...", color = Color(0xFFA7A0C8)) },
              singleLine = true,
              colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = if (ownTypingAppearance.bannerUrl.isNotBlank()) SwarGold else SwarCyan,
                unfocusedBorderColor = if (ownTypingAppearance.bannerUrl.isNotBlank()) SwarGold.copy(alpha = 0.55f) else Color(0x55FFFFFF),
              ),
              shape = RoundedCornerShape(24.dp),
              modifier = Modifier
                .weight(1f)
                .testTag("room_chat_input"),
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
              onClick = {
                if (composerText.isNotBlank()) {
                  onSendMessage(composerText, "text")
                  composerText = ""
                  showComposer = false
                }
              },
              modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (ownTypingAppearance.bannerUrl.isNotBlank()) SwarGold else SwarCyan)
                .testTag("room_chat_send_button"),
            ) {
              Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = "भेजें",
                tint = Color(0xFF051824),
              )
            }
            IconButton(onClick = { showComposer = false }) {
              Icon(Icons.Filled.Close, contentDescription = "बंद करें", tint = Color.White)
            }
          }
        }
      }

      // Bottom Room Action Bar (matching Screenshot 1)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          onClick = { showComposer = true },
          color = Color(0x66000000),
          shape = RoundedCornerShape(22.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("say_hello_bar"),
        ) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
          ) {
            Text(
              text = stringResource(id = R.string.say_hello_hint),
              color = Color(0xFFD5CEF0),
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }

        // DM Host shortcut
        RoomRoundActionButton(
          icon = Icons.Filled.MailOutline,
          description = "निजी संदेश",
          tint = Color.White,
          containerColor = Color(0x66000000),
          onClick = {
            if (room.ownerId != currentUserId) {
              onStartDirectChat(room.ownerId, room.ownerName, room.ownerAvatarUrl)
            } else {
              onShowToast("सीट पर किसी सदस्य पर टैप करके उन्हें निजी संदेश भेजें।")
            }
          },
        )

        // Speaker / Bluetooth / Headset Toggle (never falls back to calling earpiece!)
        val speakerIcon = when {
          !isSpeakerOn -> Icons.AutoMirrored.Filled.VolumeOff
          isBluetoothAudioRoute -> Icons.Filled.BluetoothAudio
          isWiredHeadsetAudioRoute -> Icons.Filled.Headset
          else -> Icons.AutoMirrored.Filled.VolumeUp
        }
        val speakerDesc = when {
          !isSpeakerOn -> "रूम आवाज़ चालू करें"
          isBluetoothAudioRoute -> "ब्लूटूथ ऑडियो सक्रिय — म्यूट करें"
          isWiredHeadsetAudioRoute -> "हेडसेट ऑडियो सक्रिय — म्यूट करें"
          else -> "रूम आवाज़ म्यूट करें"
        }
        RoomRoundActionButton(
          icon = speakerIcon,
          description = speakerDesc,
          tint = if (isSpeakerOn) SwarCyan else SwarCoral,
          containerColor = Color(0x66000000),
          modifier = Modifier.testTag("room_speaker_toggle"),
          onClick = {
            requestBluetoothIfNeeded()
            onToggleSpeaker()
          },
        )

        // Live Mic Mute / Unmute Toggle
        RoomRoundActionButton(
          icon = if (isMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
          description = if (isMicMuted) "माइक चालू करें" else "माइक बंद करें",
          tint = if (isMicMuted) Color.White else Color(0xFF041A24),
          containerColor = if (isMicMuted) Color(0x66000000) else SwarMint,
          modifier = Modifier.testTag("room_mic_toggle"),
          onClick = {
            onToggleMic(hasAudioPermission.value) {
              audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
          },
        )

        // Emoji Panel Trigger
        RoomRoundActionButton(
          icon = Icons.Filled.EmojiEmotions,
          description = "इमोजी पैनल",
          tint = SwarGold,
          containerColor = Color(0x66000000),
          modifier = Modifier.testTag("open_emoji_panel_button"),
          onClick = { showEmojiPanel = true },
        )

        // Gift Panel Trigger
        RoomRoundActionButton(
          icon = Icons.Filled.CardGiftcard,
          description = "गिफ्ट पैनल",
          tint = Color.White,
          containerColor = Brush.linearGradient(listOf(SwarCoral, SwarViolet)),
          modifier = Modifier.testTag("open_gift_panel_button"),
          onClick = { showGiftPanel = true },
        )
      }
    }

    // Built-in Live Floating Royal Entry Patti Overlay for ALL Room Joins (SVIP 1-5, CP 1-20, Level 1-120)
    val floatingJoin = activeFloatingJoinEntry
    val hasFullScreenRoomOverlay = activeFullScreenGift != null && activeFullScreenGift.roomId == room.id
    AnimatedVisibility(
      visible = floatingJoin != null && !hasFullScreenRoomOverlay,
      enter = slideInHorizontally(
        initialOffsetX = { it },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
      ) + fadeIn(tween(260)),
      exit = slideOutHorizontally(
        targetOffsetX = { -it },
        animationSpec = tween(320),
      ) + fadeOut(tween(240)),
      modifier = Modifier
        .align(Alignment.TopCenter)
        .statusBarsPadding()
        .padding(top = 60.dp, start = 10.dp, end = 10.dp)
        .zIndex(8f),
    ) {
      val joinEvt = floatingJoin
      if (joinEvt != null) {
        val joinProfile = userProfiles[joinEvt.senderUid]
        val isSelfJoin = joinEvt.senderUid == currentUserId
        val joinLevel = when {
          isSelfJoin -> SwarUserIdentity.levelForCoins(effectiveOwnHp).level
          joinProfile != null -> SwarUserIdentity.levelForProfile(joinProfile).level
          else -> 1
        }
        val joinSvip = when {
          isSelfJoin -> maxOf(ownSvipLevel, SvipSystem.statusForProfile(joinProfile).activeLevel)
          else -> SvipSystem.statusForProfile(joinProfile).activeLevel
        }
        val joinCpRel = SwarUserIdentity.findAcceptedCpForUser(joinEvt.senderUid, acceptedCpLinks)
        val joinCpLvl = joinCpRel?.let { SwarUserIdentity.cpLevelInfoFor(it.cpXp, it.acceptedAtMs).level } ?: 0
        val joinPartnerName = joinCpRel?.let { rel ->
          val partnerUid = rel.memberUids.firstOrNull { it != joinEvt.senderUid }.orEmpty()
          rel.memberNames[partnerUid] ?: userProfiles[partnerUid]?.displayName.orEmpty()
        }.orEmpty()
        val joinCpEntryChoice = if (isSelfJoin) ownEquippedCpEntryVideoLevel else (joinProfile?.equippedCpEntryVideoLevel ?: -1L)
        val joinRegEntryChoice = if (isSelfJoin) ownEquippedEntryVideoLevel else (joinProfile?.equippedEntryVideoLevel ?: -1L)
        val joinEntryEnabled = SwarUserIdentity.isUniversalEntryPattiEnabled(
          equippedEntryVideoLevel = joinRegEntryChoice,
          cpLevel = joinCpLvl,
          equippedCpEntryVideoLevel = joinCpEntryChoice,
        )
        if (joinEntryEnabled) {
          val joinAppearance = SwarUserIdentity.resolvedUniversalEntryAppearance(
            senderLevel = joinLevel,
            svipLevel = joinSvip,
            cpLevel = joinCpLvl,
            partnerName = joinPartnerName,
            equippedEntryVideoLevel = joinRegEntryChoice,
            equippedCpEntryVideoLevel = joinCpEntryChoice,
            hasCustomCpVideo = joinCpLvl > 0 && cpLevelConfigs[joinCpLvl]?.entryVideoUrl?.isNotBlank() == true,
          )
          val joinFrameUrl = SwarUserIdentity.resolvedCombinedFrameUrl(
            baseLevel = joinLevel,
            levelConfigs = levelConfigs,
            equippedFrameLevel = if (isSelfJoin) ownEquippedFrameLevel else (joinProfile?.equippedFrameLevel ?: -1L),
            cpLevel = joinCpLvl,
            cpLevelConfigs = cpLevelConfigs,
            equippedCpFrameLevel = if (isSelfJoin) ownEquippedCpFrameLevel else (joinProfile?.equippedCpFrameLevel ?: -1L),
            awardedRocketFrames = if (isSelfJoin) ownAwardedRocketFrames else (joinProfile?.awardedRocketFrames ?: emptyMap()),
            equippedRocketFrameLevel = if (isSelfJoin) ownEquippedRocketFrameLevel else (joinProfile?.equippedRocketFrameLevel ?: 0L),
            svipLevel = joinSvip,
            svipConfigs = svipConfigs,
          )
          RoyalGoldenEntryBanner(
            senderName = joinEvt.senderName,
            senderAvatarUrl = joinProfile?.avatarUrl?.ifBlank { joinEvt.senderAvatarUrl } ?: joinEvt.senderAvatarUrl,
            entryLevel = joinAppearance.displayLevel,
            frameUrl = joinFrameUrl,
            compact = true,
            entryCategory = joinAppearance.category,
            svipLevel = joinAppearance.svipLevel,
            cpLevel = joinAppearance.cpLevel,
            userBaseLevel = joinAppearance.userBaseLevel,
            partnerName = joinAppearance.partnerName,
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 500.dp)
              .testTag("room_floating_entry_banner"),
          )
        }
      }
    }

    // Full-Screen Gift Playback Overlay (strictly scoped to the active room only)
    if (activeFullScreenGift != null && activeFullScreenGift.roomId == room.id) {
      val isEntryClip = SwarUserIdentity.isEntryGiftId(activeFullScreenGift.giftId)
      LaunchedEffect(activeFullScreenGift.id, activeFullScreenGift.senderUid, isEntryClip) {
        if (isEntryClip &&
          activeFullScreenGift.senderUid.isNotBlank() &&
          activeFullScreenGift.senderUid != currentUserId &&
          activeFullScreenGift.senderUid !in userProfiles
        ) {
          onRequestUserProfile(activeFullScreenGift.senderUid)
        }
      }
      val entrySenderProfile = if (isEntryClip) userProfiles[activeFullScreenGift.senderUid] else null
      val parsedGiftEntry = if (isEntryClip) SwarUserIdentity.parseEntryFromGiftId(activeFullScreenGift.giftId) else null
      val entrySenderLevel = if (isEntryClip) {
        when {
          activeFullScreenGift.senderUid == currentUserId -> SwarUserIdentity.levelForCoins(effectiveOwnHp).level
          entrySenderProfile != null -> SwarUserIdentity.levelForProfile(entrySenderProfile).level
          parsedGiftEntry?.first == EntryPattiCategory.LEVEL -> parsedGiftEntry.second
          else -> 1
        }
      } else {
        null
      }
      val entryCpRel = if (isEntryClip) {
        SwarUserIdentity.findAcceptedCpForUser(activeFullScreenGift.senderUid, acceptedCpLinks)
      } else null
      val entryCpLvl = entryCpRel?.let { SwarUserIdentity.cpLevelInfoFor(it.cpXp, it.acceptedAtMs).level } ?: 0
      val entryPartnerName = entryCpRel?.let { rel ->
        val pUid = rel.memberUids.firstOrNull { it != activeFullScreenGift.senderUid }.orEmpty()
        rel.memberNames[pUid] ?: userProfiles[pUid]?.displayName.orEmpty()
      }.orEmpty()
      val entrySvipLvl = if (isEntryClip) {
        if (activeFullScreenGift.senderUid == currentUserId) {
          maxOf(ownSvipLevel, SvipSystem.statusForProfile(entrySenderProfile).activeLevel)
        } else {
          SvipSystem.statusForProfile(entrySenderProfile).activeLevel
        }
      } else 0
      val resolvedEntryAppearance = if (isEntryClip) {
        val baseAppearance = SwarUserIdentity.resolvedUniversalEntryAppearance(
          senderLevel = entrySenderLevel ?: 1,
          svipLevel = maxOf(
            entrySvipLvl,
            if (parsedGiftEntry?.first == EntryPattiCategory.SVIP) parsedGiftEntry.second else 0,
          ),
          cpLevel = maxOf(
            entryCpLvl,
            if (parsedGiftEntry?.first == EntryPattiCategory.CP) parsedGiftEntry.second else 0,
          ),
          partnerName = entryPartnerName,
          equippedEntryVideoLevel = if (activeFullScreenGift.senderUid == currentUserId) {
            ownEquippedEntryVideoLevel
          } else {
            entrySenderProfile?.equippedEntryVideoLevel ?: -1L
          },
          equippedCpEntryVideoLevel = if (activeFullScreenGift.senderUid == currentUserId) {
            ownEquippedCpEntryVideoLevel
          } else {
            entrySenderProfile?.equippedCpEntryVideoLevel ?: -1L
          },
          hasCustomCpVideo = parsedGiftEntry?.first == EntryPattiCategory.CP,
        )
        when (parsedGiftEntry?.first) {
          EntryPattiCategory.SVIP -> baseAppearance.copy(
            category = EntryPattiCategory.SVIP,
            displayLevel = maxOf(baseAppearance.svipLevel, parsedGiftEntry.second).coerceIn(1, SvipSystem.MAX_SVIP_LEVEL),
            svipLevel = maxOf(baseAppearance.svipLevel, parsedGiftEntry.second).coerceIn(1, SvipSystem.MAX_SVIP_LEVEL),
          )
          EntryPattiCategory.CP -> baseAppearance.copy(
            category = EntryPattiCategory.CP,
            displayLevel = maxOf(baseAppearance.cpLevel, parsedGiftEntry.second).coerceIn(1, SwarUserIdentity.MAX_CP_LEVEL),
            cpLevel = maxOf(baseAppearance.cpLevel, parsedGiftEntry.second).coerceIn(1, SwarUserIdentity.MAX_CP_LEVEL),
          )
          else -> baseAppearance
        }
      } else null
      val entrySenderFrame = if (isEntryClip) {
        val senderRocketFrames = if (activeFullScreenGift.senderUid == currentUserId) {
          ownAwardedRocketFrames
        } else {
          entrySenderProfile?.awardedRocketFrames ?: emptyMap()
        }
        val senderRocketChoice = if (activeFullScreenGift.senderUid == currentUserId) {
          ownEquippedRocketFrameLevel
        } else {
          entrySenderProfile?.equippedRocketFrameLevel ?: 0L
        }
        val senderCpChoice = if (activeFullScreenGift.senderUid == currentUserId) {
          ownEquippedCpFrameLevel
        } else {
          entrySenderProfile?.equippedCpFrameLevel ?: -1L
        }
        SwarUserIdentity.resolvedCombinedFrameUrl(
          baseLevel = entrySenderLevel ?: 1,
          levelConfigs = levelConfigs,
          equippedFrameLevel = if (activeFullScreenGift.senderUid == currentUserId) {
            ownEquippedFrameLevel
          } else {
            entrySenderProfile?.equippedFrameLevel ?: -1L
          },
          cpLevel = entryCpLvl,
          cpLevelConfigs = cpLevelConfigs,
          equippedCpFrameLevel = senderCpChoice,
          awardedRocketFrames = senderRocketFrames,
          equippedRocketFrameLevel = senderRocketChoice,
          svipLevel = entrySvipLvl,
          svipConfigs = svipConfigs,
        )
      } else {
        ""
      }
      FullScreenGiftOverlay(
        event = activeFullScreenGift,
        onDismiss = onDismissFullScreenGift,
        onPlaybackMessage = onShowToast,
        isAudioMuted = if (isEntryClip) isEntryVideoMuted else false,
        onToggleAudioMute = if (isEntryClip) onToggleEntryVideoMuted else null,
        senderFrameUrl = entrySenderFrame,
        senderExactLevel = entrySenderLevel,
        entryAppearance = resolvedEntryAppearance,
      )
    }

    // Full-Screen Rocket Launch & Blast Overlay (#1 Rank DP rides on rocket -> Blast -> Top-3 Rewards)
    if (activeRocketLaunch != null && activeRocketLaunch.roomId == room.id) {
      FullScreenRocketLaunchOverlay(
        event = activeRocketLaunch,
        onDismiss = onDismissRocketLaunch,
      )
    }
  }
  } // End ModalNavigationDrawer

  if (showRocketDetailsDialog) {
    RocketDetailsDialog(
      rocketState = SwarUserIdentity.effectiveRocketState(roomRocketState, rocketClockNowMs),
      rocketTierConfigs = rocketTierConfigs,
      isAdminUser = isAdminUser,
      isUploadingMedia = isUploadingMedia,
      onSaveRocketTierConfig = onSaveRocketTierConfig,
      nowMs = rocketClockNowMs,
      onDismiss = { showRocketDetailsDialog = false },
    )
  }

  if (showLuckyGameSheet) {
    LuckyJackpotGameSheet(
      userCoins = userCoins,
      onApplyCoinDelta = onApplyGameCoinDelta,
      onShowToast = onShowToast,
      onDismiss = { showLuckyGameSheet = false },
      syncedNowMs = rocketClockNowMs,
    )
  }

  // Profile Card Sheet (Own DP/Seat OR Other User's DP/Seat/Listener/Chat)
  val profileTarget = selectedProfileTarget
  if (profileTarget != null) {
    LaunchedEffect(profileTarget.uid) {
      if (profileTarget.uid.isNotBlank() && profileTarget.uid != currentUserId) {
        onRequestUserProfile(profileTarget.uid)
      }
    }
    val liveSeat = profileTarget.seat?.let { s ->
      seats.firstOrNull { it.seatIndex == s.seatIndex && it.occupantUid == profileTarget.uid }
        ?: seatedMembers.firstOrNull { it.occupantUid == profileTarget.uid }
    } ?: seatedMembers.firstOrNull { it.occupantUid == profileTarget.uid }
    val isSelf = profileTarget.uid == currentUserId
    val remoteProfile = userProfiles[profileTarget.uid]
    val resolvedName = when {
      isSelf -> currentUserName.ifBlank { profileTarget.displayName.ifBlank { "आप" } }
      else -> remoteProfile?.displayName?.ifBlank { profileTarget.displayName }
        ?: profileTarget.displayName.ifBlank { "सदस्य" }
    }
    val resolvedAvatar = when {
      isSelf -> currentUserAvatar.ifBlank { profileTarget.avatarUrl }
      else -> remoteProfile?.avatarUrl?.ifBlank { profileTarget.avatarUrl } ?: profileTarget.avatarUrl
    }
    val resolvedClub = remoteProfile?.clubTag?.ifBlank { "" }.orEmpty()
    val numericId = remember(profileTarget.uid, isSelf, currentUserEmail) {
      if (isSelf) {
        SwarUserIdentity.numericIdForAccount(profileTarget.uid, currentUserEmail)
      } else {
        SwarUserIdentity.numericIdForUid(profileTarget.uid)
      }
    }
    val levelInfo = remember(isSelf, effectiveOwnHp, remoteProfile?.coins, remoteProfile?.hp) {
      if (isSelf) SwarUserIdentity.levelForCoins(effectiveOwnHp)
      else SwarUserIdentity.levelForProfile(remoteProfile)
    }
    val isBlocked = profileTarget.uid in blockedUserIds
    val memberSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
      onDismissRequest = { selectedProfileTarget = null },
      sheetState = memberSheetState,
      containerColor = Color(0xFF170E2E),
      contentColor = Color.White,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val sheetEquippedFrame = if (isSelf) ownEquippedFrameLevel else (remoteProfile?.equippedFrameLevel ?: -1L)
        val sheetCpRel = remember(profileTarget.uid, acceptedCpLinks) {
          SwarUserIdentity.findAcceptedCpForUser(profileTarget.uid, acceptedCpLinks)
        }
        val sheetCpLevel = remember(sheetCpRel?.cpXp, sheetCpRel?.acceptedAtMs) {
          sheetCpRel?.let { SwarUserIdentity.cpLevelInfoFor(it.cpXp, it.acceptedAtMs).level } ?: 0
        }
        val sheetCpFrameChoice = if (isSelf) ownEquippedCpFrameLevel else (remoteProfile?.equippedCpFrameLevel ?: -1L)
        val sheetRocketFrames = if (isSelf) ownAwardedRocketFrames else (remoteProfile?.awardedRocketFrames ?: emptyMap())
        val sheetRocketFrameChoice = if (isSelf) ownEquippedRocketFrameLevel else (remoteProfile?.equippedRocketFrameLevel ?: 0L)
        val targetSvipLevel = if (isSelf) {
          maxOf(ownSvipLevel, SvipSystem.statusForProfile(remoteProfile).activeLevel)
        } else {
          SvipSystem.statusForProfile(remoteProfile).activeLevel
        }
        val activeFrameUrl = remember(
          levelInfo.level,
          levelConfigs,
          sheetEquippedFrame,
          sheetCpLevel,
          cpLevelConfigs,
          sheetCpFrameChoice,
          sheetRocketFrames,
          sheetRocketFrameChoice,
          targetSvipLevel,
          svipConfigs,
        ) {
          SwarUserIdentity.resolvedCombinedFrameUrl(
            baseLevel = levelInfo.level,
            levelConfigs = levelConfigs,
            equippedFrameLevel = sheetEquippedFrame,
            cpLevel = sheetCpLevel,
            cpLevelConfigs = cpLevelConfigs,
            equippedCpFrameLevel = sheetCpFrameChoice,
            awardedRocketFrames = sheetRocketFrames,
            equippedRocketFrameLevel = sheetRocketFrameChoice,
            svipLevel = targetSvipLevel,
            svipConfigs = svipConfigs,
          )
        }
        // 1. Top Circular DP with Animated Level Frame
        FramedUserAvatar(
          url = resolvedAvatar,
          name = resolvedName,
          avatarSize = 82.dp,
          frameUrl = activeFrameUrl,
          borderColor = if (isSelf || activeFrameUrl.isNotBlank()) SwarGold else SwarCyan,
          borderWidth = 2.5.dp,
        )

        // 2. Below DP: Name (+ SVIP + Role + Club Tag)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = if (isSelf) "$resolvedName (आप)" else resolvedName,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (targetSvipLevel > 0) {
            SvipBadgePill(
              svipLevel = targetSvipLevel,
              badgeUrl = SwarUserIdentity.resolvedSvipBadgeUrl(targetSvipLevel, svipConfigs),
            )
          }
          if (profileTarget.uid == room.ownerId || profileTarget.uid in room.managerUids) {
            val roleLabel = if (profileTarget.uid == room.ownerId) "होस्ट" else "मैनेजर"
            Surface(
              color = if (profileTarget.uid == room.ownerId) SwarGold.copy(alpha = 0.28f) else SwarCyan.copy(alpha = 0.28f),
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = roleLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (profileTarget.uid == room.ownerId) SwarGold else SwarCyan,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
          if (resolvedClub.isNotBlank()) {
            Surface(
              color = SwarViolet.copy(alpha = 0.55f),
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = resolvedClub,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }

        // 3. Below Name: Unique 10-Digit ID + Copy Icon
        Surface(
          color = Color(0x28FFFFFF),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.border(1.dp, SwarCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
        ) {
          Row(
            modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "ID: $numericId",
              style = MaterialTheme.typography.labelLarge,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.testTag("sheet_user_numeric_id"),
            )
            IconButton(
              onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("SwarRoom ID", numericId))
                onShowToast("ID कॉपी हो गई: $numericId")
              },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("sheet_copy_id_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "ID कॉपी करें",
                tint = SwarCyan,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        var showSheetLevelCards by remember(profileTarget.uid) { mutableStateOf(false) }

        // 4. Below ID: Royal Side-by-Side Level Card (Left) + Unlocked Achievement Badges / ब्याज Showcase (Right)
        val sheetTier = remember(levelInfo.level) { SwarUserIdentity.tierForLevel(levelInfo.level) }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            onClick = { showSheetLevelCards = true },
            color = levelInfo.badgeColor.copy(alpha = 0.16f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .weight(0.95f)
              .border(1.dp, levelInfo.badgeColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
              .testTag("sheet_level_card"),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
              verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              OrnateWingedLevelCrest(
                tier = sheetTier,
                displayText = "LV.${levelInfo.level}",
                badgeWidth = 92.dp,
                badgeHeight = 32.dp,
                isCompact = true,
              )
              Text(
                text = "Lv.${levelInfo.level} • ${levelInfo.title}",
                style = MaterialTheme.typography.labelMedium,
                color = levelInfo.badgeColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("sheet_user_level_badge"),
              )
              LinearProgressIndicator(
                progress = { levelInfo.progress },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(5.dp)
                  .clip(RoundedCornerShape(4.dp)),
                color = levelInfo.badgeColor,
                trackColor = Color(0x33FFFFFF),
              )
              Text(
                text = "वर्तमान: ${SwarUserIdentity.formatIndianNumber(levelInfo.currentHp)} HP",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFE6E0FF),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (levelInfo.level >= 120) {
                  "सर्वोच्च LV.120 पूर्ण"
                } else {
                  "अगले LV.${levelInfo.level + 1}: ${SwarUserIdentity.formatIndianNumber(levelInfo.nextLevelRemainingCoins)} HP बाकी"
                },
                style = MaterialTheme.typography.labelSmall,
                color = SwarCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (liveSeat != null) {
                  when (liveSeat.seatIndex) {
                    0L -> "होस्ट सीट 1"
                    1L -> "होस्ट सीट 2"
                    else -> "सीट #${liveSeat.seatIndex - 1L}"
                  }
                } else {
                  "लिसनर • 13 कार्ड्स ›"
                },
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD0C9EC),
                maxLines = 1,
              )
            }
          }

          ProfileSideBadgesShowcaseCard(
            userLevel = levelInfo.level,
            levelConfigs = levelConfigs,
            onOpenAllCards = { showSheetLevelCards = true },
            modifier = Modifier.weight(1.05f),
          )
        }

        var showSheetCpLevelCards by remember(profileTarget.uid) { mutableStateOf(false) }
        val targetCpRel = remember(profileTarget.uid, acceptedCpLinks) {
          SwarUserIdentity.findAcceptedCpForUser(profileTarget.uid, acceptedCpLinks)
        }
        val ownCpRel = remember(currentUserId, acceptedCpLinks) {
          SwarUserIdentity.findAcceptedCpForUser(currentUserId, acceptedCpLinks)
        }
        if (targetCpRel != null) {
          JointCpProfileCard(
            cp = targetCpRel,
            focusUid = profileTarget.uid,
            darkSurface = true,
            modifier = Modifier.testTag("sheet_joint_cp_card"),
            onPartnerClick = { pUid, pName, pAvatar ->
              if (pUid.isNotBlank() && pUid != profileTarget.uid) {
                if (pUid != currentUserId) onRequestUserProfile(pUid)
                selectedProfileTarget = RoomProfileTarget(
                  uid = pUid,
                  displayName = pName,
                  avatarUrl = pAvatar,
                  seat = seatedMembers.firstOrNull { it.occupantUid == pUid },
                )
              }
            },
          )
          OutlinedButton(
            onClick = { showSheetCpLevelCards = true },
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("sheet_open_cp_cards_button"),
          ) {
            Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color(0xFFFF4081), modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("CP 20 लेवल कार्ड्स व दिल-टकराव देखें", color = Color(0xFFFFD1E3), fontWeight = FontWeight.Bold)
          }
        } else if (!isSelf && ownCpRel == null) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "CP रिश्ता चुनें:",
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFFFFD1E3),
              fontWeight = FontWeight.SemiBold,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  onSendCpRequestById(numericId, "दोस्त")
                  selectedProfileTarget = null
                },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("sheet_send_cp_friend_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.PersonAdd,
                  contentDescription = "दोस्त बनाएं",
                  tint = SwarCyan,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("दोस्त बनाएं", color = SwarCyan, fontWeight = FontWeight.Bold, maxLines = 1)
              }
              OutlinedButton(
                onClick = {
                  onSendCpRequestById(numericId, "गर्लफ्रेंड")
                  selectedProfileTarget = null
                },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("sheet_send_cp_girlfriend_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Favorite,
                  contentDescription = "गर्लफ्रेंड बनाएं",
                  tint = Color(0xFFFF4081),
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("गर्लफ्रेंड", color = Color(0xFFFFB2CE), fontWeight = FontWeight.Bold, maxLines = 1)
              }
            }
          }
        }
        if (showSheetCpLevelCards) {
          CpLevelCardsShowcaseDialog(
            currentUserId = profileTarget.uid,
            activeCpLink = targetCpRel ?: ownCpRel,
            cpLevelConfigs = cpLevelConfigs,
            isAdminUser = isAdminUser,
            isUploadingMedia = isUploadingMedia,
            sampleAvatarUrl = resolvedAvatar,
            sampleDisplayName = resolvedName,
            equippedCpFrameLevel = if (isSelf) ownEquippedCpFrameLevel else (remoteProfile?.equippedCpFrameLevel ?: -1L),
            equippedCpTypingLevel = if (isSelf) ownEquippedCpTypingLevel else (remoteProfile?.equippedCpTypingLevel ?: -1L),
            equippedCpEntryVideoLevel = if (isSelf) ownEquippedCpEntryVideoLevel else (remoteProfile?.equippedCpEntryVideoLevel ?: -1L),
            equippedCpCollisionLevel = if (isSelf) ownEquippedCpCollisionLevel else (remoteProfile?.equippedCpCollisionLevel ?: -1L),
            onEquipCpCosmetic = if (isSelf) onEquipCpCosmetic else { _, _, _, _ -> },
            onSaveCpTierConfig = onSaveCpTierConfig,
            isEntryVideoMuted = isEntryVideoMuted,
            onToggleEntryVideoMuted = onToggleEntryVideoMuted,
            onDismiss = { showSheetCpLevelCards = false },
          )
        }

        if (showSheetLevelCards) {
          val sheetCoins = if (isSelf) effectiveOwnHp else SwarUserIdentity.effectiveHpForProfile(remoteProfile)
          LevelCardsShowcaseDialog(
            levelInfo = levelInfo,
            coins = sheetCoins,
            onDismiss = { showSheetLevelCards = false },
            levelConfigs = levelConfigs,
            claimedTiers = if (isSelf) claimedLevelTiers else emptySet(),
            isAdminUser = isAdminUser,
            isUploadingMedia = isUploadingMedia,
            sampleAvatarUrl = resolvedAvatar,
            sampleDisplayName = resolvedName,
            onSaveTierConfig = onSaveLevelTierConfig,
            onClaimTierReward = onClaimLevelTierReward,
            equippedFrameLevel = if (isSelf) ownEquippedFrameLevel else (remoteProfile?.equippedFrameLevel ?: -1L),
            equippedTypingLevel = if (isSelf) ownEquippedTypingLevel else (remoteProfile?.equippedTypingLevel ?: -1L),
            equippedEntryVideoLevel = if (isSelf) ownEquippedEntryVideoLevel else (remoteProfile?.equippedEntryVideoLevel ?: -1L),
            onEquipCosmetic = if (isSelf) onEquipCosmetic else { _, _, _ -> },
            isEntryVideoMuted = isEntryVideoMuted,
            onToggleEntryVideoMuted = onToggleEntryVideoMuted,
          )
        }

        var showSheetMedalsDialog by remember(profileTarget.uid) { mutableStateOf(false) }
        val targetReceivedGifts = remember(profileTarget.uid, isSelf, myReceivedGifts, userReceivedGiftsMap) {
          if (isSelf) myReceivedGifts else userReceivedGiftsMap[profileTarget.uid].orEmpty()
        }
        val targetReceivedTotalQty = remember(targetReceivedGifts) {
          targetReceivedGifts.sumOf { it.quantity.coerceAtLeast(1L) }
        }
        OutlinedButton(
          onClick = { showSheetMedalsDialog = true },
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("sheet_open_medals_button"),
        ) {
          Icon(Icons.Filled.MilitaryTech, contentDescription = null, tint = SwarGold, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (targetReceivedTotalQty > 0L) {
              "पदक • प्राप्त गिफ्ट (${SwarUserIdentity.formatIndianNumber(targetReceivedTotalQty)})"
            } else {
              "पदक • प्राप्त गिफ्ट देखें"
            },
            color = SwarGold,
            fontWeight = FontWeight.Bold,
          )
        }
        if (showSheetMedalsDialog) {
          ReceivedGiftsMedalDialog(
            recipientName = resolvedName,
            receivedGifts = targetReceivedGifts,
            giftCatalog = giftCatalog,
            onDismiss = { showSheetMedalsDialog = false },
          )
        }

        HorizontalDivider(color = Color(0x28FFFFFF))

        // 5. Bottom Controls
        if (isSelf) {
          // Own Profile Bottom Controls: Sit / Leave Seat + Lock/Unlock Seat + Mic Mute
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (liveSeat != null) {
              OutlinedButton(
                onClick = {
                  onLeaveSeat()
                  selectedProfileTarget = null
                },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("own_profile_leave_seat"),
              ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = SwarCoral)
                Spacer(modifier = Modifier.width(6.dp))
                Text("सीट से उठें", color = Color.White, maxLines = 1)
              }
            } else {
              Button(
                onClick = {
                  onSitOnAvailableSeat(hasAudioPermission.value) {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                  }
                  selectedProfileTarget = null
                },
                colors = ButtonDefaults.buttonColors(containerColor = SwarCyan, contentColor = Color(0xFF041A24)),
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("own_profile_sit_seat"),
              ) {
                Icon(Icons.Filled.EventSeat, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("सीट पर बैठें", fontWeight = FontWeight.Bold, maxLines = 1)
              }
            }

            if (isModerator) {
              val seatToToggleLock = liveSeat ?: topSeats.firstOrNull()
              if (seatToToggleLock != null) {
                OutlinedButton(
                  onClick = {
                    onToggleSeatLock(seatToToggleLock)
                    selectedProfileTarget = null
                  },
                  modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("own_profile_lock_seat"),
                ) {
                  Icon(
                    imageVector = if (seatToToggleLock.isLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                    contentDescription = null,
                    tint = SwarGold,
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = if (seatToToggleLock.isLocked) "अनलॉक करें" else "सीट लॉक करें",
                    color = Color.White,
                    maxLines = 1,
                  )
                }
              }
            }
          }

          if (liveSeat != null) {
            Button(
              onClick = {
                onToggleMic(hasAudioPermission.value) {
                  audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
                selectedProfileTarget = null
              },
              colors = ButtonDefaults.buttonColors(
                containerColor = if (isMicMuted) SwarMint else SwarViolet,
                contentColor = if (isMicMuted) Color(0xFF041A24) else Color.White,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("own_profile_mic_toggle"),
            ) {
              Icon(
                imageVector = if (isMicMuted) Icons.Filled.Mic else Icons.Filled.MicOff,
                contentDescription = null,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(if (isMicMuted) "माइक अनम्यूट करें" else "माइक म्यूट करें", fontWeight = FontWeight.Bold)
            }
          }
        } else {
          // Other User Bottom Controls: Follow + Host & Managers Kick/Mute/Lock (never Owner or Super Admin)
          val isFollowingTarget = profileTarget.uid in followedUserIds
          if (isFollowingTarget) {
            OutlinedButton(
              onClick = { onToggleFollowUser(profileTarget.uid, resolvedName, resolvedAvatar) },
              border = BorderStroke(1.2.dp, SwarCyan),
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("other_profile_follow_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "फॉलो किया गया",
                tint = SwarCyan,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("फॉलो किया गया", color = SwarCyan, fontWeight = FontWeight.Bold)
            }
          } else {
            Button(
              onClick = { onToggleFollowUser(profileTarget.uid, resolvedName, resolvedAvatar) },
              colors = ButtonDefaults.buttonColors(
                containerColor = SwarCyan,
                contentColor = Color(0xFF041A24),
              ),
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("other_profile_follow_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.PersonAdd,
                contentDescription = "फॉलो करें",
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("फॉलो करें", fontWeight = FontWeight.Bold)
            }
          }
          val canModerateTarget = isModerator &&
            profileTarget.uid != room.ownerId &&
            profileTarget.uid != currentUserId &&
            profileTarget.uid !in protectedAdminUids
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (canModerateTarget) {
              Button(
                onClick = {
                  onKickRoomMember(profileTarget.uid, resolvedName, resolvedAvatar)
                  selectedProfileTarget = null
                },
                colors = ButtonDefaults.buttonColors(containerColor = SwarCoral, contentColor = Color.White),
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("other_profile_kick_button"),
              ) {
                Icon(Icons.Filled.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("किक आउट", fontWeight = FontWeight.Bold, maxLines = 1)
              }
            }

            OutlinedButton(
              onClick = {
                if (isBlocked) {
                  onUnblockUser(profileTarget.uid, resolvedName)
                } else {
                  onBlockUser(profileTarget.uid, resolvedName)
                }
                selectedProfileTarget = null
              },
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("other_profile_block_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Block,
                contentDescription = null,
                tint = if (isBlocked) SwarMint else SwarCoral,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = if (isBlocked) "अनब्लॉक" else "ब्लॉक करें",
                color = if (isBlocked) SwarMint else SwarCoral,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
              )
            }

            if (canModerateTarget && liveSeat != null) {
              OutlinedButton(
                onClick = {
                  onToggleSeatMute(liveSeat, hasAudioPermission.value) {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                  }
                  selectedProfileTarget = null
                },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("other_profile_mute_button"),
              ) {
                Icon(
                  imageVector = if (liveSeat.isMuted) Icons.Filled.Mic else Icons.Filled.MicOff,
                  contentDescription = null,
                  tint = if (liveSeat.isMuted) SwarMint else SwarGold,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = if (liveSeat.isMuted) "अनम्यूट" else "म्यूट करें",
                  color = Color.White,
                  maxLines = 1,
                )
              }
            }
          }

          if (canModerateTarget && liveSeat != null) {
            OutlinedButton(
              onClick = {
                onToggleSeatLock(liveSeat)
                selectedProfileTarget = null
              },
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("other_profile_lock_seat"),
            ) {
              Icon(
                imageVector = if (liveSeat.isLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                contentDescription = null,
                tint = SwarGold,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = if (liveSeat.isLocked) "सीट अनलॉक करें" else "सीट लॉक करें",
                color = Color.White,
              )
            }
          }

          if (!isBlocked) {
            TextButton(
              onClick = {
                onStartDirectChat(profileTarget.uid, resolvedName, resolvedAvatar)
                selectedProfileTarget = null
              },
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Filled.MailOutline, contentDescription = null, tint = SwarCyan)
              Spacer(modifier = Modifier.width(8.dp))
              Text("$resolvedName को निजी संदेश भेजें", color = SwarCyan)
            }
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
      }
    }
  }

  // Empty/Locked Seat Options Bottom Sheet (shown on tapping an EMPTY or LOCKED seat: Sit, Lock, Mute)
  val sheetSeat = selectedSeatForSheet
  if (sheetSeat != null) {
    ModalBottomSheet(onDismissRequest = { selectedSeatForSheet = null }) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val seatLabel = when (sheetSeat.seatIndex) {
          0L -> "होस्ट सीट 1"
          1L -> "होस्ट सीट 2"
          else -> "सीट #${sheetSeat.seatIndex - 1L}"
        }
        val statusText = if (sheetSeat.isLocked) "लॉक सीट" else "खाली सीट"
        Text(
          text = "$seatLabel • $statusText",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )

        Button(
          onClick = {
            if (sheetSeat.isLocked && isModerator) {
              onToggleSeatLock(sheetSeat)
            }
            onSeatTapped(sheetSeat.copy(isLocked = false), hasAudioPermission.value) {
              audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            selectedSeatForSheet = null
          },
          enabled = !sheetSeat.isLocked || isModerator,
          colors = ButtonDefaults.buttonColors(containerColor = SwarCyan, contentColor = Color(0xFF041A24)),
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("seat_action_sit"),
        ) {
          Icon(Icons.Filled.EventSeat, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = if (sheetSeat.isLocked) "लॉक है — अनलॉक करके बैठें" else "इस सीट पर बैठें",
            fontWeight = FontWeight.Bold,
          )
        }

        if (isModerator) {
          OutlinedButton(
            onClick = {
              onToggleSeatMute(sheetSeat, hasAudioPermission.value) {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              }
              selectedSeatForSheet = null
            },
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("seat_action_mute"),
          ) {
            Icon(
              imageVector = if (sheetSeat.isMuted) Icons.Filled.Mic else Icons.Filled.MicOff,
              contentDescription = null,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (sheetSeat.isMuted) "सीट अनम्यूट करें" else "सीट म्यूट करें")
          }

          OutlinedButton(
            onClick = {
              onToggleSeatLock(sheetSeat)
              selectedSeatForSheet = null
            },
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("seat_action_lock"),
          ) {
            Icon(
              imageVector = if (sheetSeat.isLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
              contentDescription = null,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (sheetSeat.isLocked) "सीट अनलॉक करें" else "सीट लॉक करें")
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
      }
    }
  }

  // Room Control Studio Sheet (Owner: Full Studio; Manager: Memory Card Music + Kick Audit + Audio)
  if (showSettingsDialog && isModerator) {
    RoomSettingsSheet(
      room = room,
      isHost = isHost,
      isManager = isManager,
      isUploadingMedia = isUploadingMedia,
      isMonitorLoopbackOn = isMonitorLoopbackOn,
      isAgoraConnected = isAgoraConnected,
      agoraStatusText = agoraStatusText,
      userProfiles = userProfiles,
      livePresenceMembers = livePresenceMembers,
      seats = visibleSeats,
      kickLogs = kickLogs,
      roomMusicState = roomMusicState,
      scannedMusicTracks = scannedMusicTracks,
      isScanningMusic = isScanningMusic,
      onToggleMonitorLoopback = onToggleMonitorLoopback,
      onUpdateIdentity = onUpdateRoomIdentity,
      onUpdateTheme = onUpdateRoomTheme,
      onAddManagerById = onAddRoomManagerById,
      onRemoveManager = onRemoveRoomManager,
      onRemoveKickLog = onRemoveKickLog,
      onUpdateRoomPinLock = onUpdateRoomPinLock,
      onResizeRoomSeats = onResizeRoomSeats,
      onPickMusicUri = onPickRoomMusic,
      onToggleMusicPlayPause = onToggleRoomMusicPlayPause,
      onStopMusic = onStopRoomMusic,
      onMusicVolumeChange = onRoomMusicVolumeChange,
      onScanMemoryCardMusic = onScanMemoryCardMusic,
      onSelectMusicFolderTree = onSelectMusicFolderTree,
      onPlayScannedMusicTrack = onPlayScannedMusicTrack,
      onPlayNextMusic = onPlayNextMusic,
      onPlayPreviousMusic = onPlayPreviousMusic,
      onOpenMicAudioTuning = {
        showSettingsDialog = false
        showMicTuningSheet = true
      },
      onDismiss = { showSettingsDialog = false },
    )
  }

  if (showMicTuningSheet) {
    com.example.ui.components.MicAudioTuningSheet(
      tuning = micAudioTuning,
      onUpdateTuning = onUpdateMicAudioTuning,
      onResetTuning = onResetMicAudioTuning,
      onDismiss = { showMicTuningSheet = false },
    )
  }

  if (showBlockedUsersDialog) {
    BlockedUsersListDialog(
      blockedUsers = blockedUsersList,
      onUnblock = onUnblockUser,
      onDismiss = { showBlockedUsersDialog = false },
    )
  }

  // 4-Category Emoji Panel Sheet (with Admin-only '+' upload & long-press Update/Delete)
  if (showEmojiPanel) {
    EmojiPanelSheet(
      emojis = emojiCatalog,
      isAdminUser = isAdminUser,
      isUploading = isUploadingMedia,
      onSelectEmoji = onSendEmoji,
      onAddCustomEmoji = onAddCustomEmoji,
      onUpdateCustomEmoji = onUpdateCustomEmoji,
      onDeleteCustomEmoji = onDeleteCustomEmoji,
      onDismiss = { showEmojiPanel = false },
      emojiUploadError = emojiUploadError,
      onClearEmojiUploadError = onClearEmojiUploadError,
      currentUserId = currentUserId,
      acceptedCpLinks = acceptedCpLinks,
      onBlockedCpEmoji = onShowToast,
    )
  }

  // 4-Category Gift Panel Sheet (with Coins balance, Admin '+' upload & long-press Update/Delete)
  if (showGiftPanel) {
    GiftPanelSheet(
      room = room,
      seats = seats,
      gifts = giftCatalog,
      userCoins = userCoins,
      isAdminUser = isAdminUser,
      isUploading = isUploadingMedia,
      currentUserId = currentUserId,
      acceptedCpLinks = acceptedCpLinks,
      presenceMembers = livePresenceMembers,
      onClaimBonusCoins = onClaimBonusCoins,
      onSendGift = onSendGift,
      onAddCustomGift = onAddCustomGift,
      onUpdateCustomGift = onUpdateCustomGift,
      onDeleteCustomGift = onDeleteCustomGift,
      onDismiss = { showGiftPanel = false },
      giftUploadError = giftUploadError,
      onClearGiftUploadError = onClearGiftUploadError,
      isRechargingCoins = isRechargingCoins,
      onRechargePack = onRechargePack,
      currentUserNumericId = SwarUserIdentity.numericIdForAccount(currentUserId, currentUserEmail),
      isUploadingScreenshot = isUploadingRechargeScreenshot,
      lastUploadedScreenshotUrl = lastUploadedReceiptUrl,
      onUploadPaymentScreenshot = onUploadPaymentScreenshot,
    )
  }

  // Two-Option Switch-Off Dialog: Minimize Room OR Exit Room Completely
  if (showExitOptionsDialog) {
    AlertDialog(
      onDismissRequest = { showExitOptionsDialog = false },
      containerColor = Color(0xFF1A1033),
      titleContentColor = Color.White,
      textContentColor = Color.White,
      title = {
        Text(
          text = "रूम विकल्प",
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Surface(
            onClick = {
              showExitOptionsDialog = false
              onMinimizeRoom()
            },
            color = Color(0xFF24184A),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, SwarCyan.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
              .minimumInteractiveComponentSize()
              .testTag("minimize_room_option_button"),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.CloseFullscreen,
                contentDescription = "रूम छोटा करें",
                tint = SwarCyan,
                modifier = Modifier.size(26.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "रूम छोटा करें (Minimize)",
                  style = MaterialTheme.typography.titleSmall,
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "रूम चालू रहेगा और आप होम, मोमेंट्स, संदेश व सेटिंग्स में जा सकेंगे",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFFD0C9EC),
                )
              }
            }
          }

          Surface(
            onClick = {
              showExitOptionsDialog = false
              onLeaveRoom()
            },
            color = Color(0xFF2D1530),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, SwarCoral.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
              .minimumInteractiveComponentSize()
              .testTag("confirm_exit_room_option_button"),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.PowerSettingsNew,
                contentDescription = "रूम से बाहर निकलें",
                tint = SwarCoral,
                modifier = Modifier.size(26.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "रूम से बाहर निकलें",
                  style = MaterialTheme.typography.titleSmall,
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "सीट छोड़कर रूम से पूरी तरह बाहर निकल जाएं",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFFFFC5CF),
                )
              }
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { showExitOptionsDialog = false }) {
          Text("रद्द करें", color = SwarCyan)
        }
      },
    )
  }
}

@Composable
private fun RoomParticipantsDrawerSheet(
  room: VoiceRoom,
  totalSeatCount: Int,
  totalInRoom: Long,
  audienceCount: Long,
  seatedMembers: List<RoomSeat>,
  isCurrentUserSeated: Boolean,
  currentUserId: String,
  currentUserName: String,
  currentUserAvatar: String,
  currentUserEmail: String = "",
  userHp: Long,
  ownSvipLevel: Int = 0,
  svipConfigs: Map<Int, SvipTierConfig> = emptyMap(),
  userProfiles: Map<String, UserProfile>,
  liveListeners: List<RoomPresenceMember>,
  onOwnProfileClick: () -> Unit,
  onSeatMemberClick: (RoomSeat) -> Unit,
  onListenerMemberClick: (uid: String, name: String, avatar: String) -> Unit,
  isModerator: Boolean = false,
  blockedUsersCount: Int = 0,
  onOpenBlockedUsers: () -> Unit = {},
  onOpenSettings: () -> Unit,
  onOpenMicAudioTuning: () -> Unit = {},
  onLeaveRoom: () -> Unit,
  onClose: () -> Unit,
) {
  val ownNumericId = remember(currentUserId, currentUserEmail) {
    SwarUserIdentity.numericIdForAccount(currentUserId, currentUserEmail)
  }
  val ownLevel = remember(userHp) { SwarUserIdentity.levelForCoins(userHp) }
  fun memberSvip(uid: String): Int = if (uid == currentUserId) {
    maxOf(ownSvipLevel, SvipSystem.statusForProfile(userProfiles[uid]).activeLevel)
  } else {
    SvipSystem.statusForProfile(userProfiles[uid]).activeLevel
  }
  val prioritizedSeatedMembers = remember(seatedMembers, userProfiles, ownSvipLevel) {
    seatedMembers.sortedByDescending { seat ->
      val lvl = memberSvip(seat.occupantUid)
      if (lvl >= 3) lvl * 100 else 0
    }
  }
  val prioritizedLiveListeners = remember(liveListeners, userProfiles, ownSvipLevel) {
    liveListeners.sortedByDescending { participant ->
      val lvl = memberSvip(participant.userId)
      if (lvl >= 3) lvl * 100 else 0
    }
  }

  ModalDrawerSheet(
    drawerContainerColor = Color(0xFF140C29),
    drawerContentColor = Color.White,
    modifier = Modifier.width(305.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Room Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        UserAvatar(
          url = room.coverUrl.ifBlank { room.ownerAvatarUrl },
          name = room.title.ifBlank { room.ownerName },
          size = 52.dp,
          borderColor = SwarGold,
          borderWidth = 2.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = room.title.ifBlank { "लाइव वॉइस रूम" },
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "होस्ट: ${SwarUserIdentity.sanitizePublicDisplayName(room.ownerName, "रूम होस्ट")} • ID: ${room.roomCode}",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFD0C9EC),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(onClick = onClose) {
          Icon(Icons.Filled.Close, contentDescription = "बंद करें", tint = Color.White)
        }
      }

      // Own Profile Quick Card (tap DP to view ID, Level & Seat controls)
      Surface(
        onClick = onOwnProfileClick,
        color = Color(0xFF231648),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, SwarCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
          .testTag("drawer_own_profile_card"),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          UserAvatar(
            url = currentUserAvatar,
            name = currentUserName.ifBlank { "आप" },
            size = 44.dp,
            borderColor = SwarGold,
            borderWidth = 2.dp,
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${currentUserName.ifBlank { "आप" }} (मेरा प्रोफ़ाइल)",
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "ID: $ownNumericId • Lv.${ownLevel.level}",
              style = MaterialTheme.typography.labelSmall,
              color = SwarCyan,
            )
          }
          Surface(
            color = ownLevel.badgeColor.copy(alpha = 0.2f),
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text = "Lv.${ownLevel.level}",
              style = MaterialTheme.typography.labelSmall,
              color = ownLevel.badgeColor,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
      }

      // Real-time Summary Counters
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        DrawerMetricCard(
          label = "सीट पर",
          value = "${seatedMembers.size}/$totalSeatCount",
          accent = SwarCyan,
          modifier = Modifier.weight(1f),
        )
        DrawerMetricCard(
          label = "लिसनर में",
          value = "$audienceCount",
          accent = SwarMint,
          modifier = Modifier.weight(1f),
        )
        DrawerMetricCard(
          label = "कुल लाइव",
          value = "$totalInRoom",
          accent = SwarGold,
          modifier = Modifier.weight(1f),
        )
      }

      HorizontalDivider(color = Color(0x28FFFFFF))

      // Section 1: Real-time Seated Members
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.EventSeat, contentDescription = null, tint = SwarCyan, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "सीट पर बैठे (${seatedMembers.size})",
          style = MaterialTheme.typography.titleSmall,
          color = Color.White,
          fontWeight = FontWeight.Bold,
        )
      }

      if (prioritizedSeatedMembers.isEmpty()) {
        Text(
          text = "अभी कोई सीट पर नहीं बैठा है।",
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFFB5ACDA),
        )
      } else {
        prioritizedSeatedMembers.forEach { memberSeat ->
          val isSelf = memberSeat.occupantUid == currentUserId
          val memberLevel = if (isSelf) ownLevel else SwarUserIdentity.levelForProfile(userProfiles[memberSeat.occupantUid])
          val seatSvip = memberSvip(memberSeat.occupantUid)
          val seatLabel = when (memberSeat.seatIndex) {
            0L -> "होस्ट सीट 1"
            1L -> "होस्ट सीट 2"
            else -> "सीट #${memberSeat.seatIndex - 1L}"
          }
          Surface(
            onClick = { onSeatMemberClick(memberSeat) },
            color = if (seatSvip >= 3) Color(0xFF2B1C59) else Color(0xFF211642),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .then(
                if (seatSvip >= 3) {
                  Modifier.border(1.dp, SvipSystem.tierForLevel(seatSvip).rimColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                } else Modifier
              ),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              UserAvatar(
                url = memberSeat.occupantAvatarUrl,
                name = memberSeat.occupantName,
                size = 36.dp,
                borderColor = if (memberSeat.seatIndex == 0L) SwarGold else SwarCyan,
                borderWidth = 1.5.dp,
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                  Text(
                    text = if (isSelf) "${memberSeat.occupantName} (आप)" else memberSeat.occupantName.ifBlank { "सदस्य" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  if (seatSvip > 0) {
                    SvipBadgePill(
                      svipLevel = seatSvip,
                      badgeUrl = SwarUserIdentity.resolvedSvipBadgeUrl(seatSvip, svipConfigs),
                    )
                  }
                }
                Text(
                  text = "$seatLabel • Lv.${memberLevel.level}",
                  style = MaterialTheme.typography.labelSmall,
                  color = SwarCyan,
                )
              }
              Icon(
                imageVector = if (memberSeat.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                contentDescription = if (memberSeat.isMuted) "म्यूट" else "माइक चालू",
                tint = if (memberSeat.isMuted) SwarCoral else SwarMint,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      HorizontalDivider(color = Color(0x28FFFFFF))

      // Section 2: Real-time Listeners (Off-seat Audience)
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Headset, contentDescription = null, tint = SwarMint, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "लिसनर में ($audienceCount)",
          style = MaterialTheme.typography.titleSmall,
          color = Color.White,
          fontWeight = FontWeight.Bold,
        )
      }

      val selfListenerShown = !isCurrentUserSeated
      if (audienceCount == 0L && !selfListenerShown) {
        Text(
          text = "अभी नीचे कोई लिसनर नहीं है — सभी सीट पर बैठे हैं।",
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFFB5ACDA),
        )
      } else {
        if (selfListenerShown) {
          DrawerListenerRow(
            name = currentUserName.ifBlank { "आप" },
            avatarUrl = currentUserAvatar,
            subtitle = "लिसनर (आप) • Lv.${ownLevel.level}",
            svipLevel = ownSvipLevel,
            svipConfigs = svipConfigs,
            onClick = onOwnProfileClick,
          )
        }
        prioritizedLiveListeners.forEach { participant ->
          val listenerLevel = SwarUserIdentity.levelForProfile(userProfiles[participant.userId])
          val listenerSvip = memberSvip(participant.userId)
          DrawerListenerRow(
            name = participant.displayName.ifBlank { "श्रोता" },
            avatarUrl = participant.avatarUrl,
            subtitle = "लिसनर • Lv.${listenerLevel.level}",
            svipLevel = listenerSvip,
            svipConfigs = svipConfigs,
            onClick = {
              onListenerMemberClick(
                participant.userId,
                participant.displayName,
                participant.avatarUrl,
              )
            },
          )
        }
        val namedCount = (if (selfListenerShown) 1 else 0) + liveListeners.size
        val remainingListeners = (audienceCount - namedCount).coerceAtLeast(0L)
        if (remainingListeners > 0L) {
          Surface(
            color = Color(0x22FFFFFF),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "+$remainingListeners अन्य सदस्य लिसनर में सुन रहे हैं",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFD0C9EC),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.weight(1f))
      HorizontalDivider(color = Color(0x28FFFFFF))

      if (blockedUsersCount > 0) {
        OutlinedButton(
          onClick = onOpenBlockedUsers,
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("drawer_blocked_users_button"),
        ) {
          Icon(Icons.Filled.Block, contentDescription = null, tint = SwarCoral, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("ब्लॉक लिस्ट ($blockedUsersCount) • अनब्लॉक करें", color = Color.White)
        }
      }

      OutlinedButton(
        onClick = onOpenMicAudioTuning,
        border = androidx.compose.foundation.BorderStroke(1.dp, SwarCyan.copy(alpha = 0.7f)),
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .testTag("drawer_mic_tuning_button"),
      ) {
        Icon(Icons.Filled.Tune, contentDescription = null, tint = SwarCyan, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("माइक आवाज़ सेटिंग (Bass • Treble • Boost)", color = SwarCyan, fontWeight = FontWeight.Bold)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (isModerator) {
          OutlinedButton(
            onClick = onOpenSettings,
            modifier = Modifier
              .weight(1f)
              .testTag("drawer_settings_button"),
          ) {
            Text("सेटिंग्स", color = Color.White)
          }
        }
        Button(
          onClick = onLeaveRoom,
          colors = ButtonDefaults.buttonColors(containerColor = SwarCoral, contentColor = Color.White),
          modifier = Modifier.weight(1f),
        ) {
          Text("बाहर निकलें")
        }
      }
    }
  }
}

@Composable
private fun DrawerMetricCard(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = Color(0xFF211642),
    shape = RoundedCornerShape(12.dp),
    modifier = modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        color = accent,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = Color(0xFFD0C9EC),
      )
    }
  }
}

@Composable
private fun DrawerListenerRow(
  name: String,
  avatarUrl: String,
  subtitle: String,
  svipLevel: Int = 0,
  svipConfigs: Map<Int, SvipTierConfig> = emptyMap(),
  onClick: () -> Unit = {},
) {
  Surface(
    onClick = onClick,
    color = if (svipLevel >= 3) Color(0xFF281A4E) else Color(0xFF1D1338),
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier
      .fillMaxWidth()
      .then(
        if (svipLevel >= 3) {
          Modifier.border(1.dp, SvipSystem.tierForLevel(svipLevel).rimColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
        } else Modifier
      ),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      UserAvatar(
        url = avatarUrl,
        name = name,
        size = 34.dp,
        borderColor = if (svipLevel >= 4) SvipSystem.tierForLevel(svipLevel).rimColor else SwarMint,
        borderWidth = if (svipLevel >= 4) 1.8.dp else 1.dp,
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (svipLevel > 0) {
            SvipBadgePill(
              svipLevel = svipLevel,
              badgeUrl = SwarUserIdentity.resolvedSvipBadgeUrl(svipLevel, svipConfigs),
            )
          }
        }
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = SwarMint,
        )
      }
      Icon(
        imageVector = Icons.Filled.Headset,
        contentDescription = "लिसनर",
        tint = SwarMint,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
private fun HostSeatBadge(
  seat: RoomSeat?,
  emptyLabel: String = "होस्ट सीट",
  localLevel: Float,
  frameUrl: String = "",
  activeEmoji: ActiveSeatEmoji? = null,
  isCpLinked: Boolean = false,
  svipLevel: Int = 0,
  onClick: () -> Unit,
) {
  val isOccupied = seat?.occupantUid?.isNotBlank() == true
  val isLocked = seat?.isLocked == true
  val speaking = isOccupied && (seat?.isSpeaking == true || localLevel > 0.08f)
  val hasDynamicMic = isOccupied && svipLevel >= 2 && seat?.isMuted != true
  val svipSpec = remember(svipLevel) { if (svipLevel > 0) SvipSystem.tierForLevel(svipLevel) else null }
  val pulseTransition = rememberInfiniteTransition(label = "hostPulse")
  val pulse by pulseTransition.animateFloat(
    initialValue = 1.0f,
    targetValue = 1.16f,
    animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
    label = "scale",
  )

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .clickable(onClick = onClick)
      .padding(4.dp)
      .testTag("host_seat_badge_${seat?.seatIndex ?: 0L}"),
  ) {
    Box(contentAlignment = Alignment.Center) {
      if (isOccupied) {
        if (speaking || hasDynamicMic) {
          val ringColor = if (hasDynamicMic && svipSpec != null) svipSpec.wingGlow else SwarCyan
          Box(
            modifier = Modifier
              .size(56.dp)
              .graphicsLayer {
                scaleX = if (speaking) pulse else (1f + (pulse - 1f) * 0.5f)
                scaleY = if (speaking) pulse else (1f + (pulse - 1f) * 0.5f)
              }
              .clip(CircleShape)
              .border(if (hasDynamicMic) 2.8.dp else 2.5.dp, ringColor, CircleShape)
          )
        }
        FramedUserAvatar(
          url = seat?.occupantAvatarUrl.orEmpty(),
          name = seat?.occupantName.orEmpty(),
          avatarSize = 48.dp,
          frameUrl = frameUrl,
          borderColor = when {
            svipLevel >= 4 && svipSpec != null -> svipSpec.rimColor
            isCpLinked -> Color(0xFFFF4081)
            speaking -> SwarMint
            else -> SwarGold
          },
          borderWidth = if (svipLevel >= 4 || isCpLinked) 2.3.dp else 1.8.dp,
        )
        if (activeEmoji != null) {
          key(activeEmoji.messageId, activeEmoji.emojiId, activeEmoji.imageUrl, activeEmoji.symbol) {
            SeatEmojiReactionOverlay(reaction = activeEmoji, dpSize = 48.dp)
          }
        }
        if (isCpLinked) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .size(16.dp)
              .clip(CircleShape)
              .background(Color(0xFFE91E63)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Favorite,
              contentDescription = "CP पार्टनर",
              tint = Color.White,
              modifier = Modifier.size(10.dp),
            )
          }
        }
        if (seat?.isMuted == true) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .size(18.dp)
              .clip(CircleShape)
              .background(SwarCoral)
              .testTag("host_seat_muted_badge_${seat.seatIndex}"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.MicOff,
              contentDescription = "माइक म्यूट है",
              tint = Color.White,
              modifier = Modifier.size(11.dp),
            )
          }
        }
      } else {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color(0x44FFFFFF))
            .border(1.5.dp, SwarGold.copy(alpha = 0.7f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.Chair,
            contentDescription = if (isLocked) "लॉक होस्ट सीट" else "खाली होस्ट सीट",
            tint = Color(0xEEFFFFFF),
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = when {
        isOccupied -> seat?.occupantName.orEmpty()
        isLocked -> "लॉक सीट"
        else -> emptyLabel
      },
      style = MaterialTheme.typography.labelSmall,
      color = Color.White,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun GuestSeatTile(
  seat: RoomSeat,
  localLevel: Float,
  frameUrl: String = "",
  activeEmoji: ActiveSeatEmoji? = null,
  isCpLinked: Boolean = false,
  svipLevel: Int = 0,
  onClick: () -> Unit,
) {
  val isOccupied = seat.occupantUid.isNotBlank()
  val isSpeaking = seat.isSpeaking || localLevel > 0.08f
  val hasDynamicMic = isOccupied && svipLevel >= 2 && !seat.isMuted
  val svipSpec = remember(svipLevel) { if (svipLevel > 0) SvipSystem.tierForLevel(svipLevel) else null }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .clickable(onClick = onClick)
      .padding(vertical = 2.dp),
  ) {
    Box(contentAlignment = Alignment.Center) {
      if (isOccupied) {
        if ((isSpeaking || hasDynamicMic) && svipSpec != null) {
          val pulseTransition = rememberInfiniteTransition(label = "guestMicPulse")
          val auraScale by pulseTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.14f,
            animationSpec = infiniteRepeatable(tween(580), RepeatMode.Reverse),
            label = "guestAura",
          )
          Box(
            modifier = Modifier
              .size(52.dp)
              .graphicsLayer {
                scaleX = auraScale
                scaleY = auraScale
              }
              .clip(CircleShape)
              .border(2.2.dp, svipSpec.wingGlow, CircleShape),
          )
        }
        FramedUserAvatar(
          url = seat.occupantAvatarUrl,
          name = seat.occupantName,
          avatarSize = 46.dp,
          frameUrl = frameUrl,
          borderColor = when {
            svipLevel >= 4 && svipSpec != null -> svipSpec.rimColor
            isCpLinked -> Color(0xFFFF4081)
            isSpeaking -> SwarCyan
            else -> Color(0x88FFFFFF)
          },
          borderWidth = if (svipLevel >= 4 || isCpLinked || isSpeaking) 2.2.dp else 1.dp,
        )
        if (activeEmoji != null) {
          key(activeEmoji.messageId, activeEmoji.emojiId, activeEmoji.imageUrl, activeEmoji.symbol) {
            SeatEmojiReactionOverlay(reaction = activeEmoji, dpSize = 46.dp)
          }
        }
        if (isCpLinked) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .size(16.dp)
              .clip(CircleShape)
              .background(Color(0xFFE91E63)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Favorite,
              contentDescription = "CP पार्टनर",
              tint = Color.White,
              modifier = Modifier.size(10.dp),
            )
          }
        }
        if (seat.isMuted) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .size(18.dp)
              .clip(CircleShape)
              .background(SwarCoral)
              .testTag("guest_seat_muted_badge_${seat.seatIndex}"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.MicOff,
              contentDescription = "माइक म्यूट है",
              tint = Color.White,
              modifier = Modifier.size(11.dp),
            )
          }
        }
      } else {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color(0x44FFFFFF))
            .border(1.dp, Color(0x33FFFFFF), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (seat.isLocked) Icons.Filled.Lock else Icons.Filled.Chair,
            contentDescription = if (seat.isLocked) "लॉक सीट" else "खाली सीट",
            tint = Color(0xDDFFFFFF),
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = if (isOccupied) seat.occupantName else (seat.seatIndex - 1L).coerceAtLeast(1L).toString(),
      style = MaterialTheme.typography.labelSmall,
      color = Color.White,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun SeatEmojiReactionOverlay(
  reaction: ActiveSeatEmoji,
  dpSize: Dp,
) {
  val expandedSize = if (dpSize >= 48.dp) 78.dp else 70.dp
  val scaleAnim = remember(reaction.messageId) { Animatable(0.68f) }
  LaunchedEffect(reaction.messageId) {
    scaleAnim.animateTo(
      targetValue = 1.18f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    )
    scaleAnim.animateTo(
      targetValue = 1.05f,
      animationSpec = tween(180),
    )
  }
  Box(
    modifier = Modifier
      .size(dpSize)
      .zIndex(6f),
    contentAlignment = Alignment.Center,
  ) {
    val activeTagId = reaction.emojiId.ifBlank { reaction.symbol }.ifBlank { "emoji" }
    Box(
      modifier = Modifier
        .requiredSize(expandedSize)
        .scale(scaleAnim.value)
        .clip(if (reaction.imageUrl.isNotBlank()) RoundedCornerShape(18.dp) else CircleShape)
        .background(if (reaction.imageUrl.isNotBlank()) Color.Transparent else Color(0x88120824))
        .testTag("seat_emoji_overlay"),
      contentAlignment = Alignment.Center,
    ) {
      key(reaction.messageId, reaction.emojiId, reaction.imageUrl, reaction.symbol) {
        if (reaction.imageUrl.isNotBlank()) {
          AsyncImage(
            model = reaction.imageUrl,
            contentDescription = "इमोजी रिएक्शन",
            modifier = Modifier
              .fillMaxSize()
              .testTag("seat_emoji_item_$activeTagId"),
            contentScale = ContentScale.Fit,
          )
        } else {
          Text(
            text = reaction.symbol,
            fontSize = if (dpSize >= 48.dp) 52.sp else 46.sp,
            modifier = Modifier.testTag("seat_emoji_item_$activeTagId"),
          )
        }
      }
    }
  }
}

@Composable
private fun RoomMessageBubble(
  message: RoomMessage,
  typingBannerUrl: String = "",
  emojiImageUrl: String = "",
  senderLevel: Int = 0,
  svipLevel: Int = 0,
  cpLevel: Int = 0,
  onClick: (() -> Unit)? = null,
) {
  val hasGoldenTypingBox = typingBannerUrl.isNotBlank() ||
    (message.messageType == "text" && (svipLevel > 0 || cpLevel > 0 || senderLevel > 0))
  val tag = if (hasGoldenTypingBox) {
    "room_message_typing_banner_${message.id}"
  } else {
    "room_message_bubble_${message.id}"
  }
  val combinedBadgeTag = remember(message.badgeTag, svipLevel, cpLevel) {
    val base = message.badgeTag.trim()
    when {
      svipLevel > 0 -> listOf("SVIP$svipLevel", base).filter { it.isNotBlank() }.joinToString(" • ")
      cpLevel > 0 && !base.contains("CP", ignoreCase = true) ->
        listOf("CP Lv.$cpLevel", base).filter { it.isNotBlank() }.joinToString(" • ")
      else -> base
    }
  }
  TypingBannerChatBubble(
    senderName = message.senderName,
    messageText = message.text,
    badgeTag = combinedBadgeTag,
    bannerUrl = typingBannerUrl,
    messageType = message.messageType,
    emojiImageUrl = emojiImageUrl,
    senderLevel = senderLevel,
    svipLevel = svipLevel,
    cpLevel = cpLevel,
    modifier = Modifier.testTag(tag),
    onClick = onClick,
  )
}

@Composable
private fun RoomRoundActionButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  description: String,
  tint: Color,
  containerColor: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Box(
    modifier = modifier
      .size(46.dp)
      .clip(CircleShape)
      .background(containerColor)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(imageVector = icon, contentDescription = description, tint = tint, modifier = Modifier.size(21.dp))
  }
}

@Composable
private fun RoomRoundActionButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  description: String,
  tint: Color,
  containerColor: Brush,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Box(
    modifier = modifier
      .size(46.dp)
      .clip(CircleShape)
      .background(containerColor)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(imageVector = icon, contentDescription = description, tint = tint, modifier = Modifier.size(21.dp))
  }
}


