package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.model.AdminCoinGrantSummary
import com.example.data.model.AdminLevelUpdateSummary
import com.example.data.model.BlockedUserRecord
import com.example.data.model.CpLevelTierConfig
import com.example.data.model.CpRelationship
import com.example.data.model.DiamondExchangeResult
import com.example.data.model.GiftCatalogItem
import com.example.data.model.GiftEvent
import com.example.data.model.LevelTierConfig
import com.example.data.model.RechargeScreenshotReceipt
import com.example.data.model.SvipRechargeRecord
import com.example.data.model.SvipSystem
import com.example.data.model.SvipTierConfig
import com.example.data.model.SwarCatalogDefaults
import com.example.data.model.SwarUserIdentity
import com.example.data.model.UserActivityLog
import com.example.data.model.UserAuditProfile
import com.example.data.model.UserProfile
import com.example.data.model.WalletRechargePack
import com.example.data.repository.AppUpdateInfo
import com.example.data.repository.LocalCacheStats
import com.example.ui.components.AdminUserAuditDialog
import com.example.ui.components.AppUpdateCenterDialog
import com.example.ui.components.BlockedUsersListDialog
import com.example.ui.components.CpLevelCardsShowcaseDialog
import com.example.ui.components.CpPartnerDialog
import com.example.ui.components.FamilyCrestEmblem
import com.example.ui.components.FramedUserAvatar
import com.example.ui.components.GoldenWingedLevelBadge
import com.example.ui.components.GoogleWalletRechargeDialog
import com.example.ui.components.JointCpProfileCard
import com.example.ui.components.LanguageSelectionDialog
import com.example.ui.components.LevelDetailsDialog
import com.example.ui.components.ProfileBackpackDialog
import com.example.ui.components.ProfileFeatureInfoDialog
import com.example.ui.components.ProfileMenuRow
import com.example.ui.components.ReceivedGiftsMedalDialog
import com.example.ui.components.StoreGradientCard
import com.example.ui.components.SupabaseConfigNoticeCard
import com.example.ui.components.SvipBadgePill
import com.example.ui.components.SvipScreenDialog
import com.example.ui.components.SwarStoreDialog
import com.example.ui.components.UnlockedProfileBadgesLine
import com.example.ui.components.WalletGradientCard
import com.example.ui.theme.SwarCoral
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarDeepNight
import com.example.ui.theme.SwarGold
import com.example.ui.viewmodel.UiState

private data class ProfileInfoPayload(
  val title: String,
  val highlight: String,
  val description: String,
)

