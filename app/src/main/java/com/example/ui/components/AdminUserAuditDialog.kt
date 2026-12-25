package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.AdminCoinGrantSummary
import com.example.data.model.AdminLevelUpdateSummary
import com.example.data.model.RechargeScreenshotReceipt
import com.example.data.model.SvipSystem
import com.example.data.model.SwarUserIdentity
import com.example.data.model.UserActivityLog
import com.example.data.model.UserAuditProfile
import com.example.data.model.WalletRechargePack
import com.example.data.repository.AuditDateLocationHelper
import com.example.ui.theme.SwarCoral
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarDeepNight
import com.example.ui.theme.SwarGold
import com.example.ui.theme.SwarMint
import com.example.ui.theme.SwarStageIndigo

internal data class AuditUserSummary(
  val userId: String,
  val numericId: String,
  val displayName: String,
  val userEmail: String,
  val avatarUrl: String,
  val dobIso: String,
  val ageYears: Long,
  val locationLabel: String,
  val locationLat: Double,
  val locationLng: Double,
  val locationStatus: String,
  val isBlockedByAdmin: Boolean,
  val firstLoginMs: Long,
  val totalRoomSeconds: Long,
  val roomVisits: List<UserActivityLog>,
  val roomChats: List<UserActivityLog>,
  val inboxLogs: List<UserActivityLog>,
  val inboxMediaCount: Int,
)

internal fun consolidateAuditUserSummaries(
  auditProfiles: List<UserAuditProfile>,
  allActivityLogs: List<UserActivityLog>,
  dateFilteredLogs: List<UserActivityLog>,
): List<AuditUserSummary> {
  val profilesByUid = auditProfiles.filter { it.userId.isNotBlank() }.associateBy { it.userId }
  val allLogsByUid = allActivityLogs.filter { it.userId.isNotBlank() }.groupBy { it.userId }
  val filteredLogsByUid = dateFilteredLogs.filter { it.userId.isNotBlank() }.groupBy { it.userId }
  val allUids = (profilesByUid.keys + allLogsByUid.keys).filter { it.isNotBlank() }.distinct()

  fun emailForUid(uid: String): String {
    val fromProfile = profilesByUid[uid]?.userEmail.orEmpty()
    val fromLog = allLogsByUid[uid].orEmpty().firstOrNull { it.userEmail.isNotBlank() }?.userEmail.orEmpty()
    return SwarUserIdentity.normalizeEmail(fromProfile.ifBlank { fromLog })
  }

  val groupedUids = allUids.groupBy { uid ->
    val normEmail = emailForUid(uid)
    if (SwarUserIdentity.isValidNormalizedEmail(normEmail)) "email:$normEmail" else "uid:$uid"
  }

  return groupedUids.map { (groupKey, uidsInGroup) ->
    val groupProfiles = uidsInGroup.mapNotNull { profilesByUid[it] }
    val primaryProfile = groupProfiles.sortedWith(
      compareByDescending<UserAuditProfile> { it.onboardingCompleted }
        .thenByDescending { it.locationStatus == "captured" }
        .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
        .thenByDescending { it.firstLoginAt?.toDate()?.time ?: 0L }
    ).firstOrNull()
    val primaryUid = primaryProfile?.userId?.ifBlank { null } ?: uidsInGroup.first()
    val canonicalEmail = if (groupKey.startsWith("email:")) groupKey.removePrefix("email:") else ""

    val allGroupLogs = uidsInGroup.flatMap { allLogsByUid[it].orEmpty() }
    val logs = uidsInGroup.flatMap { filteredLogsByUid[it].orEmpty() }
      .sortedByDescending { maxOf(it.enteredAtMs, it.createdAt?.toDate()?.time ?: 0L) }
    val visits = logs.filter { it.activityType == "room_visit" }
    val roomChats = logs.filter { it.activityType == "room_chat" }
    val inbox = logs.filter { it.activityType == "inbox_chat" || it.activityType == "inbox_media" }
    val mediaCount = inbox.count { it.activityType == "inbox_media" || it.mediaUrl.isNotBlank() }

    val fallbackLog = allGroupLogs.firstOrNull()
    val bestNumericId = if (groupProfiles.size <= 1 && !primaryProfile?.numericId.isNullOrBlank()) {
      primaryProfile!!.numericId
    } else if (SwarUserIdentity.isValidNormalizedEmail(canonicalEmail)) {
      SwarUserIdentity.numericIdForAccount(primaryUid, canonicalEmail)
    } else {
      primaryProfile?.numericId?.ifBlank { SwarUserIdentity.numericIdForUid(primaryUid) }
        ?: fallbackLog?.numericId?.ifBlank { SwarUserIdentity.numericIdForUid(primaryUid) }
        ?: SwarUserIdentity.numericIdForUid(primaryUid)
    }

    val bestLocProfile = groupProfiles.firstOrNull {
      it.locationStatus == "captured" && it.locationLabel.isNotBlank()
    } ?: primaryProfile
    val bestDobProfile = groupProfiles.firstOrNull { it.dobIso.isNotBlank() && it.ageYears >= 18L }
      ?: groupProfiles.firstOrNull { it.dobIso.isNotBlank() }
      ?: primaryProfile

    AuditUserSummary(
      userId = primaryUid,
      numericId = bestNumericId,
      displayName = primaryProfile?.displayName?.ifBlank { fallbackLog?.userName ?: "Swar User" }
        ?: fallbackLog?.userName?.ifBlank { "Swar User" }
        ?: "Swar User",
      userEmail = canonicalEmail.ifBlank {
        primaryProfile?.userEmail?.ifBlank { fallbackLog?.userEmail.orEmpty() }
          ?: fallbackLog?.userEmail.orEmpty()
      },
      avatarUrl = primaryProfile?.avatarUrl?.ifBlank { fallbackLog?.userAvatarUrl.orEmpty() }
        ?: fallbackLog?.userAvatarUrl.orEmpty(),
      dobIso = bestDobProfile?.dobIso.orEmpty(),
      ageYears = bestDobProfile?.ageYears ?: 0L,
      locationLabel = bestLocProfile?.locationLabel.orEmpty(),
      locationLat = bestLocProfile?.locationLat ?: 0.0,
      locationLng = bestLocProfile?.locationLng ?: 0.0,
      locationStatus = bestLocProfile?.locationStatus ?: "pending",
      isBlockedByAdmin = groupProfiles.any { it.isBlockedByAdmin },
      firstLoginMs = groupProfiles.mapNotNull { it.firstLoginAt?.toDate()?.time }.minOrNull() ?: 0L,
      totalRoomSeconds = visits.sumOf { it.durationSeconds.coerceAtLeast(0L) },
      roomVisits = visits,
      roomChats = roomChats,
      inboxLogs = inbox,
      inboxMediaCount = mediaCount,
    )
  }.sortedWith(
    compareByDescending<AuditUserSummary> {
      it.totalRoomSeconds + (it.roomChats.size * 10L) + (it.inboxLogs.size * 10L)
    }.thenByDescending { it.firstLoginMs }
  )
}

private data class InboxFriendSummary(
  val targetUid: String,
  val targetNumericId: String,
  val targetName: String,
  val textCount: Int,
  val mediaCount: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUserAuditDialog(
  auditProfiles: List<UserAuditProfile>,
  activityLogs: List<UserActivityLog>,
  isPurgingExpired: Boolean,
  onPurgeExpiredLogs: () -> Unit,
  onToggleUserBlock: (targetUid: String, targetName: String, blocked: Boolean) -> Unit,
  onDismiss: () -> Unit,
  isGrantingCoins: Boolean = false,
  lastCoinGrantSummary: AdminCoinGrantSummary? = null,
  onLookupCoinTargetById: (String) -> Unit = {},
  onGrantCoinsById: (numericId: String, amountText: String) -> Unit = { _, _ -> },
  isUpdatingLevel: Boolean = false,
  lastLevelUpdateSummary: AdminLevelUpdateSummary? = null,
  onSetLevelById: (numericId: String, targetLevel: Int) -> Unit = { _, _ -> },
  currentAdminUid: String = "",
  isResettingTestData: Boolean = false,
  onResetAllTestData: () -> Unit = {},
  onDeleteSingleUser: (targetUid: String, targetName: String) -> Unit = { _, _ -> },
  isRecordingSvipRecharge: Boolean = false,
  onRecordSvipRechargeById: (numericId: String, amountInrText: String, bonusCoinsText: String) -> Unit = { _, _, _ -> },
  onRechargeWalletPackById: (numericId: String, pack: WalletRechargePack) -> Unit = { id, pack ->
    onGrantCoinsById(id, pack.coins.toString())
  },
  rechargeReceipts: List<RechargeScreenshotReceipt> = emptyList(),
  onUpdateReceiptStatus: (receiptId: String, status: String) -> Unit = { _, _ -> },
  onDeleteReceipt: (RechargeScreenshotReceipt) -> Unit = {},
  rechargeAgents: List<com.example.data.model.RechargeAgentRecord> = emptyList(),
  isUpdatingRechargeAgent: Boolean = false,
  onGrantRechargeAgentById: (String) -> Unit = {},
  onRevokeRechargeAgent: (String) -> Unit = {},
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedDateKey by remember { mutableStateOf<String?>(null) }
  var showCalendarPicker by remember { mutableStateOf(false) }
  var selectedUserId by remember { mutableStateOf<String?>(null) }
  var selectedDetailTab by remember { mutableIntStateOf(0) }
  var previewImageUrl by remember { mutableStateOf<String?>(null) }
  var coinIdInput by remember { mutableStateOf("") }
  var coinAmountInput by remember { mutableStateOf("1000") }
  var showResetAllConfirmDialog by remember { mutableStateOf(false) }
  var pendingDeleteUser by remember { mutableStateOf<AuditUserSummary?>(null) }
  var rechargePacksTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

  val todayKey = remember { AuditDateLocationHelper.dateKeyFromMillis() }

  val filteredLogs = remember(activityLogs, selectedDateKey) {
    if (selectedDateKey == null) {
      activityLogs
    } else {
      activityLogs.filter { it.dateKey == selectedDateKey }
    }
  }

  val userSummaries = remember(auditProfiles, filteredLogs, activityLogs) {
    consolidateAuditUserSummaries(
      auditProfiles = auditProfiles,
      allActivityLogs = activityLogs,
      dateFilteredLogs = filteredLogs,
    )
  }

  val displayedUsers = remember(userSummaries, searchQuery, selectedDateKey) {
    val q = searchQuery.trim().lowercase()
    userSummaries.filter { u ->
      val dateOk = if (selectedDateKey == null) {
        true
      } else {
        u.roomVisits.isNotEmpty() || u.roomChats.isNotEmpty() || u.inboxLogs.isNotEmpty()
      }
      val searchOk = if (q.isBlank()) {
        true
      } else {
        u.numericId.lowercase().contains(q) ||
          u.displayName.lowercase().contains(q) ||
          u.userEmail.lowercase().contains(q) ||
          u.userId.lowercase().contains(q) ||
          u.locationLabel.lowercase().contains(q)
      }
      dateOk && searchOk
    }
  }

  val selectedUser = remember(userSummaries, selectedUserId) {
    userSummaries.firstOrNull { it.userId == selectedUserId }
  }

  Dialog(
    onDismissRequest = {
      if (selectedUser != null) {
        selectedUserId = null
      } else {
        onDismiss()
      }
    },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    if (selectedUser != null) {
      BackHandler { selectedUserId = null }
    }

    Surface(
      modifier = Modifier
        .fillMaxSize()
        .safeDrawingPadding()
        .testTag("admin_user_audit_dialog"),
      color = Color(0xFFF4F6FB),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Gradient Header
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(SwarDeepNight, SwarStageIndigo)))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (selectedUser != null) {
              IconButton(
                onClick = { selectedUserId = null },
                modifier = Modifier.testTag("audit_back_to_list_button"),
              ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "सूची पर लौटें", tint = Color.White)
              }
            }
            Column(modifier = Modifier.weight(1f).padding(start = if (selectedUser == null) 6.dp else 0.dp)) {
              Text(
                text = if (selectedUser != null) "${selectedUser.displayName} • रिपोर्ट" else "यूज़र एक्टिविटी और ऑडिट रिपोर्ट",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (selectedDateKey == null) {
                  "7 माह स्टोरेज • ऑटो-डिलीट सक्रिय (${displayedUsers.size} यूज़र्स)"
                } else {
                  "चयनित दिनांक: ${AuditDateLocationHelper.formatDateDisplayFromKey(selectedDateKey!!)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = SwarCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              onClick = { showResetAllConfirmDialog = true },
              enabled = !isResettingTestData,
              modifier = Modifier.testTag("audit_fresh_start_header_button"),
            ) {
              if (isResettingTestData) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SwarCoral)
              } else {
                Icon(
                  imageVector = Icons.Filled.RestartAlt,
                  contentDescription = "सभी टेस्ट यूज़र्स व रूम रीसेट करें",
                  tint = Color(0xFFFF8A9D),
                )
              }
            }
            IconButton(
              onClick = onPurgeExpiredLogs,
              enabled = !isPurgingExpired,
              modifier = Modifier.testTag("audit_purge_expired_button"),
            ) {
              if (isPurgingExpired) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SwarCyan)
              } else {
                Icon(
                  imageVector = Icons.Filled.DeleteSweep,
                  contentDescription = "7 महीने पुराने लॉग हटाएं",
                  tint = SwarGold,
                )
              }
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("audit_close_button"),
            ) {
              Icon(Icons.Filled.Close, contentDescription = "बंद करें", tint = Color.White)
            }
          }
        }

        // Date Filter Bar (Always visible so Admin can switch date in List or User Detail!)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilterChip(
            selected = selectedDateKey == null,
            onClick = { selectedDateKey = null },
            label = { Text("सभी (7 माह)") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = Color(0xFFE1F3FF),
              selectedLabelColor = Color(0xFF006CB5),
            ),
            modifier = Modifier.testTag("audit_filter_all"),
          )
          FilterChip(
            selected = selectedDateKey == todayKey,
            onClick = { selectedDateKey = todayKey },
            label = { Text("आज") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = Color(0xFFE1F3FF),
              selectedLabelColor = Color(0xFF006CB5),
            ),
            modifier = Modifier.testTag("audit_filter_today"),
          )
          FilterChip(
            selected = selectedDateKey != null && selectedDateKey != todayKey,
            onClick = { showCalendarPicker = true },
            leadingIcon = {
              Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = {
              Text(
                if (selectedDateKey != null && selectedDateKey != todayKey) {
                  AuditDateLocationHelper.formatDateDisplayFromKey(selectedDateKey!!)
                } else {
                  "तारीख चुनें"
                }
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = Color(0xFFE1F3FF),
              selectedLabelColor = Color(0xFF006CB5),
            ),
            modifier = Modifier.testTag("audit_filter_calendar"),
          )
        }
        HorizontalDivider(color = Color(0xFFE4E9F2))

        if (selectedUser == null) {
          // Search Bar
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("ID नंबर, नाम या Gmail से खोजें...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
              if (searchQuery.isNotBlank()) {
                IconButton(onClick = { searchQuery = "" }) {
                  Icon(Icons.Filled.Close, contentDescription = "साफ़ करें")
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("audit_search_input"),
          )

          val matchedLocalUser = remember(userSummaries, coinIdInput) {
            val clean = coinIdInput.filter { it.isDigit() }
            if (clean.length == 10) userSummaries.firstOrNull { it.numericId == clean } else null
          }
          val usersListState = rememberLazyListState()
          LaunchedEffect(searchQuery) {
            if (usersListState.firstVisibleItemIndex > 0 || usersListState.firstVisibleItemScrollOffset > 0) {
              usersListState.scrollToItem(0)
            }
          }
          val displayedReceipts = remember(rechargeReceipts, searchQuery) {
            val q = searchQuery.trim().lowercase()
            if (q.isBlank()) {
              rechargeReceipts
            } else {
              rechargeReceipts.filter { r ->
                r.numericId.lowercase().contains(q) ||
                  r.displayName.lowercase().contains(q) ||
                  r.userEmail.lowercase().contains(q) ||
                  r.packLabel.lowercase().contains(q) ||
                  r.note.lowercase().contains(q)
              }
            }
          }
          LazyColumn(
            state = usersListState,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
              .fillMaxSize()
              .testTag("audit_users_lazy_list"),
          ) {
            if (searchQuery.isBlank() || displayedReceipts.isNotEmpty()) {
              item(key = "admin_recharge_receipts_card_top") {
                AdminRechargeReceiptsCard(
                  receipts = displayedReceipts,
                  onPreviewImage = { previewImageUrl = it },
                  onFillIdAndOpenPacks = { receipt ->
                    coinIdInput = receipt.numericId
                    if (lastCoinGrantSummary?.numericId != receipt.numericId) {
                      onLookupCoinTargetById(receipt.numericId)
                    }
                    rechargePacksTarget = receipt.numericId to receipt.displayName
                  },
                  onMarkCredited = { receipt ->
                    onUpdateReceiptStatus(receipt.id, "credited")
                  },
                  onDeleteReceipt = onDeleteReceipt,
                )
              }
            }
            if (searchQuery.isBlank() || displayedUsers.isEmpty()) {
              item(key = "admin_coin_topup_card_top") {
                AdminCoinTopUpCard(
                  coinIdInput = coinIdInput,
                  onCoinIdChange = { raw -> coinIdInput = raw.filter { it.isDigit() }.take(10) },
                  coinAmountInput = coinAmountInput,
                  onCoinAmountChange = { raw -> coinAmountInput = raw.filter { it.isDigit() }.take(12) },
                  matchedUserName = matchedLocalUser?.displayName,
                  isGrantingCoins = isGrantingCoins,
                  lastCoinGrantSummary = lastCoinGrantSummary,
                  onLookupById = { onLookupCoinTargetById(coinIdInput) },
                  onGrantCoins = { onGrantCoinsById(coinIdInput, coinAmountInput) },
                  isUpdatingLevel = isUpdatingLevel,
                  lastLevelUpdateSummary = lastLevelUpdateSummary,
                  onSetLevel = { targetLvl -> onSetLevelById(coinIdInput, targetLvl) },
                  isRecordingSvipRecharge = isRecordingSvipRecharge,
                  onRecordSvipRecharge = { amountInrText ->
                    onRecordSvipRechargeById(coinIdInput, amountInrText, coinAmountInput)
                  },
                  onOpenRechargePacks = {
                    val clean = coinIdInput.filter { it.isDigit() }
                    if (clean.length == 10) {
                      if (lastCoinGrantSummary?.numericId != clean) {
                        onLookupCoinTargetById(clean)
                      }
                      rechargePacksTarget = clean to (matchedLocalUser?.displayName.orEmpty())
                    }
                  },
                )
              }
              item(key = "admin_recharge_agents_card_top") {
                AdminRechargeAgentsCard(
                  agents = rechargeAgents,
                  isUpdating = isUpdatingRechargeAgent,
                  onGrantAgentById = onGrantRechargeAgentById,
                  onRevokeAgent = onRevokeRechargeAgent,
                )
              }
              item(key = "admin_fresh_start_reset_card") {
                AdminFreshStartResetCard(
                  isResettingTestData = isResettingTestData,
                  onRequestReset = { showResetAllConfirmDialog = true },
                )
              }
            }

            if (displayedUsers.isEmpty()) {
              item(key = "empty_audit_users") {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp, horizontal = 12.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = if (selectedDateKey != null) {
                      "इस तारीख (${AuditDateLocationHelper.formatDateDisplayFromKey(selectedDateKey!!)}) पर कोई गतिविधि रिकॉर्ड नहीं मिला।"
                    } else {
                      "अभी कोई यूज़र ऑडिट डेटा उपलब्ध नहीं है। आप ऊपर 10 अंकों की ID डालकर सीधे कोइंस जोड़ सकते हैं।"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF5D657A),
                  )
                }
              }
            } else {
              items(displayedUsers, key = { it.userId }) { user ->
                AuditUserSummaryCard(
                  user = user,
                  onClick = {
                    selectedDetailTab = 0
                    selectedUserId = user.userId
                  },
                )
              }
              if (searchQuery.isNotBlank()) {
                item(key = "admin_coin_topup_card_bottom") {
                  AdminCoinTopUpCard(
                    coinIdInput = coinIdInput,
                    onCoinIdChange = { raw -> coinIdInput = raw.filter { it.isDigit() }.take(10) },
                    coinAmountInput = coinAmountInput,
                    onCoinAmountChange = { raw -> coinAmountInput = raw.filter { it.isDigit() }.take(12) },
                    matchedUserName = matchedLocalUser?.displayName,
                    isGrantingCoins = isGrantingCoins,
                    lastCoinGrantSummary = lastCoinGrantSummary,
                    onLookupById = { onLookupCoinTargetById(coinIdInput) },
                    onGrantCoins = { onGrantCoinsById(coinIdInput, coinAmountInput) },
                    isUpdatingLevel = isUpdatingLevel,
                    lastLevelUpdateSummary = lastLevelUpdateSummary,
                    onSetLevel = { targetLvl -> onSetLevelById(coinIdInput, targetLvl) },
                    isRecordingSvipRecharge = isRecordingSvipRecharge,
                    onRecordSvipRecharge = { amountInrText ->
                      onRecordSvipRechargeById(coinIdInput, amountInrText, coinAmountInput)
                    },
                    onOpenRechargePacks = {
                      val clean = coinIdInput.filter { it.isDigit() }
                      if (clean.length == 10) {
                        if (lastCoinGrantSummary?.numericId != clean) {
                          onLookupCoinTargetById(clean)
                        }
                        rechargePacksTarget = clean to (matchedLocalUser?.displayName.orEmpty())
                      }
                    },
                  )
                }
              }
            }
          }
        } else {
          AdminAuditUserDetailView(
            user = selectedUser,
            selectedTab = selectedDetailTab,
            onTabSelected = { selectedDetailTab = it },
            onToggleBlock = {
              onToggleUserBlock(
                selectedUser.userId,
                selectedUser.displayName,
                !selectedUser.isBlockedByAdmin,
              )
            },
            onPreviewImage = { previewImageUrl = it },
            isGrantingCoins = isGrantingCoins,
            lastCoinGrantSummary = lastCoinGrantSummary,
            onLookupCoinTargetById = onLookupCoinTargetById,
            onGrantCoinsById = onGrantCoinsById,
            isUpdatingLevel = isUpdatingLevel,
            lastLevelUpdateSummary = lastLevelUpdateSummary,
            onSetLevelById = onSetLevelById,
            canDeleteUser = selectedUser.userId != currentAdminUid,
            isResettingTestData = isResettingTestData,
            onRequestDeleteUser = { pendingDeleteUser = selectedUser },
            isRecordingSvipRecharge = isRecordingSvipRecharge,
            onRecordSvipRechargeById = onRecordSvipRechargeById,
            onOpenRechargePacks = {
              if (lastCoinGrantSummary?.numericId != selectedUser.numericId) {
                onLookupCoinTargetById(selectedUser.numericId)
              }
              rechargePacksTarget = selectedUser.numericId to selectedUser.displayName
            },
          )
        }
      }
    }
  }

  if (showCalendarPicker) {
    val todayMs = remember { System.currentTimeMillis() }
    val datePickerState = rememberDatePickerState(
      selectableDates = object : SelectableDates {
        override fun isSelectableDate(utcTimeMillis: Long): Boolean {
          return utcTimeMillis <= todayMs
        }
      }
    )
    DatePickerDialog(
      onDismissRequest = { showCalendarPicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
              selectedDateKey = AuditDateLocationHelper.dobIsoFromMillis(millis)
            }
            showCalendarPicker = false
          },
        ) {
          Text("लागू करें", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showCalendarPicker = false }) {
          Text("रद्द करें")
        }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }

  val imgUrl = previewImageUrl
  if (!imgUrl.isNullOrBlank()) {
    Dialog(onDismissRequest = { previewImageUrl = null }) {
      Surface(shape = RoundedCornerShape(18.dp), color = Color.Black) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
          AsyncImage(
            model = imgUrl,
            contentDescription = "भेजी गई DP / फ़ोटो",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxWidth()
              .height(340.dp)
              .clip(RoundedCornerShape(12.dp)),
          )
          Spacer(modifier = Modifier.height(8.dp))
          TextButton(onClick = { previewImageUrl = null }) {
            Text("बंद करें", color = Color.White, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }

  if (showResetAllConfirmDialog) {
    AlertDialog(
      onDismissRequest = { if (!isResettingTestData) showResetAllConfirmDialog = false },
      modifier = Modifier.testTag("admin_reset_confirm_dialog"),
      title = {
        Text(
          text = "नई शुरुआत (सभी टेस्ट डेटा रीसेट करें)?",
          fontWeight = FontWeight.ExtraBold,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "डिलीट होने वाला डेटा:\n• सभी यूज़र अकाउंट, प्रोफ़ाइल और बायोडाटा/लोकेशन\n• सभी वॉइस रूम, सीटें, रूम चैट व इनबॉक्स मैसेज\n• सभी मोमेंट्स, CP लिंक, लेवल क्लेम और एक्टिविटी लॉग्स",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF9C1B30),
          )
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFEAF9EF),
          ) {
            Text(
              text = "100% सुरक्षित रहेगा (डिलीट नहीं होगा):\n• आपके अपलोड किए सभी फ़्रेम, गिफ्ट्स, इमोजी\n• लेवल वीडियो, बैज, टाइपिंग पट्टी और रॉकेट फ़्रेम",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF145E2C),
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showResetAllConfirmDialog = false
            selectedUserId = null
            onResetAllTestData()
          },
          enabled = !isResettingTestData,
          colors = ButtonDefaults.buttonColors(
            containerColor = SwarCoral,
            contentColor = Color.White,
          ),
          modifier = Modifier.testTag("admin_reset_confirm_button"),
        ) {
          Text("हाँ, सब रीसेट करें", fontWeight = FontWeight.ExtraBold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showResetAllConfirmDialog = false },
          enabled = !isResettingTestData,
          modifier = Modifier.testTag("admin_reset_cancel_button"),
        ) {
          Text("रद्द करें")
        }
      },
    )
  }

  val targetDelete = pendingDeleteUser
  if (targetDelete != null) {
    AlertDialog(
      onDismissRequest = { if (!isResettingTestData) pendingDeleteUser = null },
      modifier = Modifier.testTag("audit_delete_single_user_dialog"),
      title = {
        Text(
          text = "${targetDelete.displayName} का डेटा डिलीट करें?",
          fontWeight = FontWeight.ExtraBold,
        )
      },
      text = {
        Text(
          text = "ID ${targetDelete.numericId} का प्रोफ़ाइल, बायोडाटा, बनाए गए रूम और चैट लॉग डिलीट हो जाएंगे। अपलोड किए गए फ़्रेम, गिफ्ट्स और वीडियो सुरक्षित रहेंगे।",
          style = MaterialTheme.typography.bodySmall,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val uidToDelete = targetDelete.userId
            val nameToDelete = targetDelete.displayName
            pendingDeleteUser = null
            selectedUserId = null
            onDeleteSingleUser(uidToDelete, nameToDelete)
          },
          enabled = !isResettingTestData,
          colors = ButtonDefaults.buttonColors(
            containerColor = SwarCoral,
            contentColor = Color.White,
          ),
          modifier = Modifier.testTag("audit_delete_single_user_confirm"),
        ) {
          Text("डिलीट करें", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingDeleteUser = null },
          enabled = !isResettingTestData,
        ) {
          Text("रद्द करें")
        }
      },
    )
  }

  val targetPackUser = rechargePacksTarget
  if (targetPackUser != null) {
    val targetId = targetPackUser.first
    val targetName = targetPackUser.second.ifBlank {
      userSummaries.firstOrNull { it.numericId == targetId }?.displayName.orEmpty()
    }
    val liveSummary = lastCoinGrantSummary?.takeIf { it.numericId == targetId }
    val resolvedName = liveSummary?.displayName?.ifBlank { targetName } ?: targetName.ifBlank { "यूज़र" }
    GoogleWalletRechargeDialog(
      currentCoins = liveSummary?.newBalance ?: 0L,
      userNumericId = targetId,
      isAdminDirectCreditMode = true,
      targetUserLabel = "$resolvedName (ID: $targetId)",
      isProcessing = isGrantingCoins,
      onSelectPack = { pack ->
        onRechargeWalletPackById(targetId, pack)
      },
      onDismiss = { rechargePacksTarget = null },
    )
  }
}