@Composable
fun ProfileScreen(
  profileState: UiState<UserProfile?>,
  isUploadingMedia: Boolean,
  isSupabaseConfigured: Boolean,
  onUploadAvatarDp: (Uri) -> Unit,
  onUpdateProfile: (displayName: String, handle: String, bio: String, gender: String, clubTag: String) -> Unit,
  onUpdateProfileWithAvatar: ((displayName: String, handle: String, bio: String, gender: String, clubTag: String, newAvatarUri: Uri?) -> Unit)? = null,
  onSignOut: () -> Unit,
  isSignedIn: Boolean = true,
  isSigningIn: Boolean = false,
  onSignInClick: (() -> Unit)? = null,
  onClaimBonusCoins: (() -> Unit)? = null,
  giftCatalog: List<GiftCatalogItem> = SwarCatalogDefaults.builtInGifts,
  levelConfigs: Map<Int, LevelTierConfig> = emptyMap(),
  claimedLevelTiers: Set<Int> = emptySet(),
  isAdminUser: Boolean = false,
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
  configuredGithubRepo: String = "",
  appUpdateInfo: AppUpdateInfo? = null,
  isCheckingUpdate: Boolean = false,
  updateCheckError: String? = null,
  onCheckForAppUpdate: () -> Unit = {},
  onSaveGithubRepoLink: (String) -> Unit = {},
  adminAuditProfiles: List<UserAuditProfile> = emptyList(),
  adminActivityLogs: List<UserActivityLog> = emptyList(),
  isPurgingExpiredLogs: Boolean = false,
  onPurgeExpiredAuditLogs: () -> Unit = {},
  onToggleUserBlockByAdmin: (targetUid: String, targetName: String, blocked: Boolean) -> Unit = { _, _, _ -> },
  isGrantingAdminCoins: Boolean = false,
  lastAdminCoinGrant: AdminCoinGrantSummary? = null,
  onLookupAdminCoinTarget: (String) -> Unit = {},
  onGrantAdminCoinsById: (numericId: String, amountText: String) -> Unit = { _, _ -> },
  activeCpLink: CpRelationship? = null,
  incomingCpRequests: List<CpRelationship> = emptyList(),
  outgoingCpRequests: List<CpRelationship> = emptyList(),
  isSubmittingCpAction: Boolean = false,
  onGenerateSyncOwnCpId: () -> Unit = {},
  onSendCpRequestById: (recipientNumericId: String, bondTitle: String) -> Unit = { _, _ -> },
  onAcceptCpRequest: (CpRelationship) -> Unit = {},
  onDeclineOrBreakCp: (CpRelationship) -> Unit = {},
  isUpdatingAdminLevel: Boolean = false,
  lastAdminLevelUpdate: AdminLevelUpdateSummary? = null,
  onSetAdminUserLevelById: (numericId: String, targetLevel: Int) -> Unit = { _, _ -> },
  onEquipCosmetic: (frameLevel: Long?, typingLevel: Long?, entryVideoLevel: Long?) -> Unit = { _, _, _ -> },
  isEntryVideoMuted: Boolean = false,
  onToggleEntryVideoMuted: () -> Unit = {},
  isServerSaverEnabled: Boolean = true,
  onToggleServerSaverEnabled: (Boolean) -> Unit = {},
  localCacheStats: LocalCacheStats = LocalCacheStats(),
  isClearingCache: Boolean = false,
  onRefreshCacheStats: () -> Unit = {},
  onClearLocalCache: () -> Unit = {},
  cpLevelConfigs: Map<Int, CpLevelTierConfig> = emptyMap(),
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
  onEquipRocketFrame: (Long) -> Unit = {},
  isResettingTestData: Boolean = false,
  onResetAllTestData: () -> Unit = {},
  onDeleteSingleUser: (targetUid: String, targetName: String) -> Unit = { _, _ -> },
  currentUserEmail: String = "",
  blockedUsers: List<BlockedUserRecord> = emptyList(),
  onUnblockUser: (uid: String, displayName: String) -> Unit = { _, _ -> },
  svipRecharges: List<SvipRechargeRecord> = emptyList(),
  isRecordingSvipRecharge: Boolean = false,
  isClaimingSvipReward: Boolean = false,
  onRecordSvipRechargeById: (numericId: String, amountInrText: String, bonusCoinsText: String) -> Unit = { _, _, _ -> },
  onClaimSvipReward: () -> Unit = {},
  isRechargingCoins: Boolean = false,
  onRechargePack: ((WalletRechargePack) -> Unit)? = null,
  onAdminRechargeWalletPackById: ((numericId: String, pack: WalletRechargePack) -> Unit)? = null,
  svipConfigs: Map<Int, SvipTierConfig> = emptyMap(),
  onSaveSvipTierConfig: (
    svipLevel: Int,
    frameLink: String,
    frameUri: Uri?,
    badgeLink: String,
    badgeUri: Uri?,
    rewardCoins: Long,
    onDone: () -> Unit,
  ) -> Unit = { _, _, _, _, _, _, onDone -> onDone() },
  isExchangingDiamonds: Boolean = false,
  lastDiamondExchange: DiamondExchangeResult? = null,
  onExchangeDiamonds: (Long) -> Unit = {},
  onClearLastDiamondExchange: () -> Unit = {},
  isUploadingRechargeScreenshot: Boolean = false,
  lastUploadedReceiptUrl: String = "",
  onUploadPaymentScreenshot: ((Uri, WalletRechargePack?) -> Unit)? = null,
  adminRechargeReceipts: List<RechargeScreenshotReceipt> = emptyList(),
  onUpdateRechargeReceiptStatus: (receiptId: String, status: String) -> Unit = { _, _ -> },
  onDeleteRechargeReceipt: (RechargeScreenshotReceipt) -> Unit = {},
  receivedGifts: List<GiftEvent> = emptyList(),
  isRechargeAgent: Boolean = false,
  rechargeAgents: List<com.example.data.model.RechargeAgentRecord> = emptyList(),
  isUpdatingRechargeAgent: Boolean = false,
  onGrantRechargeAgentById: (String) -> Unit = {},
  onRevokeRechargeAgent: (String) -> Unit = {},
) {
  var showEditDialog by remember { mutableStateOf(false) }
  var showWalletDialog by remember { mutableStateOf(false) }
  var showStoreDialog by remember { mutableStateOf(false) }
  var showBackpackDialog by remember { mutableStateOf(false) }
  var showLevelDialog by remember { mutableStateOf(false) }
  var levelDialogInitialTab by remember { mutableIntStateOf(0) }
  var showCpPartnerDialog by remember { mutableStateOf(false) }
  var showCpLevelCardsDialog by remember { mutableStateOf(false) }
  var showLoveHouseDialog by remember { mutableStateOf(false) }
  var showSvipDialog by remember { mutableStateOf(false) }
  var showLanguageDialog by remember { mutableStateOf(false) }
  var showBlockedUsersDialog by remember { mutableStateOf(false) }
  var showUpdateCenterDialog by remember { mutableStateOf(false) }
  var showAdminAuditDialog by remember { mutableStateOf(false) }
  var showRechargeAgentDialog by remember { mutableStateOf(false) }
  var showMedalDialog by remember { mutableStateOf(false) }
  var selectedLanguage by remember { mutableStateOf("हिंदी (डिफ़ॉल्ट)") }
  var activeFeatureInfo by remember { mutableStateOf<ProfileInfoPayload?>(null) }

  val context = LocalContext.current

  val dpPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = { uri -> uri?.let(onUploadAvatarDp) },
  )

  val profile = (profileState as? UiState.Success)?.data
  val openEditProfile: () -> Unit = {
    when {
      profile != null -> showEditDialog = true
      !isSignedIn -> onSignInClick?.invoke()
      else -> dpPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
  }
  val displayName = profile?.displayName.orEmpty().ifBlank { "Swar User" }
  val numericId = remember(profile?.userId, currentUserEmail) {
    SwarUserIdentity.numericIdForAccount(profile?.userId.orEmpty(), currentUserEmail)
  }
  val effectiveHp = remember(profile?.hp) {
    SwarUserIdentity.effectiveHpForProfile(profile)
  }
  val levelInfo = remember(profile?.hp) {
    SwarUserIdentity.levelForProfile(profile)
  }
  val svipStatus = remember(profile) {
    SvipSystem.statusForProfile(profile)
  }
  val activeCpLevel = remember(activeCpLink?.cpXp, activeCpLink?.acceptedAtMs) {
    activeCpLink?.let { SwarUserIdentity.cpLevelInfoFor(it.cpXp, it.acceptedAtMs).level } ?: 0
  }
  val activeFrameUrl = remember(
    levelInfo.level,
    levelConfigs,
    profile?.equippedFrameLevel,
    activeCpLevel,
    cpLevelConfigs,
    profile?.equippedCpFrameLevel,
    profile?.awardedRocketFrames,
    profile?.equippedRocketFrameLevel,
    svipStatus.activeLevel,
    svipConfigs,
  ) {
    SwarUserIdentity.resolvedCombinedFrameUrl(
      profile = profile,
      levelConfigs = levelConfigs,
      cpLevelConfigs = cpLevelConfigs,
      cpLevel = activeCpLevel,
      svipConfigs = svipConfigs,
    )
  }
  val activeCpPartnerName = remember(activeCpLink, profile?.userId) {
    activeCpLink?.partnerNameFor(profile?.userId.orEmpty()).orEmpty()
  }
  val unlockedBagItemCount = remember(
    levelInfo.level,
    levelConfigs,
    profile?.awardedRocketFrames,
    svipStatus.activeLevel,
    svipConfigs,
    activeCpLevel,
    cpLevelConfigs,
  ) {
    val unlocked = SwarUserIdentity.unlockedTiersForLevel(levelInfo.level)
    val levelTierCount = unlocked.sumOf { t ->
      val cfg = levelConfigs[t.badgeLevel]
      val f = if (cfg?.avatarFrameUrl?.isNotBlank() == true) 1 else 0
      val b = if (cfg?.profileBadgeUrl?.isNotBlank() == true) 1 else 0
      // Built-in Entry Patti + Built-in Golden Typing Patti unlocked for every level tier
      f + b + 2
    }
    val activeSvipCount = svipStatus.activeLevel.coerceIn(0, SvipSystem.MAX_SVIP_LEVEL)
    val svipItemCount = activeSvipCount * 2 + (1..activeSvipCount).sumOf { lvl ->
      val cfg = svipConfigs[lvl]
      val f = if (cfg?.avatarFrameUrl?.isNotBlank() == true) 1 else 0
      val b = if (cfg?.badgeUrl?.isNotBlank() == true) 1 else 0
      f + b
    }
    val cpUnlocked = if (activeCpLevel > 0) SwarUserIdentity.unlockedCpTiersForLevel(activeCpLevel) else emptyList()
    val cpItemCount = cpUnlocked.sumOf { cpSpec ->
      val cpCfg = cpLevelConfigs[cpSpec.cpLevel]
      val f = if (cpCfg?.avatarFrameUrl?.isNotBlank() == true) 1 else 0
      val b = if (cpCfg?.badgeUrl?.isNotBlank() == true) 1 else 0
      f + b + 2
    }
    val rocketFrameCount = profile?.awardedRocketFrames?.values?.count { it.isNotBlank() } ?: 0
    levelTierCount + svipItemCount + cpItemCount + rocketFrameCount
  }
  val coins = profile?.coins ?: 1500L
  val diamonds = (profile?.diamonds ?: 0L).coerceAtLeast(0L)
  val clubTag = profile?.clubTag.orEmpty().ifBlank { "SWAR" }

  val copyIdAction = {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("SwarRoom ID", numericId))
    Toast.makeText(context, "ID कॉपी हो गई: $numericId", Toast.LENGTH_SHORT).show()
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            Color(0xFFD6F0FC),
            Color(0xFFECF8FD),
            Color(0xFFF6F7FB),
            Color(0xFFF6F7FB),
          )
        )
      )
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Top Header: Large Circular Avatar (with animated Level Frame) + Flag-Accented Name + ID Pill
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FramedUserAvatar(
        url = profile?.avatarUrl.orEmpty(),
        name = displayName,
        avatarSize = 76.dp,
        frameUrl = activeFrameUrl,
        borderColor = if (activeFrameUrl.isNotBlank()) SwarGold else Color.White,
        borderWidth = 2.dp,
        modifier = Modifier
          .clickable(onClick = openEditProfile)
          .testTag("profile_header_dp_button"),
      )

      Spacer(modifier = Modifier.width(14.dp))

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = openEditProfile)
            .padding(vertical = 2.dp)
            .testTag("profile_header_name_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Flag,
            contentDescription = null,
            tint = Color(0xFFE53935),
            modifier = Modifier.size(17.dp),
          )
          Text(
            text = displayName,
            style = MaterialTheme.typography.titleLarge,
            fontSize = 20.sp,
            color = Color(0xFF171A23),
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Icon(
            imageVector = Icons.Filled.Flag,
            contentDescription = null,
            tint = Color(0xFFE53935),
            modifier = Modifier.size(17.dp),
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            color = Color(0xFFE9EDF5),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .clickable(onClick = copyIdAction),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "ID:$numericId",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF70788B),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("profile_numeric_id"),
              )
              Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "ID कॉपी करें",
                tint = Color(0xFF70788B),
                modifier = Modifier
                  .size(13.dp)
                  .testTag("copy_own_id_button"),
              )
            }
          }
          if (svipStatus.activeLevel > 0) {
            SvipBadgePill(
              svipLevel = svipStatus.activeLevel,
              badgeUrl = SwarUserIdentity.resolvedSvipBadgeUrl(svipStatus.activeLevel, svipConfigs),
              modifier = Modifier.clickable { showSvipDialog = true },
            )
          }
        }
      }

      IconButton(
        onClick = openEditProfile,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("edit_profile_switch_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Edit,
          contentDescription = "प्रोफ़ाइल संपादित करें",
          tint = Color(0xFF4C3585),
          modifier = Modifier.size(22.dp),
        )
      }
    }

    // Stats Row (अनुसरण करना | प्रशंसक) + Golden Winged Family/Club Crest on Right
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .clickable {
              activeFeatureInfo = ProfileInfoPayload(
                title = "अनुसरण (Following)",
                highlight = "क्लब बैज: $clubTag",
                description = "रूम में किसी भी सदस्य की प्रोफ़ाइल खोलकर आप उनसे जुड़ सकते हैं और निजी संदेश भेज सकते हैं।",
              )
            }
            .padding(vertical = 6.dp),
        ) {
          Text(
            text = "0",
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFF171A23),
            fontWeight = FontWeight.ExtraBold,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "अनुसरण करना",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF8B92A5),
          )
        }

        Box(
          modifier = Modifier
            .width(1.dp)
            .height(24.dp)
            .background(Color(0xFFDDE2EC))
        )

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .clickable {
              activeFeatureInfo = ProfileInfoPayload(
                title = "प्रशंसक (Fans)",
                highlight = "स्तर: Lv.${levelInfo.level} • ${levelInfo.title}",
                description = "रूम में होस्टिंग, बातचीत और गिफ्टिंग से आपके प्रशंसक और लोकप्रियता तेजी से बढ़ती है।",
              )
            }
            .padding(vertical = 6.dp),
        ) {
          Text(
            text = "0",
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFF171A23),
            fontWeight = FontWeight.ExtraBold,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "प्रशंसक",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF8B92A5),
          )
        }
      }

      Spacer(modifier = Modifier.width(16.dp))

      FamilyCrestEmblem(
        clubTag = clubTag,
        onClick = openEditProfile,
      )
    }

    // Unlocked Level Achievement Badges Line near top of Profile ("जितना लेवल खुलता जाएगा वह प्रोफाइल के ऊपर की लाइन पर दिखे")
    UnlockedProfileBadgesLine(
      userLevel = levelInfo.level,
      levelConfigs = levelConfigs,
      onOpenLevelCards = {
        levelDialogInitialTab = 0
        showLevelDialog = true
      },
    )

    if (activeCpLink != null) {
      JointCpProfileCard(
        cp = activeCpLink,
        focusUid = profile?.userId.orEmpty(),
        darkSurface = false,
        modifier = Modifier
          .clickable { showCpPartnerDialog = true }
          .testTag("profile_joint_cp_banner"),
      )
    }

    // Two Vibrant Side-by-Side Feature Cards: वॉलेट (Wallet) & स्टोर (Store)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      WalletGradientCard(
        coins = coins,
        onClick = { showWalletDialog = true },
        modifier = Modifier.weight(1f),
      )
      StoreGradientCard(
        diamonds = diamonds,
        onClick = { showStoreDialog = true },
        modifier = Modifier.weight(1f),
      )
    }

    // Main Pure-White Rounded Menu List Card (Matching Reference Screenshot Rows)
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color.White,
      shadowElevation = 1.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        ProfileMenuRow(
          title = "सिक्के प्राप्त करने के लिए आमंत्रित करें",
          icon = Icons.Filled.MonetizationOn,
          iconTint = Color.White,
          iconBgColor = Color(0xFFFFA726),
          onClick = {
            val inviteText = "SwarRoom पर मेरे लाइव वॉइस रूम से जुड़ें! मेरी ID: $numericId"
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("SwarRoom Invite", inviteText))
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_TEXT, inviteText)
            }
            runCatching {
              context.startActivity(Intent.createChooser(shareIntent, "दोस्तों को आमंत्रित करें"))
            }.onFailure {
              Toast.makeText(context, "आमंत्रण कॉपी हो गया!", Toast.LENGTH_SHORT).show()
            }
          },
        )
        MenuHairlineDivider()

        ProfileMenuRow(
          title = "लव हाउस",
          icon = Icons.Filled.Home,
          iconTint = Color.White,
          iconBgColor = Color(0xFF7B6BFF),
          trailingText = if (activeCpLevel > 0) "मुख्य कार्ड Lv.$activeCpLevel" else "मुख्य कार्ड देखें",
          onClick = { showLoveHouseDialog = true },
          modifier = Modifier.testTag("profile_love_house_row"),
        )
        MenuHairlineDivider()

        val cpBadgeText = when {
          incomingCpRequests.isNotEmpty() -> "🔔 ${incomingCpRequests.size} नया"
          activeCpLink != null -> {
            val cpInfo = SwarUserIdentity.cpLevelInfoFor(activeCpLink.cpXp, activeCpLink.acceptedAtMs)
            "CP Lv.${cpInfo.level}"
          }
          outgoingCpRequests.isNotEmpty() -> "प्रतीक्षारत"
          else -> "1–20 कार्ड्स"
        }
        ProfileMenuRow(
          title = "CP स्तर • 1–20 कार्ड्स",
          icon = Icons.Filled.Favorite,
          iconTint = Color.White,
          iconBgColor = Color(0xFFFF4081),
          showNewBadge = incomingCpRequests.isNotEmpty(),
          trailingText = cpBadgeText,
          onClick = { showCpLevelCardsDialog = true },
          modifier = Modifier.testTag("profile_cp_row"),
        )
        MenuHairlineDivider()

        ProfileMenuRow(
          title = "बैगपैक",
          icon = Icons.Filled.Backpack,
          iconTint = Color.White,
          iconBgColor = Color(0xFF29B6F6),
          trailingText = "$unlockedBagItemCount आइटम",
          onClick = { showBackpackDialog = true },
          modifier = Modifier.testTag("profile_backpack_row"),
        )
        MenuHairlineDivider()

        val totalReceivedGiftQty = remember(receivedGifts) {
          receivedGifts.sumOf { it.quantity.coerceAtLeast(1L) }
        }
        ProfileMenuRow(
          title = "पदक",
          icon = Icons.Filled.MilitaryTech,
          iconTint = Color.White,
          iconBgColor = Color(0xFFFF9800),
          trailingText = if (totalReceivedGiftQty > 0L) {
            "${SwarUserIdentity.formatIndianNumber(totalReceivedGiftQty)} गिफ्ट"
          } else {
            "गिफ्ट देखें"
          },
          onClick = { showMedalDialog = true },
          modifier = Modifier.testTag("profile_medal_row"),
        )
        MenuHairlineDivider()

        ProfileMenuRow(
          title = "स्तर",
          icon = Icons.Filled.Shield,
          iconTint = Color.White,
          iconBgColor = Color(0xFF4CD964),
          trailingContent = {
            GoldenWingedLevelBadge(level = levelInfo.level)
          },
          onClick = {
            levelDialogInitialTab = 0
            showLevelDialog = true
          },
          modifier = Modifier.testTag("profile_level_row"),
        )
        MenuHairlineDivider()

        ProfileMenuRow(
          title = "SVIP",
          icon = Icons.Filled.Diamond,
          iconTint = Color.White,
          iconBgColor = Color(0xFF8E54E9),
          trailingText = if (svipStatus.activeLevel > 0) "${svipStatus.daysRemaining} दिन" else "अनलॉक करें",
          trailingContent = if (svipStatus.activeLevel > 0) {
            {
              SvipBadgePill(
                svipLevel = svipStatus.activeLevel,
                badgeUrl = SwarUserIdentity.resolvedSvipBadgeUrl(svipStatus.activeLevel, svipConfigs),
              )
            }
          } else null,
          onClick = { showSvipDialog = true },
          modifier = Modifier.testTag("profile_svip_row"),
        )
      }
    }

    // Second Pure-White Card: भाषा, प्रोफ़ाइल संपादन, और खाता क्रिया
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color.White,
      shadowElevation = 1.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        ProfileMenuRow(
          title = "भाषा",
          icon = Icons.Filled.Language,
          iconTint = Color(0xFF1E2230),
          iconBgColor = Color(0xFFEDF1F7),
          trailingText = selectedLanguage,
          onClick = { showLanguageDialog = true },
        )
        MenuHairlineDivider()
        ProfileMenuRow(
          title = "ऐप अपडेट (GitHub)",
          icon = Icons.Filled.SystemUpdate,
          iconTint = Color(0xFF006CB5),
          iconBgColor = Color(0xFFE1F3FF),
          showNewBadge = appUpdateInfo?.hasUpdate == true,
          trailingText = if (appUpdateInfo?.hasUpdate == true) {
            appUpdateInfo.latestVersionTag
          } else {
            "v${BuildConfig.VERSION_NAME}"
          },
          onClick = { showUpdateCenterDialog = true },
          modifier = Modifier.testTag("profile_app_update_row"),
        )
        MenuHairlineDivider()
        ProfileMenuRow(
          title = "ब्लॉक किए गए यूज़र",
          icon = Icons.Filled.Block,
          iconTint = SwarCoral,
          iconBgColor = Color(0xFFFFEBEE),
          trailingText = "${blockedUsers.size}",
          onClick = { showBlockedUsersDialog = true },
          modifier = Modifier.testTag("profile_blocked_users_row"),
        )
        if (isAdminUser) {
          MenuHairlineDivider()
          ProfileMenuRow(
            title = "यूज़र एक्टिविटी और ऑडिट (7 माह)",
            icon = Icons.Filled.AdminPanelSettings,
            iconTint = Color.White,
            iconBgColor = Color(0xFF4C3585),
            showNewBadge = true,
            trailingText = "${adminAuditProfiles.size} यूज़र्स",
            onClick = {
              onPurgeExpiredAuditLogs()
              showAdminAuditDialog = true
            },
            modifier = Modifier.testTag("profile_admin_audit_row"),
          )
        } else if (isRechargeAgent) {
          MenuHairlineDivider()
          ProfileMenuRow(
            title = "रिचार्ज एजेंट पैनल (सिर्फ रिचार्ज)",
            icon = Icons.Filled.AccountBalanceWallet,
            iconTint = Color.White,
            iconBgColor = Color(0xFF0077B6),
            showNewBadge = true,
            trailingText = "ID रिचार्ज",
            onClick = { showRechargeAgentDialog = true },
            modifier = Modifier.testTag("profile_recharge_agent_row"),
          )
        }
      }
    }

    if (!isSupabaseConfigured) {
      SupabaseConfigNoticeCard(isConfigured = false)
    }

    if (isSignedIn) {
      Button(
        onClick = onSignOut,
        colors = ButtonDefaults.buttonColors(containerColor = SwarCoral, contentColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("sign_out_button"),
      ) {
        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("साइन आउट करें", fontWeight = FontWeight.Bold)
      }
    } else if (onSignInClick != null) {
      Button(
        onClick = onSignInClick,
        enabled = !isSigningIn,
        colors = ButtonDefaults.buttonColors(containerColor = SwarCyan, contentColor = SwarDeepNight),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("profile_google_sign_in_button"),
      ) {
        if (isSigningIn) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = SwarDeepNight)
        } else {
          Text("Google से साइन इन करें", fontWeight = FontWeight.Bold)
        }
      }
    }
  }

  if (showEditDialog && profile != null) {
    EditProfileDialog(
      profile = profile,
      activeFrameUrl = activeFrameUrl,
      isUploadingMedia = isUploadingMedia,
      onDismiss = { showEditDialog = false },
      onSave = { name, handle, bio, gender, club, pendingAvatarUri ->
        if (onUpdateProfileWithAvatar != null) {
          onUpdateProfileWithAvatar(name, handle, bio, gender, club, pendingAvatarUri)
        } else {
          pendingAvatarUri?.let(onUploadAvatarDp)
          onUpdateProfile(name, handle, bio, gender, club)
        }
        showEditDialog = false
      },
    )
  }

  if (showWalletDialog) {
    GoogleWalletRechargeDialog(
      currentCoins = coins,
      userNumericId = numericId,
      isAdminDirectCreditMode = false,
      isProcessing = isRechargingCoins,
      onSelectPack = {},
      onDismiss = { showWalletDialog = false },
      isUploadingScreenshot = isUploadingRechargeScreenshot,
      lastUploadedScreenshotUrl = lastUploadedReceiptUrl,
      onUploadPaymentScreenshot = onUploadPaymentScreenshot,
    )
  }

  if (showStoreDialog) {
    SwarStoreDialog(
      coins = coins,
      gifts = giftCatalog,
      diamonds = diamonds,
      isExchangingDiamonds = isExchangingDiamonds,
      lastExchangeResult = lastDiamondExchange,
      onExchangeDiamonds = onExchangeDiamonds,
      onDismiss = {
        showStoreDialog = false
        onClearLastDiamondExchange()
      },
    )
  }

  if (showMedalDialog) {
    ReceivedGiftsMedalDialog(
      recipientName = displayName,
      receivedGifts = receivedGifts,
      giftCatalog = giftCatalog,
      onDismiss = { showMedalDialog = false },
    )
  }

  if (showBackpackDialog) {
    ProfileBackpackDialog(
      levelInfo = levelInfo,
      levelConfigs = levelConfigs,
      sampleAvatarUrl = profile?.avatarUrl.orEmpty(),
      sampleDisplayName = displayName,
      equippedFrameLevel = profile?.equippedFrameLevel ?: -1L,
      equippedTypingLevel = profile?.equippedTypingLevel ?: -1L,
      equippedEntryVideoLevel = profile?.equippedEntryVideoLevel ?: -1L,
      onEquipCosmetic = onEquipCosmetic,
      isEntryVideoMuted = isEntryVideoMuted,
      onToggleEntryVideoMuted = onToggleEntryVideoMuted,
      onOpenLevelCards = {
        levelDialogInitialTab = 0
        showLevelDialog = true
      },
      awardedRocketFrames = profile?.awardedRocketFrames.orEmpty(),
      equippedRocketFrameLevel = profile?.equippedRocketFrameLevel ?: 0L,
      onEquipRocketFrame = onEquipRocketFrame,
      svipLevel = svipStatus.activeLevel,
      svipConfigs = svipConfigs,
      cpLevel = activeCpLevel,
      cpLevelConfigs = cpLevelConfigs,
      cpPartnerName = activeCpPartnerName,
      equippedCpFrameLevel = profile?.equippedCpFrameLevel ?: -1L,
      equippedCpTypingLevel = profile?.equippedCpTypingLevel ?: -1L,
      equippedCpEntryVideoLevel = profile?.equippedCpEntryVideoLevel ?: -1L,
      onEquipCpCosmetic = onEquipCpCosmetic,
      onDismiss = { showBackpackDialog = false },
    )
  }

  if (showLevelDialog) {
    LevelDetailsDialog(
      levelInfo = levelInfo,
      coins = effectiveHp,
      onDismiss = { showLevelDialog = false },
      levelConfigs = levelConfigs,
      claimedTiers = claimedLevelTiers,
      isAdminUser = isAdminUser,
      isUploadingMedia = isUploadingMedia,
      sampleAvatarUrl = profile?.avatarUrl.orEmpty(),
      sampleDisplayName = displayName,
      onSaveTierConfig = onSaveLevelTierConfig,
      onClaimTierReward = onClaimLevelTierReward,
      initialTab = levelDialogInitialTab,
      equippedFrameLevel = profile?.equippedFrameLevel ?: -1L,
      equippedTypingLevel = profile?.equippedTypingLevel ?: -1L,
      equippedEntryVideoLevel = profile?.equippedEntryVideoLevel ?: -1L,
      onEquipCosmetic = onEquipCosmetic,
      isEntryVideoMuted = isEntryVideoMuted,
      onToggleEntryVideoMuted = onToggleEntryVideoMuted,
    )
  }

  if (showLanguageDialog) {
    LanguageSelectionDialog(
      currentLanguage = selectedLanguage,
      onSelect = {
        selectedLanguage = it
        showLanguageDialog = false
      },
      onDismiss = { showLanguageDialog = false },
    )
  }

  if (showBlockedUsersDialog) {
    BlockedUsersListDialog(
      blockedUsers = blockedUsers,
      onUnblock = onUnblockUser,
      onDismiss = { showBlockedUsersDialog = false },
    )
  }

  val featureInfo = activeFeatureInfo
  if (featureInfo != null) {
    ProfileFeatureInfoDialog(
      title = featureInfo.title,
      highlightBadge = featureInfo.highlight,
      description = featureInfo.description,
      onDismiss = { activeFeatureInfo = null },
    )
  }

  if (showUpdateCenterDialog) {
    AppUpdateCenterDialog(
      currentVersionName = BuildConfig.VERSION_NAME,
      currentVersionCode = BuildConfig.VERSION_CODE,
      configuredGithubRepo = configuredGithubRepo,
      appUpdateInfo = appUpdateInfo,
      isCheckingUpdate = isCheckingUpdate,
      updateCheckError = updateCheckError,
      isAdminUser = isAdminUser,
      onCheckForUpdate = onCheckForAppUpdate,
      onSaveGithubRepoLink = onSaveGithubRepoLink,
      onDismiss = { showUpdateCenterDialog = false },
    )
  }

  if (showAdminAuditDialog && isAdminUser) {
    AdminUserAuditDialog(
      auditProfiles = adminAuditProfiles,
      activityLogs = adminActivityLogs,
      isPurgingExpired = isPurgingExpiredLogs,
      onPurgeExpiredLogs = onPurgeExpiredAuditLogs,
      onToggleUserBlock = onToggleUserBlockByAdmin,
      onDismiss = { showAdminAuditDialog = false },
      isGrantingCoins = isGrantingAdminCoins,
      lastCoinGrantSummary = lastAdminCoinGrant,
      onLookupCoinTargetById = onLookupAdminCoinTarget,
      onGrantCoinsById = onGrantAdminCoinsById,
      isUpdatingLevel = isUpdatingAdminLevel,
      lastLevelUpdateSummary = lastAdminLevelUpdate,
      onSetLevelById = onSetAdminUserLevelById,
      currentAdminUid = profile?.userId.orEmpty(),
      isResettingTestData = isResettingTestData,
      onResetAllTestData = {
        onResetAllTestData()
        showAdminAuditDialog = false
      },
      onDeleteSingleUser = onDeleteSingleUser,
      isRecordingSvipRecharge = isRecordingSvipRecharge,
      onRecordSvipRechargeById = onRecordSvipRechargeById,
      onRechargeWalletPackById = { id, pack ->
        if (onAdminRechargeWalletPackById != null) {
          onAdminRechargeWalletPackById(id, pack)
        } else {
          onGrantAdminCoinsById(id, pack.coins.toString())
        }
      },
      rechargeReceipts = adminRechargeReceipts,
      onUpdateReceiptStatus = onUpdateRechargeReceiptStatus,
      onDeleteReceipt = onDeleteRechargeReceipt,
      rechargeAgents = rechargeAgents,
      isUpdatingRechargeAgent = isUpdatingRechargeAgent,
      onGrantRechargeAgentById = onGrantRechargeAgentById,
      onRevokeRechargeAgent = onRevokeRechargeAgent,
    )
  }

  if (showRechargeAgentDialog && !isAdminUser && isRechargeAgent) {
    com.example.ui.components.RechargeAgentOnlyDialog(
      isGrantingCoins = isGrantingAdminCoins,
      isRecordingSvipRecharge = isRecordingSvipRecharge,
      lastCoinGrantSummary = lastAdminCoinGrant,
      onLookupCoinTargetById = onLookupAdminCoinTarget,
      onGrantCoinsById = onGrantAdminCoinsById,
      onRecordSvipRechargeById = onRecordSvipRechargeById,
      onAdminRechargeWalletPack = { id, pack ->
        if (onAdminRechargeWalletPackById != null) {
          onAdminRechargeWalletPackById(id, pack)
        } else {
          onGrantAdminCoinsById(id, pack.coins.toString())
        }
      },
      onDismiss = { showRechargeAgentDialog = false },
    )
  }

  if (showSvipDialog) {
    SvipScreenDialog(
      profile = profile,
      numericId = numericId,
      svipRecharges = svipRecharges,
      isAdminUser = isAdminUser,
      isClaimingReward = isClaimingSvipReward,
      isRecordingRecharge = isRecordingSvipRecharge,
      onClaimGoldReward = onClaimSvipReward,
      onAdminCreditInrRecharge = onRecordSvipRechargeById,
      svipConfigs = svipConfigs,
      isUploadingMedia = isUploadingMedia,
      onSaveSvipTierConfig = onSaveSvipTierConfig,
      onDismiss = { showSvipDialog = false },
    )
  }

  if (showCpPartnerDialog) {
    CpPartnerDialog(
      currentUserId = profile?.userId.orEmpty(),
      currentDisplayName = displayName,
      currentAvatarUrl = profile?.avatarUrl.orEmpty(),
      activeCpLink = activeCpLink,
      incomingRequests = incomingCpRequests,
      outgoingRequests = outgoingCpRequests,
      isSubmitting = isSubmittingCpAction,
      onGenerateSyncOwnId = onGenerateSyncOwnCpId,
      onSendRequestById = onSendCpRequestById,
      onAcceptRequest = onAcceptCpRequest,
      onDeclineOrBreak = onDeclineOrBreakCp,
      onOpenCpLevelCards = {
        showCpPartnerDialog = false
        showCpLevelCardsDialog = true
      },
      onDismiss = { showCpPartnerDialog = false },
      currentUserEmail = currentUserEmail,
    )
  }

  if (showCpLevelCardsDialog) {
    CpLevelCardsShowcaseDialog(
      currentUserId = profile?.userId.orEmpty(),
      activeCpLink = activeCpLink,
      cpLevelConfigs = cpLevelConfigs,
      isAdminUser = isAdminUser,
      isUploadingMedia = isUploadingMedia,
      sampleAvatarUrl = profile?.avatarUrl.orEmpty(),
      sampleDisplayName = displayName,
      equippedCpFrameLevel = profile?.equippedCpFrameLevel ?: -1L,
      equippedCpTypingLevel = profile?.equippedCpTypingLevel ?: -1L,
      equippedCpEntryVideoLevel = profile?.equippedCpEntryVideoLevel ?: -1L,
      equippedCpCollisionLevel = profile?.equippedCpCollisionLevel ?: -1L,
      onEquipCpCosmetic = onEquipCpCosmetic,
      onSaveCpTierConfig = onSaveCpTierConfig,
      isEntryVideoMuted = isEntryVideoMuted,
      onToggleEntryVideoMuted = onToggleEntryVideoMuted,
      unlockedOnly = false,
      onOpenPartnerHub = {
        showCpLevelCardsDialog = false
        showCpPartnerDialog = true
      },
      onDismiss = { showCpLevelCardsDialog = false },
    )
  }

  if (showLoveHouseDialog) {
    CpLevelCardsShowcaseDialog(
      currentUserId = profile?.userId.orEmpty(),
      activeCpLink = activeCpLink,
      cpLevelConfigs = cpLevelConfigs,
      isAdminUser = isAdminUser,
      isUploadingMedia = isUploadingMedia,
      sampleAvatarUrl = profile?.avatarUrl.orEmpty(),
      sampleDisplayName = displayName,
      equippedCpFrameLevel = profile?.equippedCpFrameLevel ?: -1L,
      equippedCpTypingLevel = profile?.equippedCpTypingLevel ?: -1L,
      equippedCpEntryVideoLevel = profile?.equippedCpEntryVideoLevel ?: -1L,
      equippedCpCollisionLevel = profile?.equippedCpCollisionLevel ?: -1L,
      onEquipCpCosmetic = onEquipCpCosmetic,
      onSaveCpTierConfig = onSaveCpTierConfig,
      isEntryVideoMuted = isEntryVideoMuted,
      onToggleEntryVideoMuted = onToggleEntryVideoMuted,
      unlockedOnly = true,
      onOpenPartnerHub = {
        showLoveHouseDialog = false
        showCpPartnerDialog = true
      },
      onDismiss = { showLoveHouseDialog = false },
    )
  }
}