@Composable
private fun AdminFreshStartResetCard(
  isResettingTestData: Boolean,
  onRequestReset: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3F5)),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, SwarCoral.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
      .testTag("admin_reset_all_test_data_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.RestartAlt,
          contentDescription = null,
          tint = SwarCoral,
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "रियल टेस्टिंग के लिए नई शुरुआत (Fresh Start)",
            style = MaterialTheme.typography.titleSmall,
            color = Color(0xFF8C142B),
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text = "सभी टेस्ट यूज़र्स के प्रोफ़ाइल, बायोडाटा व रूम हटाएं। अपलोड फ़्रेम, गिफ्ट्स, इमोजी और वीडियो डिलीट नहीं होंगे।",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF5D3A42),
          )
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Shield,
          contentDescription = null,
          tint = Color(0xFF145E2C),
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = "फ़्रेम • गिफ्ट • इमोजी • लेवल वीडियो व रॉकेट फ़्रेम सुरक्षित रहेंगे",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF145E2C),
        )
      }
      Button(
        onClick = onRequestReset,
        enabled = !isResettingTestData,
        colors = ButtonDefaults.buttonColors(
          containerColor = SwarCoral,
          contentColor = Color.White,
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("admin_reset_all_test_data_button"),
      ) {
        if (isResettingTestData) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = Color.White,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("डिलीट हो रहा है...", fontWeight = FontWeight.ExtraBold)
        } else {
          Icon(
            imageVector = Icons.Filled.DeleteForever,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "सभी टेस्ट यूज़र्स व रूम रीसेट करें (फ़्रेम/गिफ्ट सुरक्षित)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
          )
        }
      }
    }
  }
}

@Composable
private fun AuditUserSummaryCard(
  user: AuditUserSummary,
  onClick: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = Color.White),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("audit_user_card_${user.numericId}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        UserAvatar(
          url = user.avatarUrl,
          name = user.displayName,
          size = 50.dp,
          borderColor = if (user.isBlockedByAdmin) SwarCoral else SwarCyan,
          borderWidth = 1.5.dp,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = user.displayName,
              style = MaterialTheme.typography.titleSmall,
              color = Color(0xFF171A23),
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFE7F4FF)) {
              Text(
                text = "ID:${user.numericId}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF006CB5),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
            if (user.isBlockedByAdmin) {
              Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFFFEBEE)) {
                Text(
                  text = "ब्लॉक",
                  style = MaterialTheme.typography.labelSmall,
                  color = SwarCoral,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
          if (user.userEmail.isNotBlank()) {
            Text(
              text = user.userEmail,
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFF5D657A),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (user.dobIso.isNotBlank()) {
            Text(
              text = "जन्मतिथि: ${AuditDateLocationHelper.formatDobDisplay(user.dobIso)} (${user.ageYears} वर्ष)",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFF424A5E),
            )
          }
          if (user.locationLabel.isNotBlank()) {
            Text(
              text = "📍 ${user.locationLabel}",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFF1B873F),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AuditMiniStatPill(
          label = "समय: ${AuditDateLocationHelper.formatDurationHindi(user.totalRoomSeconds)}",
          bgColor = Color(0xFFEDF7FF),
          textColor = Color(0xFF006CB5),
          modifier = Modifier.weight(1f),
        )
        AuditMiniStatPill(
          label = "रूम चैट: ${user.roomChats.size}",
          bgColor = Color(0xFFF3EEFF),
          textColor = Color(0xFF5E35B1),
        )
        AuditMiniStatPill(
          label = "इनबॉक्स: ${user.inboxLogs.size} (DP: ${user.inboxMediaCount})",
          bgColor = Color(0xFFEAF9EF),
          textColor = Color(0xFF1B873F),
        )
      }
    }
  }
}

@Composable
private fun AuditMiniStatPill(
  label: String,
  bgColor: Color,
  textColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = bgColor,
    modifier = modifier,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = textColor,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
    )
  }
}