@Composable
private fun MenuHairlineDivider() {
  HorizontalDivider(
    modifier = Modifier.padding(start = 60.dp, end = 16.dp),
    thickness = 0.6.dp,
    color = Color(0xFFF0F2F7),
  )
}

@Composable
private fun EditProfileDialog(
  profile: UserProfile,
  activeFrameUrl: String,
  isUploadingMedia: Boolean,
  onDismiss: () -> Unit,
  onSave: (
    displayName: String,
    handle: String,
    bio: String,
    gender: String,
    clubTag: String,
    pendingAvatarUri: Uri?,
  ) -> Unit,
) {
  var name by remember(profile.userId, profile.displayName) { mutableStateOf(profile.displayName) }
  var handle by remember(profile.userId, profile.handle) { mutableStateOf(profile.handle) }
  var bio by remember(profile.userId, profile.bio) { mutableStateOf(profile.bio) }
  var gender by remember(profile.userId, profile.gender) { mutableStateOf(profile.gender) }
  var clubTag by remember(profile.userId, profile.clubTag) { mutableStateOf(profile.clubTag) }
  var pendingAvatarUri by remember(profile.userId) { mutableStateOf<Uri?>(null) }
  var showMoreDetails by remember { mutableStateOf(false) }

  val dialogDpPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = { uri ->
      if (uri != null) {
        pendingAvatarUri = uri
      }
    },
  )

  val trimmedName = name.trim()
  val launchPicker: () -> Unit = {
    dialogDpPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = Color.White,
      shadowElevation = 10.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 420.dp)
        .testTag("edit_profile_dialog"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
      ) {
        // Gradient Header Banner
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              Brush.horizontalGradient(
                colors = listOf(Color(0xFF4C3585), SwarCyan),
              )
            )
            .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "प्रोफ़ाइल संपादित करें",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
              )
              Text(
                text = "ऊपर DP लगाएं और नीचे नाम लिखकर सबमिट करें",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.88f),
              )
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "बंद करें",
                tint = Color.White,
              )
            }
          }
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // TOP: Profile DP Preview + Picker Button
          Box(
            contentAlignment = Alignment.BottomEnd,
            modifier = Modifier
              .clickable(onClick = launchPicker)
              .testTag("edit_profile_dp_preview"),
          ) {
            if (pendingAvatarUri != null) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(96.dp)
                  .clip(CircleShape)
                  .border(3.dp, SwarCyan, CircleShape),
              ) {
                AsyncImage(
                  model = pendingAvatarUri,
                  contentDescription = "चुनी गई नई प्रोफ़ाइल DP",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                )
              }
            } else {
              FramedUserAvatar(
                url = profile.avatarUrl,
                name = trimmedName.ifBlank { profile.displayName },
                avatarSize = 94.dp,
                frameUrl = activeFrameUrl,
                borderColor = if (activeFrameUrl.isNotBlank()) SwarGold else Color(0xFFDDE3EE),
                borderWidth = 2.5.dp,
              )
            }

            Surface(
              onClick = launchPicker,
              shape = CircleShape,
              color = SwarCyan,
              shadowElevation = 3.dp,
              modifier = Modifier
                .size(32.dp)
                .border(2.dp, Color.White, CircleShape),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Filled.CameraAlt,
                  contentDescription = "गैलरी से DP चुनें",
                  tint = SwarDeepNight,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }

          if (pendingAvatarUri != null) {
            Surface(
              color = Color(0xFFE8F5E9),
              shape = RoundedCornerShape(16.dp),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = null,
                  tint = Color(0xFF2E7D32),
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = "नई DP चुनी गई (सबमिट पर सेव होगी)",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color(0xFF1B5E20),
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }

          FilledTonalButton(
            onClick = launchPicker,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("edit_profile_dp_picker_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.CameraAlt,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = if (pendingAvatarUri != null) "दूसरी DP चुनें" else "प्रोफ़ाइल DP लगाएं / बदलें",
              fontWeight = FontWeight.Bold,
            )
          }

          HorizontalDivider(color = Color(0xFFEEF1F6))

          // BELOW DP: Name Input
          OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(40) },
            label = { Text("प्रोफ़ाइल नाम *") },
            placeholder = { Text("अपना नाम लिखें") },
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = Color(0xFF4C3585),
              )
            },
            isError = trimmedName.isEmpty(),
            supportingText = {
              Text(
                text = if (trimmedName.isEmpty()) "कृपया अपना नाम लिखें" else "${trimmedName.length}/40 अक्षर",
              )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("edit_profile_name_input"),
          )

          // Optional Secondary Details Toggle
          Surface(
            onClick = { showMoreDetails = !showMoreDetails },
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF6F7FB),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("edit_profile_more_toggle"),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "अतिरिक्त विवरण (हैंडल, बायो, बैज, लिंग)",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF4A5165),
                fontWeight = FontWeight.SemiBold,
              )
              Icon(
                imageVector = if (showMoreDetails) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (showMoreDetails) "छुपाएं" else "खोलें",
                tint = Color(0xFF4A5165),
              )
            }
          }

          AnimatedVisibility(visible = showMoreDetails) {
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedTextField(
                value = handle,
                onValueChange = { handle = it.take(30) },
                label = { Text("हैंडल") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
              )
              OutlinedTextField(
                value = clubTag,
                onValueChange = { clubTag = it.take(16) },
                label = { Text("क्लब / परिवार बैज") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
              )
              OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(160) },
                label = { Text("बायो") },
                maxLines = 2,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                listOf("male" to "पुरुष", "female" to "महिला", "other" to "अन्य").forEach { (key, label) ->
                  FilterChip(
                    selected = gender == key,
                    onClick = { gender = key },
                    label = { Text(label) },
                  )
                }
              }
            }
          }

          // BOTTOM: Cancel + Submit Buttons
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextButton(
              onClick = onDismiss,
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("edit_profile_cancel_button"),
            ) {
              Text("रद्द करें", fontWeight = FontWeight.SemiBold)
            }
            Button(
              onClick = {
                if (trimmedName.isNotEmpty()) {
                  onSave(trimmedName, handle, bio, gender, clubTag, pendingAvatarUri)
                }
              },
              enabled = trimmedName.isNotEmpty() && !isUploadingMedia,
              colors = ButtonDefaults.buttonColors(
                containerColor = SwarCyan,
                contentColor = SwarDeepNight,
              ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1.6f)
                .heightIn(min = 48.dp)
                .testTag("edit_profile_submit_button"),
            ) {
              if (isUploadingMedia) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = SwarDeepNight,
                )
                Spacer(modifier = Modifier.width(8.dp))
              }
              Text(
                text = "सबमिट करें",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
              )
            }
          }
        }
      }
    }
  }
}