@Composable
private fun AdminRechargeReceiptsCard(
  receipts: List<RechargeScreenshotReceipt>,
  onPreviewImage: (String) -> Unit,
  onFillIdAndOpenPacks: (RechargeScreenshotReceipt) -> Unit,
  onMarkCredited: (RechargeScreenshotReceipt) -> Unit,
  onDeleteReceipt: (RechargeScreenshotReceipt) -> Unit,
) {
  val pendingCount = receipts.count { it.status == "pending" }
  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = Color.White),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.2.dp, Color(0xFF0B72E7).copy(alpha = 0.45f), RoundedCornerShape(16.dp))
      .testTag("admin_recharge_receipts_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = Color(0xFFE7F2FF),
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
              contentDescription = null,
              tint = Color(0xFF0B72E7),
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "रिचार्ज पेमेंट स्क्रीनशॉट (${receipts.size})",
            style = MaterialTheme.typography.titleSmall,
            color = Color(0xFF171A23),
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text = "पेमेंट के बाद शेयर किए गए स्क्रीनशॉट व यूज़र की 10-अंकीय ID यहाँ दिखती है",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF5D657A),
          )
        }
        if (pendingCount > 0) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFFFFEDE8),
          ) {
            Text(
              text = "$pendingCount लंबित",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFFB3261E),
              fontWeight = FontWeight.ExtraBold,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
          }
        }
      }

      if (receipts.isEmpty()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color(0xFFF6F8FC),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "अभी तक कोई पेमेंट स्क्रीनशॉट प्राप्त नहीं हुआ है। जब कोई यूज़र पेमेंट स्क्रीनशॉट 'SwarRoom' पर शेयर करेगा, तो फ़ोटो और उसकी 10-अंकीय ID तुरंत यहाँ दिखेगी।",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF5D657A),
            modifier = Modifier.padding(10.dp),
          )
        }
      } else {
        receipts.forEach { receipt ->
          val isCredited = receipt.status == "credited"
          val statusBg = if (isCredited) Color(0xFFEAF9EF) else Color(0xFFFFF4DC)
          val statusFg = if (isCredited) Color(0xFF145E2C) else Color(0xFF8A5400)
          val statusLabel = when (receipt.status) {
            "credited" -> "रिचार्ज पूर्ण ✓"
            "rejected" -> "अस्वीकृत"
            else -> "जांच बाकी"
          }
          val timeLabel = receipt.createdAt?.toDate()?.time?.let {
            AuditDateLocationHelper.formatTimeDisplay(it)
          }.orEmpty()

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFF8FAFE),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, Color(0xFFE1E8F5), RoundedCornerShape(14.dp))
              .testTag("admin_receipt_item_${receipt.id}"),
          ) {
            Column(
              modifier = Modifier.padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Box(
                  modifier = Modifier
                    .size(width = 78.dp, height = 104.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFE6ECF7))
                    .border(1.dp, Color(0xFFCBD6EB), RoundedCornerShape(10.dp))
                    .clickable { onPreviewImage(receipt.screenshotUrl) }
                    .testTag("admin_receipt_image_${receipt.id}"),
                  contentAlignment = Alignment.Center,
                ) {
                  AsyncImage(
                    model = receipt.screenshotUrl,
                    contentDescription = "${receipt.displayName} का रिचार्ज स्क्रीनशॉट",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                }

                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = receipt.displayName.ifBlank { "Swar User" },
                      style = MaterialTheme.typography.titleSmall,
                      color = Color(0xFF171A23),
                      fontWeight = FontWeight.ExtraBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color = statusBg,
                    ) {
                      Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusFg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      )
                    }
                  }

                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFEDF4FF),
                    modifier = Modifier.testTag("admin_receipt_numeric_id_${receipt.id}"),
                  ) {
                    Text(
                      text = "ID: ${receipt.numericId}",
                      style = MaterialTheme.typography.labelMedium,
                      color = Color(0xFF0A4DA2),
                      fontWeight = FontWeight.ExtraBold,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }

                  if (receipt.userEmail.isNotBlank()) {
                    Text(
                      text = receipt.userEmail,
                      style = MaterialTheme.typography.labelSmall,
                      color = Color(0xFF5D657A),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }

                  if (receipt.packLabel.isNotBlank()) {
                    Text(
                      text = "पैक: ${receipt.packLabel}",
                      style = MaterialTheme.typography.labelSmall,
                      color = Color(0xFF4527A0),
                      fontWeight = FontWeight.Bold,
                    )
                  }

                  val metaLine = listOf(receipt.note, timeLabel)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                  if (metaLine.isNotBlank()) {
                    Text(
                      text = metaLine,
                      style = MaterialTheme.typography.labelSmall,
                      color = Color(0xFF6B7388),
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Button(
                  onClick = { onFillIdAndOpenPacks(receipt) },
                  colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF537FE7),
                    contentColor = Color.White,
                  ),
                  shape = RoundedCornerShape(10.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("admin_receipt_open_packs_${receipt.id}"),
                ) {
                  Icon(Icons.Filled.MonetizationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("रिचार्ज पैकेट खोलें", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                }

                if (!isCredited) {
                  OutlinedButton(
                    onClick = { onMarkCredited(receipt) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("admin_receipt_mark_credited_${receipt.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.CheckCircle,
                      contentDescription = null,
                      tint = Color(0xFF1B873F),
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("पूर्ण ✓", color = Color(0xFF1B873F), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                  }
                }

                IconButton(
                  onClick = { onDeleteReceipt(receipt) },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_receipt_delete_${receipt.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = "स्क्रीनशॉट हटाएं",
                    tint = SwarCoral,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun AdminCoinTopUpCard(
  coinIdInput: String,
  onCoinIdChange: (String) -> Unit,
  coinAmountInput: String,
  onCoinAmountChange: (String) -> Unit,
  matchedUserName: String?,
  isGrantingCoins: Boolean,
  lastCoinGrantSummary: AdminCoinGrantSummary?,
  onLookupById: () -> Unit,
  onGrantCoins: () -> Unit,
  isUpdatingLevel: Boolean = false,
  lastLevelUpdateSummary: AdminLevelUpdateSummary? = null,
  onSetLevel: (Int) -> Unit = {},
  isRecordingSvipRecharge: Boolean = false,
  onRecordSvipRecharge: (amountInrText: String) -> Unit = {},
  onOpenRechargePacks: () -> Unit = {},
  showLevelControl: Boolean = true,
) {
  val cleanId = coinIdInput.filter { it.isDigit() }
  val isValidId = cleanId.length == 10
  val parsedAmount = coinAmountInput.filter { it.isDigit() }.toLongOrNull()
  val isValidAmount = parsedAmount != null && parsedAmount in 1L..999_999_999_999L
  val previewForCurrentId = lastCoinGrantSummary?.takeIf { it.numericId == cleanId && cleanId.length == 10 }
  val levelUpdateForCurrentId = lastLevelUpdateSummary?.takeIf { it.numericId == cleanId && cleanId.length == 10 }
  var svipInrInput by remember(cleanId) { mutableStateOf("5000") }
  val parsedSvipInr = svipInrInput.filter { it.isDigit() }.toLongOrNull()
  val isValidSvipInr = parsedSvipInr != null && parsedSvipInr in 1L..99_999_999L
  var levelInput by remember(cleanId) {
    mutableStateOf(
      (levelUpdateForCurrentId?.newLevel ?: previewForCurrentId?.currentLevel ?: 1).toString()
    )
  }
  LaunchedEffect(previewForCurrentId?.currentLevel, levelUpdateForCurrentId?.newLevel) {
    val synced = levelUpdateForCurrentId?.newLevel ?: previewForCurrentId?.currentLevel
    if (synced != null) {
      levelInput = synced.coerceIn(1, 120).toString()
    }
  }
  val parsedTargetLevel = levelInput.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 120)

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = Color.White),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.2.dp, SwarGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
      .testTag("admin_coin_topup_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = SwarGold.copy(alpha = 0.2f),
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.MonetizationOn,
              contentDescription = null,
              tint = Color(0xFFB77900),
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "10-अंक ID से कोइंस जोड़ें",
            style = MaterialTheme.typography.titleSmall,
            color = Color(0xFF171A23),
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text = "किसी भी यूज़र की 10 अंकों की ID डालकर तुरंत अनलिमिटेड कोइंस भेजें",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF5D657A),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = coinIdInput,
          onValueChange = onCoinIdChange,
          label = { Text("10 अंकों की ID") },
          placeholder = { Text("उदा. 4829103756") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("audit_coin_id_input"),
        )
        OutlinedButton(
          onClick = onLookupById,
          enabled = isValidId && !isGrantingCoins,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
          modifier = Modifier.testTag("audit_coin_lookup_button"),
        ) {
          Text("जांचें", fontWeight = FontWeight.Bold)
        }
      }

      if (!matchedUserName.isNullOrBlank() && previewForCurrentId == null) {
        Text(
          text = "लक्ष्य यूज़र: $matchedUserName (ID: $cleanId)",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFF006CB5),
          fontWeight = FontWeight.SemiBold,
        )
      }

      Button(
        onClick = onOpenRechargePacks,
        enabled = isValidId && !isGrantingCoins,
        colors = ButtonDefaults.buttonColors(
          containerColor = Color(0xFF537FE7),
          contentColor = Color.White,
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("admin_open_wallet_packs_button"),
      ) {
        Icon(Icons.Filled.MonetizationOn, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = if (isValidId) {
            "गूगल बटुआ पैकेट खोलें (₹30 – ₹150)"
          } else {
            "रिचार्ज पैकेट खोलने के लिए 10-अंक ID डालें"
          },
          fontWeight = FontWeight.ExtraBold,
        )
      }

      OutlinedTextField(
        value = coinAmountInput,
        onValueChange = onCoinAmountChange,
        label = { Text("जोड़ने के लिए कोइंस की संख्या") },
        placeholder = { Text("जितना चाहे उतना कोइंस डालें") },
        leadingIcon = {
          Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = Color(0xFFD99000))
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("audit_coin_amount_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        val presets = listOf(500L, 1_000L, 10_000L, 100_000L)
        presets.forEach { preset ->
          FilterChip(
            selected = coinAmountInput == preset.toString(),
            onClick = { onCoinAmountChange(preset.toString()) },
            label = {
              Text(
                text = "+$preset",
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = Color(0xFFFFF3CD),
              selectedLabelColor = Color(0xFF946200),
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("audit_coin_preset_$preset"),
          )
        }
      }

      if (lastCoinGrantSummary != null) {
        val statusText = if (lastCoinGrantSummary.addedCoins > 0L) {
          "✅ ${lastCoinGrantSummary.displayName} (ID: ${lastCoinGrantSummary.numericId}) में +${lastCoinGrantSummary.addedCoins} कोइंस जोड़े गए • नया बैलेंस: ${lastCoinGrantSummary.newBalance} कोइंस • LV.${lastCoinGrantSummary.currentLevel}"
        } else {
          "👤 ${lastCoinGrantSummary.displayName} (ID: ${lastCoinGrantSummary.numericId}) • कोइंस: ${lastCoinGrantSummary.newBalance} • स्तर: LV.${lastCoinGrantSummary.currentLevel} (${SwarUserIdentity.formatIndianNumber(lastCoinGrantSummary.currentHp)} HP)"
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (lastCoinGrantSummary.addedCoins > 0L) Color(0xFFEAF9EF) else Color(0xFFEDF7FF),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("audit_coin_status_banner"),
        ) {
          Text(
            text = statusText,
            style = MaterialTheme.typography.labelMedium,
            color = if (lastCoinGrantSummary.addedCoins > 0L) Color(0xFF145E2C) else Color(0xFF004F87),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          )
        }
      }

      Button(
        onClick = onGrantCoins,
        enabled = isValidId && isValidAmount && !isGrantingCoins,
        colors = ButtonDefaults.buttonColors(
          containerColor = Color(0xFF1B873F),
          contentColor = Color.White,
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("audit_coin_grant_button"),
      ) {
        if (isGrantingCoins) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
          Spacer(modifier = Modifier.width(8.dp))
          Text("कोइंस जोड़े जा रहे हैं...", fontWeight = FontWeight.Bold)
        } else {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("कोइंस जोड़ें", fontWeight = FontWeight.ExtraBold)
        }
      }

      if (showLevelControl) {
      HorizontalDivider(color = Color(0xFFE8ECF4))

      // Level Up / Down Section (10-digit ID)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFF6A3DE8), modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "10-अंक ID लेवल नियंत्रण (बढ़ाएं / घटाएं: LV.1–120)",
            style = MaterialTheme.typography.labelLarge,
            color = Color(0xFF171A23),
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text = if (parsedTargetLevel != null) {
              "लक्ष्य LV.$parsedTargetLevel → ${SwarUserIdentity.formatIndianNumber(SwarUserIdentity.requiredHpForLevel(parsedTargetLevel))} HP"
            } else {
              "1 से 120 के बीच कोई भी लेवल नंबर चुनें"
            },
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF5D657A),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = levelInput,
          onValueChange = { raw -> levelInput = raw.filter { it.isDigit() }.take(3) },
          label = { Text("लक्ष्य लेवल (1–120)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("audit_level_input"),
        )
        Button(
          onClick = { parsedTargetLevel?.let(onSetLevel) },
          enabled = isValidId && parsedTargetLevel != null && !isUpdatingLevel,
          colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF5E35B1),
            contentColor = Color.White,
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("audit_level_set_button"),
        ) {
          if (isUpdatingLevel) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
          } else {
            Text("लेवल सेट करें", fontWeight = FontWeight.ExtraBold)
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        val currentBase = parsedTargetLevel ?: (previewForCurrentId?.currentLevel ?: 1)
        listOf(
          Triple("-5", (currentBase - 5).coerceIn(1, 120), "audit_level_dec_5"),
          Triple("-1", (currentBase - 1).coerceIn(1, 120), "audit_level_dec_1"),
          Triple("+1", (currentBase + 1).coerceIn(1, 120), "audit_level_inc_1"),
          Triple("+5", (currentBase + 5).coerceIn(1, 120), "audit_level_inc_5"),
          Triple("LV.1", 1, "audit_level_min_1"),
          Triple("LV.120", 120, "audit_level_max_120"),
        ).forEach { (label, target, tag) ->
          FilterChip(
            selected = parsedTargetLevel == target && (label == "LV.1" || label == "LV.120"),
            onClick = { levelInput = target.toString() },
            label = {
              Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
              )
            },
            modifier = Modifier
              .weight(1f)
              .testTag(tag),
          )
        }
      }

      if (lastLevelUpdateSummary != null) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFFF3EEFF),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("audit_level_status_banner"),
        ) {
          Text(
            text = "✅ ${lastLevelUpdateSummary.displayName} (ID: ${lastLevelUpdateSummary.numericId}): LV.${lastLevelUpdateSummary.previousLevel} → LV.${lastLevelUpdateSummary.newLevel} (${SwarUserIdentity.formatIndianNumber(lastLevelUpdateSummary.newHp)} HP)",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF4527A0),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          )
        }
      }
      }

      HorizontalDivider(color = Color(0xFFE8ECF4))

      // SVIP Real-Money INR Recharge Section (10-digit ID)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Filled.Diamond, contentDescription = null, tint = Color(0xFF8E54E9), modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "असली ₹ रीचार्ज व SVIP स्तर क्रेडिट (SVIP 1–5)",
            style = MaterialTheme.typography.labelLarge,
            color = Color(0xFF171A23),
            fontWeight = FontWeight.ExtraBold,
          )
          val svipCurrentText = previewForCurrentId?.let {
            "वर्तमान: SVIP ${it.svipLevel} (${SvipSystem.formatInr(it.svipCycleRechargeInr)} चक्र)"
          } ?: "₹5K→SVIP1 • ₹10K→SVIP2 • ₹20K→SVIP3 • ₹50K→SVIP4 • ₹1L→SVIP5"
          Text(
            text = svipCurrentText,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF5D657A),
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        SvipSystem.tiers.forEach { tier ->
          FilterChip(
            selected = svipInrInput == tier.requiredInrMonthly.toString(),
            onClick = { svipInrInput = tier.requiredInrMonthly.toString() },
            label = {
              Text(
                text = "SVIP${tier.level} (${SvipSystem.formatInr(tier.requiredInrMonthly)})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
              )
            },
            modifier = Modifier.testTag("audit_svip_preset_${tier.level}"),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = svipInrInput,
          onValueChange = { raw -> svipInrInput = raw.filter { it.isDigit() }.take(8) },
          label = { Text("रीचार्ज राशि (₹)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("audit_svip_inr_input"),
        )
        Button(
          onClick = { onRecordSvipRecharge(svipInrInput) },
          enabled = isValidId && isValidSvipInr && !isRecordingSvipRecharge,
          colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF8E54E9),
            contentColor = Color.White,
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("audit_svip_credit_button"),
        ) {
          if (isRecordingSvipRecharge) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
          } else {
            Text("₹ रीचार्ज करें", fontWeight = FontWeight.ExtraBold)
          }
        }
      }
    }
  }
}

@Composable
private fun AdminAuditUserDetailView(
  user: AuditUserSummary,
  selectedTab: Int,
  onTabSelected: (Int) -> Unit,
  onToggleBlock: () -> Unit,
  onPreviewImage: (String) -> Unit,
  isGrantingCoins: Boolean = false,
  lastCoinGrantSummary: AdminCoinGrantSummary? = null,
  onLookupCoinTargetById: (String) -> Unit = {},
  onGrantCoinsById: (numericId: String, amountText: String) -> Unit = { _, _ -> },
  isUpdatingLevel: Boolean = false,
  lastLevelUpdateSummary: AdminLevelUpdateSummary? = null,
  onSetLevelById: (numericId: String, targetLevel: Int) -> Unit = { _, _ -> },
  canDeleteUser: Boolean = false,
  isResettingTestData: Boolean = false,
  onRequestDeleteUser: () -> Unit = {},
  isRecordingSvipRecharge: Boolean = false,
  onRecordSvipRechargeById: (numericId: String, amountInrText: String, bonusCoinsText: String) -> Unit = { _, _, _ -> },
  onOpenRechargePacks: () -> Unit = {},
) {
  var showCoinBox by remember(user.userId) { mutableStateOf(false) }
  var detailCoinAmount by remember(user.userId) { mutableStateOf("1000") }
  var detailSvipInrAmount by remember(user.userId) { mutableStateOf("5000") }
  val detailPreview = lastCoinGrantSummary?.takeIf { it.numericId == user.numericId }
  val detailLevelSummary = lastLevelUpdateSummary?.takeIf { it.numericId == user.numericId }
  var detailLevelInput by remember(user.userId) {
    mutableStateOf((detailLevelSummary?.newLevel ?: detailPreview?.currentLevel ?: 1).toString())
  }
  LaunchedEffect(detailPreview?.currentLevel, detailLevelSummary?.newLevel) {
    val synced = detailLevelSummary?.newLevel ?: detailPreview?.currentLevel
    if (synced != null) {
      detailLevelInput = synced.coerceIn(1, 120).toString()
    }
  }

  LaunchedEffect(showCoinBox, user.numericId) {
    if (showCoinBox && user.numericId.length == 10) {
      onLookupCoinTargetById(user.numericId)
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    // Identity & Block Control Card
    Surface(color = Color.White, modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          UserAvatar(
            url = user.avatarUrl,
            name = user.displayName,
            size = 58.dp,
            borderColor = if (user.isBlockedByAdmin) SwarCoral else SwarCyan,
            borderWidth = 2.dp,
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = user.displayName,
              style = MaterialTheme.typography.titleMedium,
              color = Color(0xFF171A23),
              fontWeight = FontWeight.ExtraBold,
            )
            Text(
              text = "ID: ${user.numericId}" + if (user.userEmail.isNotBlank()) " • ${user.userEmail}" else "",
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFF5D657A),
            )
            if (user.dobIso.isNotBlank()) {
              Text(
                text = "जन्मतिथि: ${AuditDateLocationHelper.formatDobDisplay(user.dobIso)} • उम्र: ${user.ageYears} वर्ष",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF333B4E),
              )
            }
          }
          Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Button(
              onClick = onToggleBlock,
              colors = ButtonDefaults.buttonColors(
                containerColor = if (user.isBlockedByAdmin) Color(0xFF1B873F) else SwarCoral,
                contentColor = Color.White,
              ),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag("audit_toggle_block_button"),
            ) {
              Icon(
                imageVector = if (user.isBlockedByAdmin) Icons.Filled.CheckCircle else Icons.Filled.Block,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = if (user.isBlockedByAdmin) "अनब्लॉक" else "ब्लॉक करें",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            OutlinedButton(
              onClick = { showCoinBox = !showCoinBox },
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              modifier = Modifier.testTag("audit_detail_coin_toggle_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.MonetizationOn,
                contentDescription = null,
                tint = Color(0xFFD99000),
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = if (showCoinBox) "कॉइन / लेवल बंद" else "कॉइन / लेवल",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF946200),
              )
            }
            if (canDeleteUser) {
              OutlinedButton(
                onClick = onRequestDeleteUser,
                enabled = !isResettingTestData,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.testTag("audit_delete_single_user_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.DeleteForever,
                  contentDescription = null,
                  tint = SwarCoral,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "खाता डिलीट करें",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = SwarCoral,
                )
              }
            }
          }
        }

        if (user.locationLabel.isNotBlank() || user.locationStatus == "captured") {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = Color(0xFF0288D1), modifier = Modifier.size(16.dp))
            val coordSuffix = if (user.locationLat != 0.0 || user.locationLng != 0.0) {
              " (${String.format("%.3f, %.3f", user.locationLat, user.locationLng)})"
            } else {
              ""
            }
            Text(
              text = "प्रथम लोकेशन: ${user.locationLabel}$coordSuffix",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFF333B4E),
            )
          }
        }

        if (showCoinBox) {
          val parsedDetailAmount = detailCoinAmount.filter { it.isDigit() }.toLongOrNull()
          val isDetailAmountValid = parsedDetailAmount != null && parsedDetailAmount in 1L..999_999_999_999L
          val parsedDetailLevel = detailLevelInput.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 120)
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBF0)),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, SwarGold.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
              .testTag("audit_detail_coin_card"),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "कॉइंस और लेवल नियंत्रण (ID: ${user.numericId})",
                  style = MaterialTheme.typography.labelLarge,
                  color = Color(0xFF7D5200),
                  fontWeight = FontWeight.ExtraBold,
                  modifier = Modifier.weight(1f),
                )
                TextButton(
                  onClick = { onLookupCoinTargetById(user.numericId) },
                  enabled = user.numericId.length == 10 && !isGrantingCoins,
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                  modifier = Modifier.testTag("audit_detail_coin_lookup_button"),
                ) {
                  Text("बैलेंस जांचें", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
              }

              Button(
                onClick = onOpenRechargePacks,
                enabled = user.numericId.length == 10 && !isGrantingCoins,
                colors = ButtonDefaults.buttonColors(
                  containerColor = Color(0xFF537FE7),
                  contentColor = Color.White,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("audit_detail_open_wallet_packs_button"),
              ) {
                Icon(Icons.Filled.MonetizationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("गूगल बटुआ रिचार्ज पैकेट खोलें (₹)", fontWeight = FontWeight.ExtraBold)
              }

              if (detailPreview != null) {
                val msg = if (detailPreview.addedCoins > 0L) {
                  "✅ +${detailPreview.addedCoins} कोइंस जोड़े गए • नया बैलेंस: ${detailPreview.newBalance} • LV.${detailPreview.currentLevel}"
                } else {
                  "मौजूदा बैलेंस: ${detailPreview.newBalance} कोइंस • स्तर: LV.${detailPreview.currentLevel} (${SwarUserIdentity.formatIndianNumber(detailPreview.currentHp)} HP)"
                }
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = if (detailPreview.addedCoins > 0L) Color(0xFFEAF9EF) else Color(0xFFEDF7FF),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audit_detail_coin_status_banner"),
                ) {
                  Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (detailPreview.addedCoins > 0L) Color(0xFF145E2C) else Color(0xFF004F87),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(500L, 1_000L, 10_000L, 100_000L).forEach { preset ->
                  FilterChip(
                    selected = detailCoinAmount == preset.toString(),
                    onClick = { detailCoinAmount = preset.toString() },
                    label = { Text("+$preset", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.weight(1f),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedTextField(
                  value = detailCoinAmount,
                  onValueChange = { raw -> detailCoinAmount = raw.filter { it.isDigit() }.take(12) },
                  label = { Text("कोइंस संख्या") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("audit_detail_coin_amount_input"),
                )
                Button(
                  onClick = { onGrantCoinsById(user.numericId, detailCoinAmount) },
                  enabled = user.numericId.length == 10 && isDetailAmountValid && !isGrantingCoins,
                  colors = ButtonDefaults.buttonColors(
                    containerColor = SwarMint,
                    contentColor = Color(0xFF0A2E1A),
                  ),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.testTag("audit_detail_coin_grant_button"),
                ) {
                  Text(
                    text = if (isGrantingCoins) "..." else "जोड़ें",
                    fontWeight = FontWeight.ExtraBold,
                  )
                }
              }

              HorizontalDivider(color = SwarGold.copy(alpha = 0.25f))

              Text(
                text = "लेवल बदलें (बढ़ाएं या घटाएं: LV.1–120)",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF4527A0),
                fontWeight = FontWeight.Bold,
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                val baseDetailLvl = parsedDetailLevel ?: (detailPreview?.currentLevel ?: 1)
                listOf(
                  "-5" to (baseDetailLvl - 5).coerceIn(1, 120),
                  "-1" to (baseDetailLvl - 1).coerceIn(1, 120),
                  "+1" to (baseDetailLvl + 1).coerceIn(1, 120),
                  "+5" to (baseDetailLvl + 5).coerceIn(1, 120),
                ).forEach { (lbl, tgt) ->
                  FilterChip(
                    selected = false,
                    onClick = { detailLevelInput = tgt.toString() },
                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.weight(1f),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedTextField(
                  value = detailLevelInput,
                  onValueChange = { raw -> detailLevelInput = raw.filter { it.isDigit() }.take(3) },
                  label = { Text("लक्ष्य लेवल (1–120)") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("audit_detail_level_input"),
                )
                Button(
                  onClick = { parsedDetailLevel?.let { onSetLevelById(user.numericId, it) } },
                  enabled = user.numericId.length == 10 && parsedDetailLevel != null && !isUpdatingLevel,
                  colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF5E35B1),
                    contentColor = Color.White,
                  ),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.testTag("audit_detail_level_set_button"),
                ) {
                  Text(
                    text = if (isUpdatingLevel) "..." else "सेट करें",
                    fontWeight = FontWeight.ExtraBold,
                  )
                }
              }

              if (detailLevelSummary != null) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = Color(0xFFF3EEFF),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audit_detail_level_status_banner"),
                ) {
                  Text(
                    text = "✅ LV.${detailLevelSummary.previousLevel} → LV.${detailLevelSummary.newLevel} (${SwarUserIdentity.formatIndianNumber(detailLevelSummary.newHp)} HP)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF4527A0),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                  )
                }
              }

              HorizontalDivider(color = SwarGold.copy(alpha = 0.25f))

              val parsedDetailSvipInr = detailSvipInrAmount.filter { it.isDigit() }.toLongOrNull()
              val isDetailSvipValid = parsedDetailSvipInr != null && parsedDetailSvipInr in 1L..99_999_999L
              Text(
                text = "SVIP ₹ रीचार्ज (${detailPreview?.let { "SVIP ${it.svipLevel} • ${SvipSystem.formatInr(it.svipCycleRechargeInr)}" } ?: "SVIP 1–5"})",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF6A1B9A),
                fontWeight = FontWeight.Bold,
              )
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                SvipSystem.tiers.forEach { tier ->
                  FilterChip(
                    selected = detailSvipInrAmount == tier.requiredInrMonthly.toString(),
                    onClick = { detailSvipInrAmount = tier.requiredInrMonthly.toString() },
                    label = { Text("SVIP${tier.level}", style = MaterialTheme.typography.labelSmall) },
                  )
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedTextField(
                  value = detailSvipInrAmount,
                  onValueChange = { raw -> detailSvipInrAmount = raw.filter { it.isDigit() }.take(8) },
                  label = { Text("रीचार्ज ₹") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("audit_detail_svip_inr_input"),
                )
                Button(
                  onClick = { onRecordSvipRechargeById(user.numericId, detailSvipInrAmount, "0") },
                  enabled = user.numericId.length == 10 && isDetailSvipValid && !isRecordingSvipRecharge,
                  colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF8E54E9),
                    contentColor = Color.White,
                  ),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.testTag("audit_detail_svip_credit_button"),
                ) {
                  Text(
                    text = if (isRecordingSvipRecharge) "..." else "₹ क्रेडिट",
                    fontWeight = FontWeight.ExtraBold,
                  )
                }
              }
            }
          }
        }
      }
    }

    TabRow(
      selectedTabIndex = selectedTab,
      containerColor = Color.White,
      contentColor = Color(0xFF006CB5),
    ) {
      Tab(
        selected = selectedTab == 0,
        onClick = { onTabSelected(0) },
        text = { Text("रूम समय (${user.roomVisits.size})") },
        modifier = Modifier.testTag("audit_tab_rooms"),
      )
      Tab(
        selected = selectedTab == 1,
        onClick = { onTabSelected(1) },
        text = { Text("रूम चैट (${user.roomChats.size})") },
        modifier = Modifier.testTag("audit_tab_room_chats"),
      )
      Tab(
        selected = selectedTab == 2,
        onClick = { onTabSelected(2) },
        text = { Text("इनबॉक्स/DP (${user.inboxLogs.size})") },
        modifier = Modifier.testTag("audit_tab_inbox"),
      )
    }

    when (selectedTab) {
      0 -> RoomVisitsTabContent(user.roomVisits, user.totalRoomSeconds)
      1 -> RoomChatsTabContent(user.roomChats)
      else -> InboxLogsTabContent(user.inboxLogs, onPreviewImage)
    }
  }
}

@Composable
private fun RoomVisitsTabContent(
  visits: List<UserActivityLog>,
  totalSeconds: Long,
) {
  if (visits.isEmpty()) {
    EmptyAuditTabState("इस अवधि में कोई रूम विज़िट रिकॉर्ड नहीं मिला।")
    return
  }
  val groupedByRoom = remember(visits) {
    visits.groupBy { it.roomId.ifBlank { it.roomTitle } }
      .entries
      .map { (_, list) ->
        Triple(
          list.first().roomTitle.ifBlank { "वॉइस रूम" },
          list.size,
          list.sumOf { it.durationSeconds.coerceAtLeast(0L) },
        )
      }
      .sortedByDescending { it.third }
  }

  LazyColumn(
    contentPadding = PaddingValues(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE7F4FF)),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.AccessTime, contentDescription = null, tint = Color(0xFF006CB5), modifier = Modifier.size(18.dp))
            Text(
              text = "कुल रूम समय: ${AuditDateLocationHelper.formatDurationHindi(totalSeconds)}",
              style = MaterialTheme.typography.titleSmall,
              color = Color(0xFF004F87),
              fontWeight = FontWeight.ExtraBold,
            )
          }
          groupedByRoom.forEach { (title, count, secs) ->
            Text(
              text = "• $title: $count बार (${AuditDateLocationHelper.formatDurationHindi(secs)})",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFF1F2D45),
            )
          }
        }
      }
    }
    items(visits, key = { it.id.ifBlank { "${it.roomId}_${it.enteredAtMs}" } }) { log ->
      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.MeetingRoom, contentDescription = null, tint = Color(0xFF008CE6), modifier = Modifier.size(18.dp))
            Text(
              text = log.roomTitle.ifBlank { "वॉइस रूम" },
              style = MaterialTheme.typography.titleSmall,
              color = Color(0xFF171A23),
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(1f),
            )
            if (log.roomCode.isNotBlank()) {
              Text(
                text = "#${log.roomCode}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF6B7388),
              )
            }
          }
          Text(
            text = "दिनांक: ${AuditDateLocationHelper.formatDateDisplayFromKey(log.dateKey)} • अवधि: ${AuditDateLocationHelper.formatDurationHindi(log.durationSeconds)}",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF1B873F),
            fontWeight = FontWeight.SemiBold,
          )
          val enterStr = AuditDateLocationHelper.formatTimeDisplay(log.enteredAtMs)
          val exitStr = if (log.exitedAtMs > log.enteredAtMs) {
            AuditDateLocationHelper.formatTimeDisplay(log.exitedAtMs)
          } else {
            "सक्रिय / अपडेटेड"
          }
          Text(
            text = "प्रवेश: $enterStr → बाहर: $exitStr",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF5D657A),
          )
        }
      }
    }
  }
}

@Composable
private fun RoomChatsTabContent(chats: List<UserActivityLog>) {
  if (chats.isEmpty()) {
    EmptyAuditTabState("इस अवधि में रूम में कोई टाइप किया हुआ चैट रिकॉर्ड नहीं मिला।")
    return
  }
  LazyColumn(
    contentPadding = PaddingValues(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    items(chats, key = { it.id.ifBlank { "${it.roomId}_${it.enteredAtMs}_${it.textContent.hashCode()}" } }) { log ->
      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = Color(0xFF5E35B1), modifier = Modifier.size(16.dp))
            Text(
              text = log.roomTitle.ifBlank { "वॉइस रूम" },
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFF5E35B1),
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = AuditDateLocationHelper.formatTimeDisplay(log.enteredAtMs),
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFF6B7388),
            )
          }
          Text(
            text = log.textContent,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF171A23),
          )
        }
      }
    }
  }
}

@Composable
private fun InboxLogsTabContent(
  inboxLogs: List<UserActivityLog>,
  onPreviewImage: (String) -> Unit,
) {
  if (inboxLogs.isEmpty()) {
    EmptyAuditTabState("इस अवधि में कोई इनबॉक्स चैट या भेजी गई DP रिकॉर्ड नहीं मिली।")
    return
  }
  val friendSummaries = remember(inboxLogs) {
    inboxLogs.groupBy { it.targetUid.ifBlank { it.targetName } }
      .entries
      .map { (_, list) ->
        val first = list.first()
        InboxFriendSummary(
          targetUid = first.targetUid,
          targetNumericId = first.targetNumericId,
          targetName = first.targetName.ifBlank { "दोस्त" },
          textCount = list.count { it.activityType == "inbox_chat" },
          mediaCount = list.count { it.activityType == "inbox_media" || it.mediaUrl.isNotBlank() },
        )
      }
      .sortedByDescending { it.textCount + it.mediaCount }
  }

  LazyColumn(
    contentPadding = PaddingValues(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF9EF)),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.People, contentDescription = null, tint = Color(0xFF1B873F), modifier = Modifier.size(18.dp))
            Text(
              text = "दोस्त व इनबॉक्स सारांश (${friendSummaries.size} संपर्क)",
              style = MaterialTheme.typography.titleSmall,
              color = Color(0xFF145E2C),
              fontWeight = FontWeight.ExtraBold,
            )
          }
          friendSummaries.forEach { friend ->
            val idTag = if (friend.targetNumericId.isNotBlank()) " (ID:${friend.targetNumericId})" else ""
            Text(
              text = "• ${friend.targetName}$idTag — चैट: ${friend.textCount}, भेजी गई DP: ${friend.mediaCount}",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFF1E3A2A),
            )
          }
        }
      }
    }

    items(inboxLogs, key = { it.id.ifBlank { "${it.conversationId}_${it.enteredAtMs}_${it.textContent.hashCode()}" } }) { log ->
      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
              imageVector = if (log.mediaUrl.isNotBlank()) Icons.Filled.Photo else Icons.AutoMirrored.Filled.Chat,
              contentDescription = null,
              tint = Color(0xFF1B873F),
              modifier = Modifier.size(16.dp),
            )
            val idSuffix = if (log.targetNumericId.isNotBlank()) " (ID:${log.targetNumericId})" else ""
            Text(
              text = "दोस्त: ${log.targetName.ifBlank { "Swar Friend" }}$idSuffix",
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFF1B873F),
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(1f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = AuditDateLocationHelper.formatTimeDisplay(log.enteredAtMs),
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFF6B7388),
            )
          }
          if (log.textContent.isNotBlank()) {
            Text(
              text = log.textContent,
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFF171A23),
            )
          }
          if (log.mediaUrl.isNotBlank()) {
            AsyncImage(
              model = log.mediaUrl,
              contentDescription = "इनबॉक्स में भेजी गई DP / फ़ोटो",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(140.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFFDDE3EE), RoundedCornerShape(12.dp))
                .clickable { onPreviewImage(log.mediaUrl) }
                .testTag("audit_inbox_dp_${log.id}"),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun EmptyAuditTabState(message: String) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = Color(0xFF5D657A),
    )
  }
}
