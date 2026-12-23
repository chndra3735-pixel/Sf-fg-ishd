package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.EntryPattiCategory
import com.example.data.model.SvipAccountStatus
import com.example.data.model.SvipPerkSpec
import com.example.data.model.SvipRechargeRecord
import com.example.data.model.SvipSystem
import com.example.data.model.SvipTierConfig
import com.example.data.model.SvipTierSpec
import com.example.data.model.SwarUserIdentity
import com.example.data.model.UserProfile
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarGold
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SvipBadgePill(
  svipLevel: Int,
  modifier: Modifier = Modifier,
  badgeUrl: String = "",
) {
  if (svipLevel <= 0) return
  val theme = remember(svipLevel) { svipLuxuryThemeFor(svipLevel) }
  val pathScratch = remember { Path() }
  val transition = rememberInfiniteTransition(label = "svipBadgeSheen_${theme.level}")
  val sheen by transition.animateFloat(
    initialValue = -0.35f,
    targetValue = 1.35f,
    animationSpec = infiniteRepeatable(
      tween(durationMillis = (2600 - theme.level * 180).coerceIn(1700, 2600), easing = LinearEasing),
      RepeatMode.Restart,
    ),
    label = "svipPillSheen",
  )
  val pulse by transition.animateFloat(
    initialValue = 0.72f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Reverse),
    label = "svipPillPulse",
  )

  val borderBrush = Brush.horizontalGradient(
    colors = listOf(
      theme.jewelSecondary,
      theme.metallicRim,
      Color.White.copy(alpha = (0.78f + 0.22f * theme.prestigeRatio) * pulse),
      theme.jewelPrimary,
      theme.metallicRim,
      theme.jewelSecondary,
    )
  )

  Surface(
    shape = RoundedCornerShape(999.dp),
    color = Color.Transparent,
    shadowElevation = if (theme.level >= 4) 4.dp else 2.dp,
    modifier = modifier
      .clip(RoundedCornerShape(999.dp))
      .background(
        Brush.horizontalGradient(
          colors = listOf(theme.deepBgStart, theme.deepBgMid, theme.deepBgEnd)
        )
      )
      .border(
        width = if (theme.level >= 4) 1.35.dp else 1.1.dp,
        brush = borderBrush,
        shape = RoundedCornerShape(999.dp),
      )
      .testTag("svip_badge_pill_${theme.level}"),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val bandW = size.width * 0.38f
        val sx = (size.width + bandW) * sheen - bandW
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(
              Color.Transparent,
              theme.champagneHighlight.copy(alpha = (0.18f + 0.22f * theme.prestigeRatio) * pulse),
              Color.Transparent,
            ),
            start = Offset(sx, 0f),
            end = Offset(sx + bandW, size.height),
          )
        )
      }
      Row(
        modifier = Modifier.padding(horizontal = if (theme.level >= 4) 9.dp else 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (badgeUrl.isNotBlank()) {
          AsyncImage(
            model = badgeUrl,
            contentDescription = "SVIP ${theme.level} ब्याज",
            modifier = Modifier
              .size(16.dp)
              .clip(CircleShape)
              .border(0.8.dp, theme.metallicRim, CircleShape),
            contentScale = ContentScale.Crop,
          )
        } else {
          Canvas(modifier = Modifier.size(width = 18.dp, height = 14.dp)) {
            drawRoyalSvipEmblem(
              theme = theme,
              cx = size.width * 0.5f,
              cy = size.height * 0.54f,
              radius = size.minDimension * 0.44f,
              glowPulse = pulse,
              showWings = true,
              path = pathScratch,
            )
          }
        }
        Text(
          text = "SVIP ${theme.level}",
          style = TextStyle(
            brush = Brush.horizontalGradient(
              colors = listOf(
                theme.champagneHighlight,
                theme.metallicRim,
                if (theme.level >= 5) Color(0xFFFFD54F) else theme.jewelPrimary,
                theme.champagneHighlight,
              )
            ),
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp,
          ),
          maxLines = 1,
        )
        if (theme.level >= 3) {
          Box(
            modifier = Modifier
              .size(4.dp)
              .clip(CircleShape)
              .background(if (theme.level == 5) theme.champagneHighlight else theme.metallicRim),
          )
        }
      }
    }
  }
}

@Composable
fun SvipScreenDialog(
  profile: UserProfile?,
  numericId: String,
  svipRecharges: List<SvipRechargeRecord> = emptyList(),
  isAdminUser: Boolean = false,
  isClaimingReward: Boolean = false,
  isRecordingRecharge: Boolean = false,
  onClaimGoldReward: () -> Unit = {},
  onAdminCreditInrRecharge: (numericId: String, amountInrText: String, bonusCoinsText: String) -> Unit = { _, _, _ -> },
  svipConfigs: Map<Int, SvipTierConfig> = emptyMap(),
  isUploadingMedia: Boolean = false,
  onSaveSvipTierConfig: (
    svipLevel: Int,
    frameLink: String,
    frameUri: Uri?,
    badgeLink: String,
    badgeUri: Uri?,
    onDone: () -> Unit,
  ) -> Unit = { _, _, _, _, _, onDone -> onDone() },
  onDismiss: () -> Unit,
) {
  val status = remember(profile) { SvipSystem.statusForProfile(profile) }
  var selectedLevel by remember(status.activeLevel) {
    mutableIntStateOf(if (status.activeLevel in 1..SvipSystem.MAX_SVIP_LEVEL) status.activeLevel else 1)
  }
  val selectedSpec = remember(selectedLevel) { SvipSystem.tierForLevel(selectedLevel) }
  val selectedTierConfig = svipConfigs[selectedSpec.level]
  val selectedFrameUrl = selectedTierConfig?.avatarFrameUrl?.trim().orEmpty()
  val selectedBadgeUrl = selectedTierConfig?.badgeUrl?.trim().orEmpty()
  val activeBadgeUrl = remember(status.activeLevel, svipConfigs) {
    SwarUserIdentity.resolvedSvipBadgeUrl(status.activeLevel, svipConfigs)
  }
  var selectedPerkDetail by remember { mutableStateOf<SvipPerkSpec?>(null) }

  var adminTargetIdInput by remember(numericId) { mutableStateOf(numericId) }
  var adminAmountInrInput by remember { mutableStateOf("5000") }
  var adminBonusCoinsInput by remember { mutableStateOf("0") }
  var showAdminRechargeCard by remember { mutableStateOf(false) }

  val scrollState = rememberScrollState()
  val scope = rememberCoroutineScope()
  var rulesSectionY by remember { mutableIntStateOf(0) }
  val context = LocalContext.current

  val copyIdAction = {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("SwarRoom SVIP ID", numericId))
    Toast.makeText(context, "ID कॉपी हो गई: $numericId", Toast.LENGTH_SHORT).show()
  }

  val shimmerTransition = rememberInfiniteTransition(label = "svipHeroShimmer")
  val heroPulse by shimmerTransition.animateFloat(
    initialValue = 0.72f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse),
    label = "svipHeroPulse",
  )

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(
              Color(0xFF0A0F2E),
              Color(0xFF171147),
              Color(0xFF0E0B26),
              Color(0xFF09071A),
            )
          )
        )
        .drawBehind {
          // Subtle cosmic vertical rays and stage halo matching SVIP hero backdrop
          val cx = size.width / 2f
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(
                selectedSpec.wingGlow.copy(alpha = 0.24f * heroPulse),
                Color(0xFF3E299E).copy(alpha = 0.14f),
                Color.Transparent,
              ),
              center = Offset(cx, size.height * 0.24f),
              radius = size.width * 0.65f,
            ),
            radius = size.width * 0.65f,
            center = Offset(cx, size.height * 0.24f),
          )
          val beamPositions = listOf(0.14f, 0.29f, 0.50f, 0.71f, 0.86f)
          beamPositions.forEachIndexed { idx, fraction ->
            val x = size.width * fraction
            drawLine(
              brush = Brush.verticalGradient(
                colors = listOf(
                  Color.Transparent,
                  Color.White.copy(alpha = if (idx == 2) 0.08f else 0.04f),
                  Color.Transparent,
                )
              ),
              start = Offset(x, 0f),
              end = Offset(x, size.height * 0.45f),
              strokeWidth = if (idx == 2) 34f else 18f,
            )
          }
        }
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("svip_screen_dialog"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(scrollState),
      ) {
        // Top Navigation Bar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("svip_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "वापस जाएं",
              tint = Color.White,
            )
          }
          Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "SVIP",
              style = MaterialTheme.typography.titleLarge,
              color = Color.White,
              fontWeight = FontWeight.ExtraBold,
            )
            if (status.activeLevel > 0) {
              Spacer(modifier = Modifier.width(8.dp))
              SvipBadgePill(
                svipLevel = status.activeLevel,
                badgeUrl = activeBadgeUrl,
              )
            }
          }
          IconButton(
            onClick = {
              scope.launch {
                scrollState.animateScrollTo(rulesSectionY)
              }
            },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("svip_rules_jump_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.HelpOutline,
              contentDescription = "SVIP नियम देखें",
              tint = Color(0xFFD5CEFF),
            )
          }
        }

        // Hero Crest Showcase (Compact & Atmospheric matching reference screenshot)
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          SvipShieldCrest(
            tierSpec = selectedSpec,
            isActiveTier = status.activeLevel >= selectedSpec.level,
            modifier = Modifier
              .size(116.dp)
              .testTag("svip_hero_crest_${selectedSpec.level}"),
          )

          Text(
            text = "SVIP ${selectedSpec.level}",
            style = TextStyle(
              brush = Brush.verticalGradient(
                listOf(
                  Color(0xFFFFF6CC),
                  selectedSpec.rimColor,
                  Color(0xFFC27C12),
                )
              ),
              fontSize = 28.sp,
              fontWeight = FontWeight.Black,
              letterSpacing = 1.sp,
            ),
            modifier = Modifier.testTag("svip_hero_tier_title"),
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
              .clip(RoundedCornerShape(999.dp))
              .clickable {
                scope.launch { scrollState.animateScrollTo(rulesSectionY) }
              }
              .padding(horizontal = 10.dp, vertical = 2.dp),
          ) {
            val subtitleText = when {
              status.activeLevel >= selectedSpec.level -> {
                "सक्रिय SVIP ${status.activeLevel} • ${status.daysRemaining} दिन शेष • लक्ष्य ${SvipSystem.formatInr(selectedSpec.requiredInrMonthly)}"
              }
              else -> {
                "${SvipSystem.formatInr(selectedSpec.requiredInrMonthly)} रीचार्ज (30 दिन) से SVIP ${selectedSpec.level} में अपग्रेड"
              }
            }
            Text(
              text = subtitleText,
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFC5BFE6),
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
              imageVector = Icons.AutoMirrored.Filled.HelpOutline,
              contentDescription = "नियम पढ़ें",
              tint = Color(0xFFA9A2D4),
              modifier = Modifier.size(16.dp),
            )
          }
        }

        // Curved Glowing Horizon Selector Arc (SVIP 1 .. SVIP 5)
        SvipCurvedTierSelector(
          selectedLevel = selectedLevel,
          activeLevel = status.activeLevel,
          onSelectLevel = { selectedLevel = it },
        )

        // Rounded Sheet Container with Trapezoid "SVIP" Tab (Mini Live Showcase first, then 3x3 perks grid)
        Box(
          modifier = Modifier.fillMaxWidth(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 10.dp)
              .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
              .background(
                Brush.verticalGradient(
                  colors = listOf(
                    Color(0xFF171336),
                    Color(0xFF120F28),
                    Color(0xFF0E0B20),
                  )
                )
              )
              .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                  listOf(
                    Color(0x1EFFFFFF),
                    selectedSpec.shieldPrimary.copy(alpha = 0.55f),
                    Color(0x1EFFFFFF),
                  )
                ),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
              )
              .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Spacer(modifier = Modifier.height(6.dp))

            // 0. Always-Visible Top Mini Live Preview Window (Frame + Badge/ब्याज + Typing Box + Entry Patti)
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = Color(0xFF1D1742),
              modifier = Modifier
                .fillMaxWidth()
                .border(
                  width = 1.2.dp,
                  brush = Brush.horizontalGradient(
                    listOf(selectedSpec.rimColor, selectedSpec.shieldPrimary, SwarCyan)
                  ),
                  shape = RoundedCornerShape(16.dp),
                )
                .testTag("svip_top_mini_showcase"),
            ) {
              Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  FramedUserAvatar(
                    url = profile?.avatarUrl.orEmpty(),
                    name = profile?.displayName?.ifBlank { "SVIP ${selectedSpec.level}" } ?: "SVIP ${selectedSpec.level}",
                    avatarSize = 42.dp,
                    frameUrl = selectedFrameUrl,
                    borderColor = selectedSpec.rimColor,
                    borderWidth = 2.dp,
                    modifier = Modifier.testTag("svip_preview_dp_frame_${selectedSpec.level}"),
                  )
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Text(
                      text = "SVIP ${selectedSpec.level} लाइव मिनी प्रीव्यू",
                      style = MaterialTheme.typography.labelLarge,
                      color = selectedSpec.rimColor,
                      fontWeight = FontWeight.ExtraBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = buildString {
                        append(if (selectedFrameUrl.isNotBlank()) "फ्रेम: सेट ✓" else "फ्रेम: डिफ़ॉल्ट")
                        append(" • ")
                        append(if (selectedBadgeUrl.isNotBlank()) "ब्याज: सेट ✓" else "ब्याज: डिफ़ॉल्ट")
                      },
                      style = MaterialTheme.typography.labelSmall,
                      color = Color(0xFFD5CEFF),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  if (selectedBadgeUrl.isNotBlank()) {
                    AsyncImage(
                      model = selectedBadgeUrl,
                      contentDescription = "SVIP ${selectedSpec.level} ब्याज आइकन",
                      modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .border(1.2.dp, selectedSpec.rimColor, CircleShape)
                        .testTag("svip_preview_badge_img_${selectedSpec.level}"),
                      contentScale = ContentScale.Crop,
                    )
                  }
                  SvipBadgePill(
                    svipLevel = selectedSpec.level,
                    badgeUrl = selectedBadgeUrl,
                  )
                }

                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color(0xFF140F31),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("svip_typing_box_preview_card_${selectedSpec.level}"),
                ) {
                  TypingBannerChatBubble(
                    senderName = "SVIP ${selectedSpec.level}",
                    messageText = "इनबॉक्स और वॉइस रूम चैट में चमकता गोल्डन स्टाइल ✨",
                    badgeTag = "SVIP${selectedSpec.level}",
                    bannerUrl = SwarUserIdentity.builtinSvipTypingBannerUrl(selectedSpec.level),
                    svipLevel = selectedSpec.level,
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(6.dp)
                      .testTag("svip_typing_box_live_${selectedSpec.level}"),
                  )
                }

                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color(0xFF140F31),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("svip_entry_patti_preview_card_${selectedSpec.level}"),
                ) {
                  RoyalGoldenEntryBanner(
                    senderName = profile?.displayName?.ifBlank { "SVIP ${selectedSpec.level} सम्राट" } ?: "SVIP ${selectedSpec.level} सम्राट",
                    senderAvatarUrl = profile?.avatarUrl.orEmpty(),
                    entryLevel = selectedSpec.level,
                    frameUrl = selectedFrameUrl,
                    compact = true,
                    entryCategory = EntryPattiCategory.SVIP,
                    svipLevel = selectedSpec.level,
                    userBaseLevel = SwarUserIdentity.levelForProfile(profile).level,
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(4.dp)
                      .testTag("svip_entry_patti_live_${selectedSpec.level}"),
                  )
                }
              }
            }

            // 1. 3x3 Perks Grid matching the screenshot layout
            SvipPerksGridSection(
              selectedSpec = selectedSpec,
              activeUserLevel = status.activeLevel,
              onPerkClick = { selectedPerkDetail = it },
            )

            // 2. Live Progress, 30-Day Validity, Rakhen Banner & Claim Gold Coin Reward Card
            SvipProgressAndStatusCard(
              status = status,
              selectedSpec = selectedSpec,
              numericId = numericId,
              isClaimingReward = isClaimingReward,
              onClaimGoldReward = onClaimGoldReward,
              onCopyId = copyIdAction,
              isAdminUser = isAdminUser,
              showAdminRechargeCard = showAdminRechargeCard,
              onToggleAdminRecharge = { showAdminRechargeCard = !showAdminRechargeCard },
            )

            // Admin Quick INR Recharge Panel (Verified Admin Only)
            if (isAdminUser && showAdminRechargeCard) {
              AdminSvipRechargeCard(
                targetIdInput = adminTargetIdInput,
                onTargetIdChange = { adminTargetIdInput = it.filter { ch -> ch.isDigit() }.take(10) },
                amountInrInput = adminAmountInrInput,
                onAmountInrChange = { adminAmountInrInput = it.filter { ch -> ch.isDigit() }.take(8) },
                bonusCoinsInput = adminBonusCoinsInput,
                onBonusCoinsChange = { adminBonusCoinsInput = it.filter { ch -> ch.isDigit() }.take(12) },
                isRecording = isRecordingRecharge,
                onCreditInr = {
                  onAdminCreditInrRecharge(adminTargetIdInput, adminAmountInrInput, adminBonusCoinsInput)
                },
              )
            }

            // Admin SVIP 1..5 Frame & Badge ("ब्याज") Upload + Link Card
            if (isAdminUser) {
              AdminSvipCosmeticsCard(
                selectedLevel = selectedSpec.level,
                tierSpec = selectedSpec,
                currentConfig = selectedTierConfig,
                isUploadingMedia = isUploadingMedia,
                onSaveConfig = { frLink, frUri, bdgLink, bdgUri ->
                  onSaveSvipTierConfig(selectedSpec.level, frLink, frUri, bdgLink, bdgUri) {}
                },
              )
            }

            // 3. Complete SVIP 1..5 Tier Roadmap (Monthly ₹ Targets)
            SvipTierRoadmapSection(
              selectedLevel = selectedLevel,
              activeLevel = status.activeLevel,
              onSelectTier = { selectedLevel = it },
            )

            // 4. Niyam (Rules: Upgrades, Rakhen, Star Neeche)
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                  rulesSectionY = coords.positionInParent().y.roundToInt()
                },
            ) {
              SvipRulesSection(activeLevel = status.activeLevel)
            }

            // 5. Verified INR Recharge Ledger (when records exist)
            if (svipRecharges.isNotEmpty()) {
              SvipRechargeHistorySection(records = svipRecharges.take(15))
            }

            Spacer(modifier = Modifier.height(12.dp))
          }

          // Top Centered SVIP Trapezoid Notch Tab with Flanking Wing Chevrons (matching screenshot)
          SvipTrapezoidHeaderTab(
            accentColor = selectedSpec.shieldPrimary,
          )
        }
      }
    }
  }

  val perkInfo = selectedPerkDetail
  if (perkInfo != null) {
    val isUnlockedAtSelected = selectedSpec.level >= perkInfo.requiredSvipLevel
    val isUnlockedForUser = status.activeLevel >= perkInfo.requiredSvipLevel
    AlertDialog(
      onDismissRequest = { selectedPerkDetail = null },
      containerColor = Color(0xFF1A1438),
      titleContentColor = Color.White,
      textContentColor = Color(0xFFE0DAF8),
      title = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(
            imageVector = if (isUnlockedAtSelected) Icons.Filled.CheckCircle else Icons.Filled.Lock,
            contentDescription = null,
            tint = if (isUnlockedAtSelected) Color(0xFF4CD964) else Color(0xFFFFB74D),
          )
          Text(perkInfo.titleHindi, fontWeight = FontWeight.ExtraBold)
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(perkInfo.descriptionHindi, style = MaterialTheme.typography.bodyMedium)
          if (perkInfo.id == "chat_bubble") {
            TypingBannerChatBubble(
              senderName = "SVIP ${selectedSpec.level}",
              messageText = "SVIP ${selectedSpec.level} गोल्डन टाइपिंग बबल प्रीव्यू ✨",
              badgeTag = "SVIP${selectedSpec.level}",
              bannerUrl = SwarUserIdentity.builtinSvipTypingBannerUrl(selectedSpec.level),
              svipLevel = selectedSpec.level,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("svip_chat_bubble_preview_${selectedSpec.level}"),
            )
          } else if (perkInfo.id == "gift_float_screen" || perkInfo.id == "wealth_hierarchy") {
            RoyalGoldenEntryBanner(
              senderName = profile?.displayName?.ifBlank { "SVIP ${selectedSpec.level}" } ?: "SVIP ${selectedSpec.level}",
              senderAvatarUrl = profile?.avatarUrl.orEmpty(),
              entryLevel = selectedSpec.level,
              compact = true,
              entryCategory = EntryPattiCategory.SVIP,
              svipLevel = selectedSpec.level,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("svip_entry_perk_preview_${selectedSpec.level}"),
            )
          }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF261F4D),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "अनलॉक आवश्यकता: कम से कम SVIP ${perkInfo.requiredSvipLevel} (${SvipSystem.formatInr(SvipSystem.requiredInrForLevel(perkInfo.requiredSvipLevel))} / माह)",
                style = MaterialTheme.typography.labelMedium,
                color = SwarGold,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = if (isUnlockedForUser) {
                  "आपके खाते (SVIP ${status.activeLevel}) पर यह लाभ अभी सक्रिय है ✓"
                } else {
                  "आपका वर्तमान स्तर: SVIP ${status.activeLevel} • इसे सक्रिय करने के लिए SVIP ${perkInfo.requiredSvipLevel} तक रीचार्ज करें।"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isUnlockedForUser) Color(0xFF81C784) else Color(0xFFC5BFE6),
              )
            }
          }
        }
      },
      confirmButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (perkInfo.id == "gold_coin_reward" && status.isRewardClaimable) {
            Button(
              onClick = {
                onClaimGoldReward()
                selectedPerkDetail = null
              },
              colors = ButtonDefaults.buttonColors(
                containerColor = SwarGold,
                contentColor = Color(0xFF231600),
              ),
            ) {
              Text("क्लेम करें (${status.claimableRewardLabel})", fontWeight = FontWeight.ExtraBold)
            }
          }
          TextButton(onClick = { selectedPerkDetail = null }) {
            Text("ठीक है", color = SwarCyan, fontWeight = FontWeight.Bold)
          }
        }
      },
    )
  }
}

@Composable
private fun SvipTrapezoidHeaderTab(accentColor: Color) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.padding(top = 2.dp),
  ) {
    // Left silver speed-wing stripes
    Canvas(modifier = Modifier.size(width = 34.dp, height = 16.dp)) {
      for (i in 0..2) {
        val x = i * 9f + 2f
        val p = Path().apply {
          moveTo(x, 2f)
          lineTo(x + 7f, 2f)
          lineTo(x + 15f, size.height - 2f)
          lineTo(x + 8f, size.height - 2f)
          close()
        }
        drawPath(p, color = Color(0xFF6B6E9A).copy(alpha = 0.85f - i * 0.12f))
      }
    }

    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .width(156.dp)
        .height(34.dp),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val trapezoid = Path().apply {
          moveTo(0f, 0f)
          lineTo(size.width, 0f)
          lineTo(size.width - 18f, size.height)
          lineTo(18f, size.height)
          close()
        }
        drawPath(
          path = trapezoid,
          brush = Brush.verticalGradient(
            listOf(
              Color(0xFF342E66),
              Color(0xFF241E4A),
            )
          ),
        )
        drawPath(
          path = trapezoid,
          color = accentColor.copy(alpha = 0.55f),
          style = Stroke(width = 2f, join = StrokeJoin.Round),
        )
      }
      Text(
        text = "SVIP",
        style = MaterialTheme.typography.titleSmall,
        color = Color(0xFFF3F2FF),
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.2.sp,
      )
    }

    // Right silver speed-wing stripes
    Canvas(modifier = Modifier.size(width = 34.dp, height = 16.dp)) {
      for (i in 0..2) {
        val x = i * 9f + 2f
        val p = Path().apply {
          moveTo(x + 8f, 2f)
          lineTo(x + 15f, 2f)
          lineTo(x + 7f, size.height - 2f)
          lineTo(x, size.height - 2f)
          close()
        }
        drawPath(p, color = Color(0xFF6B6E9A).copy(alpha = 0.61f + i * 0.12f))
      }
    }
  }
}

@Composable
private fun SvipShieldCrest(
  tierSpec: SvipTierSpec,
  isActiveTier: Boolean,
  modifier: Modifier = Modifier,
) {
  val anim = rememberInfiniteTransition(label = "crestGlow")
  val glow by anim.animateFloat(
    initialValue = 0.6f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(1700, easing = LinearEasing), RepeatMode.Reverse),
    label = "glow",
  )

  Box(
    modifier = modifier,
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width / 2f
      val cy = size.height / 2f
      val unit = size.minDimension / 100f

      // Radial aura halo behind wings
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            tierSpec.wingGlow.copy(alpha = (if (isActiveTier) 0.42f else 0.25f) * glow),
            Color.Transparent,
          ),
          center = Offset(cx, cy),
          radius = 48f * unit,
        ),
        radius = 48f * unit,
        center = Offset(cx, cy),
      )

      // Outer feathered white-silver wings (Left & Right)
      val outerWingBrush = Brush.linearGradient(
        colors = listOf(Color(0xFFFFFFFF), Color(0xFFCBD5E8), Color(0xFF919EBB)),
      )
      val leftWing = Path().apply {
        moveTo(cx - 12f * unit, cy - 10f * unit)
        lineTo(cx - 44f * unit, cy - 22f * unit)
        lineTo(cx - 34f * unit, cy - 8f * unit)
        lineTo(cx - 46f * unit, cy - 2f * unit)
        lineTo(cx - 34f * unit, cy + 7f * unit)
        lineTo(cx - 42f * unit, cy + 16f * unit)
        lineTo(cx - 24f * unit, cy + 20f * unit)
        lineTo(cx - 10f * unit, cy + 24f * unit)
        close()
      }
      drawPath(leftWing, outerWingBrush)

      val rightWing = Path().apply {
        moveTo(cx + 12f * unit, cy - 10f * unit)
        lineTo(cx + 44f * unit, cy - 22f * unit)
        lineTo(cx + 34f * unit, cy - 8f * unit)
        lineTo(cx + 46f * unit, cy - 2f * unit)
        lineTo(cx + 34f * unit, cy + 7f * unit)
        lineTo(cx + 42f * unit, cy + 16f * unit)
        lineTo(cx + 24f * unit, cy + 20f * unit)
        lineTo(cx + 10f * unit, cy + 24f * unit)
        close()
      }
      drawPath(rightWing, outerWingBrush)

      // Inner Golden Wing Accents
      val goldWingBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFFFFF1A8), Color(0xFFD68D00)),
      )
      val leftInnerWing = Path().apply {
        moveTo(cx - 15f * unit, cy - 12f * unit)
        lineTo(cx - 32f * unit, cy - 19f * unit)
        lineTo(cx - 25f * unit, cy + 12f * unit)
        lineTo(cx - 14f * unit, cy + 18f * unit)
        close()
      }
      drawPath(leftInnerWing, goldWingBrush)

      val rightInnerWing = Path().apply {
        moveTo(cx + 15f * unit, cy - 12f * unit)
        lineTo(cx + 32f * unit, cy - 19f * unit)
        lineTo(cx + 25f * unit, cy + 12f * unit)
        lineTo(cx + 14f * unit, cy + 18f * unit)
        close()
      }
      drawPath(rightInnerWing, goldWingBrush)

      // Royal Metallic Top Crown
      val crownPath = Path().apply {
        moveTo(cx - 17f * unit, cy - 21f * unit)
        lineTo(cx - 21f * unit, cy - 35f * unit)
        lineTo(cx - 9f * unit, cy - 27f * unit)
        lineTo(cx, cy - 40f * unit)
        lineTo(cx + 9f * unit, cy - 27f * unit)
        lineTo(cx + 21f * unit, cy - 35f * unit)
        lineTo(cx + 17f * unit, cy - 21f * unit)
        close()
      }
      drawPath(
        path = crownPath,
        brush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), tierSpec.rimColor, Color(0xFFB5BFE0))),
      )

      // Shield Metallic Bezel + Colored Core
      val outerShield = Path().apply {
        moveTo(cx - 21f * unit, cy - 21f * unit)
        lineTo(cx + 21f * unit, cy - 21f * unit)
        lineTo(cx + 21f * unit, cy + 7f * unit)
        lineTo(cx, cy + 31f * unit)
        lineTo(cx - 21f * unit, cy + 7f * unit)
        close()
      }
      drawPath(
        path = outerShield,
        brush = Brush.verticalGradient(listOf(Color(0xFFF4F7FF), Color(0xFF9DA9C7), tierSpec.rimColor)),
      )

      val innerShield = Path().apply {
        moveTo(cx - 16.5f * unit, cy - 16.5f * unit)
        lineTo(cx + 16.5f * unit, cy - 16.5f * unit)
        lineTo(cx + 16.5f * unit, cy + 4.5f * unit)
        lineTo(cx, cy + 25f * unit)
        lineTo(cx - 16.5f * unit, cy + 4.5f * unit)
        close()
      }
      drawPath(
        path = innerShield,
        brush = Brush.verticalGradient(listOf(tierSpec.shieldPrimary, tierSpec.shieldSecondary)),
      )
      drawPath(
        path = innerShield,
        color = Color.White.copy(alpha = 0.72f),
        style = Stroke(width = 1.6f * unit, join = StrokeJoin.Round),
      )

      // Center Gem Diamond
      val diamond = Path().apply {
        moveTo(cx, cy - 12f * unit)
        lineTo(cx + 10.5f * unit, cy - 1f * unit)
        lineTo(cx, cy + 10f * unit)
        lineTo(cx - 10.5f * unit, cy - 1f * unit)
        close()
      }
      drawPath(
        path = diamond,
        brush = Brush.linearGradient(listOf(Color.White, tierSpec.shieldPrimary, tierSpec.rimColor)),
      )
      drawPath(
        path = diamond,
        color = Color.White.copy(alpha = 0.9f),
        style = Stroke(width = 1.5f * unit),
      )

      // Silver Ribbon Banner across bottom of shield
      drawRoundRect(
        brush = Brush.horizontalGradient(listOf(Color(0xFFBCC7E0), Color.White, Color(0xFFB4C0DC))),
        topLeft = Offset(cx - 22f * unit, cy + 11f * unit),
        size = Size(44f * unit, 11f * unit),
        cornerRadius = CornerRadius(4f * unit, 4f * unit),
      )
    }

    Text(
      text = "SVIP${tierSpec.level}",
      fontSize = 11.sp,
      fontWeight = FontWeight.Black,
      color = Color(0xFF1A2142),
      modifier = Modifier.offset(y = 28.dp),
    )
  }
}

@Composable
private fun SvipCurvedTierSelector(
  selectedLevel: Int,
  activeLevel: Int,
  onSelectLevel: (Int) -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 8.dp),
  ) {
    // Convex glowing cosmic horizon line matching the screenshot
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(34.dp)
        .align(Alignment.TopCenter),
    ) {
      val path = Path().apply {
        moveTo(0f, size.height * 0.72f)
        quadraticTo(size.width / 2f, size.height * 0.08f, size.width, size.height * 0.72f)
      }
      drawPath(
        path = path,
        brush = Brush.horizontalGradient(
          listOf(
            Color.Transparent,
            Color(0xFF6B5CE7),
            Color.White.copy(alpha = 0.85f),
            Color(0xFF6B5CE7),
            Color.Transparent,
          )
        ),
        style = Stroke(width = 3.5f, cap = StrokeCap.Round),
      )
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 2.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      SvipSystem.tiers.forEachIndexed { idx, spec ->
        val isSelected = selectedLevel == spec.level
        val isUnlocked = activeLevel >= spec.level
        val arcOffset = when (idx) {
          0, 4 -> 6.dp
          1, 3 -> 1.dp
          else -> (-2).dp
        }
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier
            .weight(1f)
            .offset(y = arcOffset)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onSelectLevel(spec.level) }
            .minimumInteractiveComponentSize()
            .padding(vertical = 2.dp)
            .testTag("svip_tier_tab_${spec.level}"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(if (isSelected) 22.dp else 13.dp)
              .clip(CircleShape)
              .background(
                when {
                  isSelected -> Color.White.copy(alpha = 0.35f)
                  isUnlocked -> spec.shieldPrimary.copy(alpha = 0.85f)
                  else -> Color(0xFF56517A)
                }
              )
              .border(
                width = if (isSelected) 2.5.dp else 1.2.dp,
                color = if (isSelected) Color.White else Color(0x55FFFFFF),
                shape = CircleShape,
              ),
          ) {
            if (isSelected) {
              Box(
                modifier = Modifier
                  .size(11.dp)
                  .clip(CircleShape)
                  .background(Color.White),
              )
            }
          }
          Spacer(modifier = Modifier.height(5.dp))
          Text(
            text = "SVIP ${spec.level}",
            style = MaterialTheme.typography.labelMedium,
            fontSize = if (isSelected) 13.sp else 11.sp,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = when {
              isSelected -> Color.White
              isUnlocked -> spec.shieldPrimary
              else -> Color(0xFF938DBB)
            },
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
private fun SvipProgressAndStatusCard(
  status: SvipAccountStatus,
  selectedSpec: SvipTierSpec,
  numericId: String,
  isClaimingReward: Boolean,
  onClaimGoldReward: () -> Unit,
  onCopyId: () -> Unit,
  isAdminUser: Boolean,
  showAdminRechargeCard: Boolean,
  onToggleAdminRecharge: () -> Unit,
) {
  val targetInrForBar = if (status.activeLevel == selectedSpec.level && status.nextTierLevel != null) {
    status.nextUpgradeTargetInr
  } else {
    selectedSpec.requiredInrMonthly
  }
  val progressFraction = if (targetInrForBar > 0L) {
    (status.cycleRechargeInr.toFloat() / targetInrForBar.toFloat()).coerceIn(0f, 1f)
  } else {
    1f
  }
  val remainingForSelected = (selectedSpec.requiredInrMonthly - status.cycleRechargeInr).coerceAtLeast(0L)

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = Color(0xFF211C45),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, selectedSpec.shieldPrimary.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
      .testTag("svip_progress_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (status.activeLevel > 0) {
              "सक्रिय स्तर: SVIP ${status.activeLevel} • वैधता 30 दिन"
            } else {
              "SVIP अभी सक्रिय नहीं है (स्तर 0)"
            },
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text = if (status.activeLevel > 0 && status.cycleEndMs > 0L) {
              "शेष समय: ${status.daysRemaining} दिन ${status.hoursRemaining} घंटे • समाप्ति: ${SvipSystem.formatExpiryDate(status.cycleEndMs)}"
            } else {
              "SVIP 1 के लिए 1 महीने में ${SvipSystem.formatInr(SvipSystem.requiredInrForLevel(1))} रीचार्ज आवश्यक"
            },
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFC5BFE6),
          )
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFF2E2661),
        ) {
          Text(
            text = "लक्ष्य: ${SvipSystem.formatInr(selectedSpec.requiredInrMonthly)}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = selectedSpec.rimColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }

      // Cycle Progress Bar
      Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "इस 30-दिन चक्र का रीचार्ज: ${SvipSystem.formatInr(status.cycleRechargeInr)}",
            style = MaterialTheme.typography.labelMedium,
            color = SwarCyan,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = if (status.activeLevel == selectedSpec.level && status.nextTierLevel != null) {
              "SVIP ${status.nextTierLevel} हेतु ${SvipSystem.formatInr(status.upgradeRemainingInr)} शेष"
            } else if (status.activeLevel >= selectedSpec.level) {
              "अनलॉक ✓"
            } else {
              "${SvipSystem.formatInr(remainingForSelected)} शेष"
            },
            style = MaterialTheme.typography.labelSmall,
            color = selectedSpec.rimColor,
            fontWeight = FontWeight.SemiBold,
          )
        }
        LinearProgressIndicator(
          progress = { progressFraction },
          color = selectedSpec.shieldPrimary,
          trackColor = Color(0xFF352F66),
          modifier = Modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(999.dp))
            .testTag("svip_progress_bar"),
        )
      }

      // Rakhen (Keep Current Tier) Banner for active SVIP users
      if (status.activeLevel > 0) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (status.isKeepTargetMet) Color(0xFF133827) else Color(0xFF2B2154),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Shield,
              contentDescription = null,
              tint = if (status.isKeepTargetMet) Color(0xFF69F0AE) else selectedSpec.rimColor,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = if (status.isKeepTargetMet) {
                "बनाए रखें (Rakhen) लक्ष्य पूरा ✓ — चक्र समाप्त होने पर SVIP ${status.activeLevel} अगले 30 दिन जारी रहेगा।"
              } else {
                "SVIP ${status.activeLevel} बनाए रखने (Rakhen) के लिए चक्र समाप्ति से पहले ${SvipSystem.formatInr(status.keepRemainingInr)} और रीचार्ज ज़रूरी (नहीं तो स्तर 1 नीचे आएगा)।"
              },
              style = MaterialTheme.typography.labelSmall,
              color = if (status.isKeepTargetMet) Color(0xFFA5F3C7) else Color(0xFFE0D9FF),
            )
          }
        }
      }

      // Claim Gold Coin Reward Button
      if (status.activeLevel > 0) {
        Button(
          onClick = onClaimGoldReward,
          enabled = status.isRewardClaimable && !isClaimingReward,
          colors = ButtonDefaults.buttonColors(
            containerColor = SwarGold,
            contentColor = Color(0xFF231600),
            disabledContainerColor = Color(0xFF342E5C),
            disabledContentColor = Color(0xFFB1ABD4),
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("svip_claim_reward_button"),
        ) {
          if (isClaimingReward) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF231600))
            Spacer(modifier = Modifier.width(8.dp))
          } else {
            Icon(
              imageVector = Icons.Filled.MonetizationOn,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
          }
          Text(
            text = if (status.isRewardClaimable) {
              "सोने का सिक्का इनाम क्लेम करें (${status.claimableRewardLabel} कॉइंस)"
            } else {
              "SVIP ${status.activeLevel} सोने का सिक्का इनाम (${status.claimableRewardLabel}) क्लेम हो चुका ✓"
            },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
          )
        }
      }

      // Account ID & Official INR Recharge Guidance
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFF171333),
          modifier = Modifier
            .weight(1f)
            .clickable(onClick = onCopyId)
            .testTag("svip_copy_id_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "मेरी ID: $numericId",
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(1f),
            )
            Icon(
              imageVector = Icons.Filled.ContentCopy,
              contentDescription = "ID कॉपी करें",
              tint = SwarCyan,
              modifier = Modifier.size(16.dp),
            )
          }
        }
        if (isAdminUser) {
          Button(
            onClick = onToggleAdminRecharge,
            colors = ButtonDefaults.buttonColors(
              containerColor = Color(0xFF31286B),
              contentColor = SwarGold,
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("svip_admin_recharge_toggle"),
          ) {
            Text(
              text = if (showAdminRechargeCard) "बंद करें" else "₹ रीचार्ज (एडमिन)",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.ExtraBold,
            )
          }
        }
      }

      if (!isAdminUser) {
        Text(
          text = "असली पैसे (₹) का रीचार्ज वेरिफाई होते ही आपका SVIP स्तर और 30-दिन की वैधता तुरंत अपडेट हो जाएगी। अपनी 10-अंकों की ID ऊपर से कॉपी करें।",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFADA6D6),
        )
      }
    }
  }
}

@Composable
private fun AdminSvipRechargeCard(
  targetIdInput: String,
  onTargetIdChange: (String) -> Unit,
  amountInrInput: String,
  onAmountInrChange: (String) -> Unit,
  bonusCoinsInput: String,
  onBonusCoinsChange: (String) -> Unit,
  isRecording: Boolean,
  onCreditInr: () -> Unit,
) {
  val parsedInr = amountInrInput.filter { it.isDigit() }.toLongOrNull() ?: 0L
  val canSubmit = targetIdInput.length == 10 && parsedInr in 1L..99_999_999L && !isRecording

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF1D1742),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.2.dp, SwarGold.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
      .testTag("svip_admin_recharge_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "एडमिन ₹ रीचार्ज व SVIP अपग्रेड (वेरिफाइड)",
        style = MaterialTheme.typography.titleSmall,
        color = SwarGold,
        fontWeight = FontWeight.ExtraBold,
      )
      OutlinedTextField(
        value = targetIdInput,
        onValueChange = onTargetIdChange,
        label = { Text("यूज़र की 10-अंक ID") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = svipOutlinedColors(),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("svip_admin_id_input"),
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        SvipSystem.tiers.forEach { tier ->
          FilterChip(
            selected = amountInrInput == tier.requiredInrMonthly.toString(),
            onClick = { onAmountInrChange(tier.requiredInrMonthly.toString()) },
            label = {
              Text(
                text = SvipSystem.formatInr(tier.requiredInrMonthly),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = SwarGold,
              selectedLabelColor = Color(0xFF201500),
              containerColor = Color(0xFF2B245B),
              labelColor = Color.White,
            ),
            modifier = Modifier.testTag("svip_admin_preset_${tier.level}"),
          )
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = amountInrInput,
          onValueChange = onAmountInrChange,
          label = { Text("असली राशि (₹)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          colors = svipOutlinedColors(),
          modifier = Modifier
            .weight(1f)
            .testTag("svip_admin_inr_input"),
        )
        OutlinedTextField(
          value = bonusCoinsInput,
          onValueChange = onBonusCoinsChange,
          label = { Text("वैकल्पिक कॉइंस") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          colors = svipOutlinedColors(),
          modifier = Modifier
            .weight(1f)
            .testTag("svip_admin_bonus_coins_input"),
        )
      }
      Button(
        onClick = onCreditInr,
        enabled = canSubmit,
        colors = ButtonDefaults.buttonColors(
          containerColor = Color(0xFF22B573),
          contentColor = Color.White,
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .testTag("svip_admin_credit_button"),
      ) {
        if (isRecording) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
          Spacer(modifier = Modifier.width(8.dp))
          Text("अपडेट हो रहा है...", fontWeight = FontWeight.Bold)
        } else {
          Text(
            text = "${SvipSystem.formatInr(parsedInr)} रीचार्ज क्रेडिट करें",
            fontWeight = FontWeight.ExtraBold,
          )
        }
      }
    }
  }
}

@Composable
private fun AdminSvipCosmeticsCard(
  selectedLevel: Int,
  tierSpec: SvipTierSpec,
  currentConfig: SvipTierConfig?,
  isUploadingMedia: Boolean,
  onSaveConfig: (
    frameLink: String,
    frameUri: Uri?,
    badgeLink: String,
    badgeUri: Uri?,
  ) -> Unit,
) {
  var frameLinkInput by remember(selectedLevel, currentConfig?.avatarFrameUrl) {
    mutableStateOf(currentConfig?.avatarFrameUrl.orEmpty())
  }
  var pendingFrameUri by remember(selectedLevel) { mutableStateOf<Uri?>(null) }
  var badgeLinkInput by remember(selectedLevel, currentConfig?.badgeUrl) {
    mutableStateOf(currentConfig?.badgeUrl.orEmpty())
  }
  var pendingBadgeUri by remember(selectedLevel) { mutableStateOf<Uri?>(null) }

  val framePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = { uri -> if (uri != null) pendingFrameUri = uri },
  )
  val badgePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = { uri -> if (uri != null) pendingBadgeUri = uri },
  )

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF1D1742),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.2.dp, tierSpec.rimColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
      .testTag("svip_admin_cosmetics_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "👑 SVIP $selectedLevel फ्रेम व ब्याज (बैज) एडमिन सेटअप",
        style = MaterialTheme.typography.titleSmall,
        color = tierSpec.rimColor,
        fontWeight = FontWeight.ExtraBold,
      )

      // 1. SVIP Avatar Frame Upload / Link
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = frameLinkInput,
          onValueChange = { frameLinkInput = it.take(800) },
          label = { Text("SVIP $selectedLevel फ्रेम लिंक (PNG/GIF)") },
          placeholder = { Text("https://... या दाएँ से गैलरी चुनें") },
          leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null, tint = SwarCyan) },
          singleLine = true,
          colors = svipOutlinedColors(),
          modifier = Modifier
            .weight(1f)
            .testTag("svip_admin_frame_link_input"),
        )
        Button(
          onClick = {
            framePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = if (pendingFrameUri != null) Color(0xFF22B573) else Color(0xFF2E2661),
            contentColor = Color.White,
          ),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("svip_admin_frame_pick_button"),
        ) {
          Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "गैलरी से फ्रेम अपलोड करें", modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = if (pendingFrameUri != null) "चुना ✓" else "अपलोड",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      // 2. SVIP Badge ("ब्याज") Upload / Link
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = badgeLinkInput,
          onValueChange = { badgeLinkInput = it.take(800) },
          label = { Text("SVIP $selectedLevel ब्याज / बैज लिंक") },
          placeholder = { Text("https://... या दाएँ से गैलरी चुनें") },
          leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null, tint = tierSpec.rimColor) },
          singleLine = true,
          colors = svipOutlinedColors(),
          modifier = Modifier
            .weight(1f)
            .testTag("svip_admin_badge_link_input"),
        )
        Button(
          onClick = {
            badgePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = if (pendingBadgeUri != null) Color(0xFF22B573) else Color(0xFF2E2661),
            contentColor = Color.White,
          ),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("svip_admin_badge_pick_button"),
        ) {
          Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "गैलरी से ब्याज अपलोड करें", modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = if (pendingBadgeUri != null) "चुना ✓" else "अपलोड",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      Button(
        onClick = {
          onSaveConfig(frameLinkInput, pendingFrameUri, badgeLinkInput, pendingBadgeUri)
          pendingFrameUri = null
          pendingBadgeUri = null
        },
        enabled = !isUploadingMedia,
        colors = ButtonDefaults.buttonColors(
          containerColor = tierSpec.rimColor,
          contentColor = Color(0xFF1F1200),
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .testTag("svip_admin_save_cosmetics_button"),
      ) {
        if (isUploadingMedia) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF1F1200))
          Spacer(modifier = Modifier.width(8.dp))
          Text("अपलोड व सेव हो रहा है...", fontWeight = FontWeight.Bold)
        } else {
          Text(
            text = "SVIP $selectedLevel फ्रेम व ब्याज सेव करें ✓",
            fontWeight = FontWeight.ExtraBold,
          )
        }
      }
    }
  }
}

@Composable
private fun svipOutlinedColors() = OutlinedTextFieldDefaults.colors(
  focusedBorderColor = SwarCyan,
  unfocusedBorderColor = Color(0xFF4B437A),
  focusedTextColor = Color.White,
  unfocusedTextColor = Color.White,
  focusedLabelColor = SwarCyan,
  unfocusedLabelColor = Color(0xFFB9B3DC),
  cursorColor = SwarCyan,
)

@Composable
private fun SvipPerksGridSection(
  selectedSpec: SvipTierSpec,
  activeUserLevel: Int,
  onPerkClick: (SvipPerkSpec) -> Unit,
) {
  val rows = remember { SvipSystem.perks.chunked(3) }
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("svip_perks_grid"),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    rows.forEach { rowPerks ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        rowPerks.forEach { perk ->
          val isUnlockedAtTier = selectedSpec.level >= perk.requiredSvipLevel
          SvipPerkTile(
            perk = perk,
            selectedTier = selectedSpec,
            isUnlocked = isUnlockedAtTier,
            onClick = { onPerkClick(perk) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun SvipPerkTile(
  perk: SvipPerkSpec,
  selectedTier: SvipTierSpec,
  isUnlocked: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val badgeLabel = remember(perk.id, selectedTier.level) {
    perk.shortBadgeForTier(selectedTier.level)
  }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
      .minimumInteractiveComponentSize()
      .padding(horizontal = 4.dp, vertical = 6.dp)
      .testTag("svip_perk_${perk.id}"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(74.dp),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier = Modifier
          .size(68.dp)
          .alpha(if (isUnlocked) 1f else 0.48f),
        contentAlignment = Alignment.Center,
      ) {
        SvipPerkIllustration(
          perkId = perk.id,
          tierSpec = selectedTier,
          modifier = Modifier.fillMaxSize(),
        )
      }

      if (badgeLabel.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 2.dp),
          color = Color(0xFFFFCA3A),
          shadowElevation = 2.dp,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(end = 2.dp, top = 0.dp),
        ) {
          Text(
            text = badgeLabel,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = Color(0xFF281800),
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
          )
        }
      }

      if (!isUnlocked) {
        Surface(
          shape = CircleShape,
          color = Color(0xCC241F4A),
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(end = 6.dp, top = 2.dp)
            .size(22.dp)
            .testTag("svip_perk_lock_${perk.id}"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = "SVIP ${perk.requiredSvipLevel} पर अनलॉक",
              tint = Color(0xFFBDB7DF),
              modifier = Modifier.size(13.dp),
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Text(
      text = perk.titleHindi,
      style = MaterialTheme.typography.labelSmall,
      fontSize = 12.sp,
      color = if (isUnlocked) Color(0xFFEAE8FA) else Color(0xFF837EA8),
      fontWeight = FontWeight.Medium,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      lineHeight = 15.sp,
    )
  }
}

@Composable
private fun SvipPerkIllustration(
  perkId: String,
  tierSpec: SvipTierSpec,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension * 0.42f

    when (perkId) {
      "wealth_hierarchy" -> {
        val shield = Path().apply {
          moveTo(cx - r * 0.72f, cy - r * 0.75f)
          lineTo(cx + r * 0.72f, cy - r * 0.75f)
          lineTo(cx + r * 0.72f, cy + r * 0.25f)
          lineTo(cx, cy + r * 0.92f)
          lineTo(cx - r * 0.72f, cy + r * 0.25f)
          close()
        }
        drawPath(
          path = shield,
          brush = Brush.verticalGradient(listOf(tierSpec.shieldPrimary, tierSpec.shieldSecondary)),
        )
        drawPath(shield, color = Color(0xFFE6EDFF), style = Stroke(width = 4f, join = StrokeJoin.Round))
        val crown = Path().apply {
          moveTo(cx - r * 0.36f, cy - r * 0.1f)
          lineTo(cx - r * 0.42f, cy - r * 0.45f)
          lineTo(cx - r * 0.16f, cy - r * 0.28f)
          lineTo(cx, cy - r * 0.55f)
          lineTo(cx + r * 0.16f, cy - r * 0.28f)
          lineTo(cx + r * 0.42f, cy - r * 0.45f)
          lineTo(cx + r * 0.36f, cy - r * 0.1f)
          close()
        }
        drawPath(crown, color = Color.White.copy(alpha = 0.9f))
      }

      "gold_coin_reward" -> {
        val coinGrad = Brush.radialGradient(listOf(Color(0xFFFFF39E), Color(0xFFFF9800)))
        val offsets = listOf(
          Offset(cx - r * 0.38f, cy + r * 0.28f),
          Offset(cx + r * 0.35f, cy + r * 0.35f),
          Offset(cx - r * 0.15f, cy - r * 0.05f),
          Offset(cx + r * 0.2f, cy + r * 0.04f),
          Offset(cx, cy - r * 0.34f),
        )
        offsets.forEach { pt ->
          drawCircle(brush = coinGrad, radius = r * 0.36f, center = pt)
          drawCircle(color = Color(0xFFFFE57F), radius = r * 0.26f, center = pt, style = Stroke(width = 2.4f))
        }
      }

      "chat_bubble" -> {
        drawRoundRect(
          brush = Brush.horizontalGradient(listOf(tierSpec.shieldSecondary, Color(0xFF0A263D))),
          topLeft = Offset(cx - r * 0.9f, cy - r * 0.58f),
          size = Size(r * 1.8f, r * 1.15f),
          cornerRadius = CornerRadius(18f, 18f),
        )
        drawRoundRect(
          brush = Brush.horizontalGradient(listOf(tierSpec.shieldPrimary, tierSpec.rimColor)),
          topLeft = Offset(cx - r * 0.9f, cy - r * 0.58f),
          size = Size(r * 1.8f, r * 1.15f),
          cornerRadius = CornerRadius(18f, 18f),
          style = Stroke(width = 3.5f),
        )
        // Wing feather + crown accents
        drawLine(
          color = Color.White.copy(alpha = 0.85f),
          start = Offset(cx - r * 0.52f, cy - r * 0.1f),
          end = Offset(cx + r * 0.45f, cy - r * 0.1f),
          strokeWidth = 4f,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = tierSpec.shieldPrimary,
          start = Offset(cx - r * 0.52f, cy + r * 0.16f),
          end = Offset(cx + r * 0.18f, cy + r * 0.16f),
          strokeWidth = 3.5f,
          cap = StrokeCap.Round,
        )
      }

      "dynamic_mic" -> {
        drawCircle(
          brush = Brush.radialGradient(listOf(Color(0xFFFFB74D), Color(0xFFE65100), Color.Transparent)),
          radius = r * 0.95f,
          center = Offset(cx, cy),
        )
        drawCircle(
          brush = Brush.horizontalGradient(listOf(Color(0xFFFFD54F), Color(0xFFFF7043))),
          radius = r * 0.72f,
          center = Offset(cx, cy),
          style = Stroke(width = 4f),
        )
        drawCircle(
          brush = Brush.verticalGradient(listOf(Color(0xFFFFEE58), Color(0xFFFFA000))),
          radius = r * 0.45f,
          center = Offset(cx, cy),
        )
      }

      "svip_emotions" -> {
        drawRoundRect(
          brush = Brush.verticalGradient(listOf(Color(0xFFFFF176), Color(0xFFFFB300))),
          topLeft = Offset(cx - r * 0.65f, cy - r * 0.65f),
          size = Size(r * 1.3f, r * 1.3f),
          cornerRadius = CornerRadius(20f, 20f),
        )
        // Cool dark sunglasses
        drawRoundRect(
          color = Color(0xFF151822),
          topLeft = Offset(cx - r * 0.48f, cy - r * 0.25f),
          size = Size(r * 0.44f, r * 0.26f),
          cornerRadius = CornerRadius(6f, 6f),
        )
        drawRoundRect(
          color = Color(0xFF151822),
          topLeft = Offset(cx + r * 0.04f, cy - r * 0.25f),
          size = Size(r * 0.44f, r * 0.26f),
          cornerRadius = CornerRadius(6f, 6f),
        )
        drawLine(
          color = Color(0xFF151822),
          start = Offset(cx - r * 0.26f, cy + r * 0.25f),
          end = Offset(cx + r * 0.26f, cy + r * 0.22f),
          strokeWidth = 3.5f,
          cap = StrokeCap.Round,
        )
      }

      "list_topping" -> {
        drawRoundRect(
          color = Color(0xFFF3F5FC),
          topLeft = Offset(cx - r * 0.85f, cy - r * 0.72f),
          size = Size(r * 1.7f, r * 1.44f),
          cornerRadius = CornerRadius(12f, 12f),
        )
        // Top spotlight gold bar
        drawRoundRect(
          brush = Brush.horizontalGradient(listOf(Color(0xFFFFD54F), Color(0xFFFF8F00))),
          topLeft = Offset(cx - r * 0.7f, cy - r * 0.54f),
          size = Size(r * 1.4f, r * 0.34f),
          cornerRadius = CornerRadius(6f, 6f),
        )
        drawRoundRect(
          color = Color(0xFFD5DCEB),
          topLeft = Offset(cx - r * 0.7f, cy - r * 0.05f),
          size = Size(r * 1.15f, r * 0.22f),
          cornerRadius = CornerRadius(5f, 5f),
        )
        drawRoundRect(
          color = Color(0xFFD5DCEB),
          topLeft = Offset(cx - r * 0.7f, cy + r * 0.32f),
          size = Size(r * 0.95f, r * 0.22f),
          cornerRadius = CornerRadius(5f, 5f),
        )
      }

      "gift_float_screen" -> {
        drawRoundRect(
          brush = Brush.horizontalGradient(listOf(Color(0xFFD32F2F), Color(0xFFE65100), Color(0xFFFFB300))),
          topLeft = Offset(cx - r * 0.98f, cy - r * 0.32f),
          size = Size(r * 1.96f, r * 0.64f),
          cornerRadius = CornerRadius(999f, 999f),
        )
        drawCircle(color = Color.White, radius = r * 0.25f, center = Offset(cx - r * 0.65f, cy))
        drawLine(
          color = Color(0xFFFFF59D),
          start = Offset(cx - r * 0.28f, cy - r * 0.07f),
          end = Offset(cx + r * 0.58f, cy - r * 0.07f),
          strokeWidth = 4f,
          cap = StrokeCap.Round,
        )
      }

      "custom_frame" -> {
        drawCircle(
          brush = Brush.sweepGradient(listOf(Color(0xFFFFD54F), Color(0xFFD32F2F), Color(0xFFFFB300), Color(0xFFFFD54F))),
          radius = r * 0.86f,
          center = Offset(cx, cy),
          style = Stroke(width = 9f),
        )
        drawCircle(
          color = Color(0xFFFFF176),
          radius = r * 0.58f,
          center = Offset(cx, cy),
        )
        val topCrown = Path().apply {
          moveTo(cx - r * 0.32f, cy - r * 0.68f)
          lineTo(cx - r * 0.36f, cy - r * 0.98f)
          lineTo(cx, cy - r * 0.85f)
          lineTo(cx + r * 0.36f, cy - r * 0.98f)
          lineTo(cx + r * 0.32f, cy - r * 0.68f)
          close()
        }
        drawPath(topCrown, color = Color(0xFFFFE066))
      }

      else -> {
        // server_wide_gift_news
        val leftWing = Path().apply {
          moveTo(cx - r * 0.4f, cy - r * 0.1f)
          lineTo(cx - r * 0.95f, cy - r * 0.55f)
          lineTo(cx - r * 0.72f, cy + r * 0.2f)
          close()
        }
        val rightWing = Path().apply {
          moveTo(cx + r * 0.4f, cy - r * 0.1f)
          lineTo(cx + r * 0.95f, cy - r * 0.55f)
          lineTo(cx + r * 0.72f, cy + r * 0.2f)
          close()
        }
        drawPath(leftWing, color = Color(0xFFFFE082))
        drawPath(rightWing, color = Color(0xFFFFE082))
        drawRoundRect(
          brush = Brush.horizontalGradient(listOf(Color(0xFFFFA000), Color(0xFFE53935), Color(0xFFFFD54F))),
          topLeft = Offset(cx - r * 0.9f, cy - r * 0.22f),
          size = Size(r * 1.8f, r * 0.52f),
          cornerRadius = CornerRadius(14f, 14f),
        )
      }
    }
  }
}

@Composable
private fun SvipTierRoadmapSection(
  selectedLevel: Int,
  activeLevel: Int,
  onSelectTier: (Int) -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("svip_tier_roadmap"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "सभी SVIP स्तर व मासिक लक्ष्य (₹)",
      style = MaterialTheme.typography.titleSmall,
      color = Color.White,
      fontWeight = FontWeight.ExtraBold,
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      SvipSystem.tiers.forEach { spec ->
        val isSelected = selectedLevel == spec.level
        val isOwned = activeLevel >= spec.level
        Surface(
          onClick = { onSelectTier(spec.level) },
          shape = RoundedCornerShape(14.dp),
          color = if (isSelected) Color(0xFF282159) else Color(0xFF1A153A),
          modifier = Modifier
            .widthIn(min = 122.dp)
            .border(
              width = if (isSelected) 1.5.dp else 1.dp,
              color = if (isSelected) spec.rimColor else Color(0xFF2E285E),
              shape = RoundedCornerShape(14.dp),
            )
            .testTag("svip_roadmap_card_${spec.level}"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "SVIP ${spec.level}",
                style = MaterialTheme.typography.labelLarge,
                color = spec.rimColor,
                fontWeight = FontWeight.ExtraBold,
              )
              if (isOwned) {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = "सक्रिय",
                  tint = Color(0xFF69F0AE),
                  modifier = Modifier.size(14.dp),
                )
              }
            }
            Text(
              text = "${SvipSystem.formatInr(spec.requiredInrMonthly)} / 30 दिन",
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "कॉइन इनाम: ${spec.rewardCoinsLabel}",
              style = MaterialTheme.typography.labelSmall,
              color = SwarCyan,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SvipRulesSection(activeLevel: Int) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("svip_rules_section"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.WorkspacePremium,
        contentDescription = null,
        tint = SwarGold,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = "नियम (SVIP वैधता व अपग्रेड नियम)",
        style = MaterialTheme.typography.titleSmall,
        color = Color.White,
        fontWeight = FontWeight.ExtraBold,
      )
    }

    SvipRuleCard(
      badge = "Upgrades • अपग्रेड",
      title = "1. अपग्रेड नियम (30 दिनों के भीतर तुरंत बढ़ोतरी)",
      body = "प्रत्येक SVIP स्तर की वैधता 30 दिनों की होती है। यदि 30 दिनों के भीतर आप अगले स्तर का रीचार्ज लक्ष्य (SVIP 1: ₹5,000, SVIP 2: ₹10,000, SVIP 3: ₹20,000, SVIP 4: ₹50,000, SVIP 5: ₹1,00,000) पूरा कर लेते हैं, तो आपका स्तर तुरंत अपग्रेड हो जाएगा, नई 30-दिन वैधता शुरू होगी और चक्र प्रगति रीसेट हो जाएगी।",
      accentColor = Color(0xFF4CD964),
      icon = Icons.AutoMirrored.Filled.TrendingUp,
      tag = "svip_rule_upgrades",
    )

    SvipRuleCard(
      badge = "Rakhen • बनाए रखें",
      title = "2. बनाए रखें (समान स्तर नवीनीकरण)",
      body = "यदि 30 दिनों का चक्र समाप्त होने पर आपने अपने वर्तमान SVIP स्तर का मासिक रीचार्ज लक्ष्य पूरा कर लिया है${if (activeLevel > 0) " (आपके SVIP $activeLevel हेतु ${SvipSystem.formatInr(SvipSystem.requiredInrForLevel(activeLevel))})" else ""}, तो आपका स्तर कम नहीं होगा — आपका वही SVIP स्तर अगले 30 दिनों के लिए फिर से सक्रिय रहेगा और प्रगति शून्य से शुरू होगी।",
      accentColor = SwarCyan,
      icon = Icons.Filled.Shield,
      tag = "svip_rule_rakhen",
    )

    SvipRuleCard(
      badge = "Star Neeche • स्तर नीचे",
      title = "3. स्तर नीचे (लक्ष्य अधूरा रहने पर)",
      body = "यदि महीने / 30 दिन की अवधि के अंत में आपके वर्तमान SVIP स्तर का न्यूनतम रीचार्ज लक्ष्य पूरा नहीं होता है, तो आपका SVIP स्तर 1 लेवल नीचे आ जाएगा (जैसे SVIP 3 → SVIP 2)। यदि SVIP 1 का लक्ष्य पूरा नहीं होता है, तो SVIP 1 हटा दिया जाएगा (स्तर 0)।",
      accentColor = Color(0xFFFF7043),
      icon = Icons.AutoMirrored.Filled.TrendingDown,
      tag = "svip_rule_star_neeche",
    )
  }
}

@Composable
private fun SvipRuleCard(
  badge: String,
  title: String,
  body: String,
  accentColor: Color,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  tag: String,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF1A153A),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, accentColor.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
      .testTag(tag),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = accentColor.copy(alpha = 0.16f),
        ) {
          Text(
            text = badge,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = Color.White,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall,
        color = Color(0xFFCDC7EB),
        lineHeight = 18.sp,
      )
    }
  }
}

@Composable
private fun SvipRechargeHistorySection(records: List<SvipRechargeRecord>) {
  val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("svip_recharge_history"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "हाल के ₹ रीचार्ज रिकॉर्ड (${records.size})",
      style = MaterialTheme.typography.titleSmall,
      color = Color.White,
      fontWeight = FontWeight.ExtraBold,
    )
    records.forEach { rec ->
      val whenStr = rec.createdAt?.toDate()?.let { fmt.format(it) } ?: "अभी"
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1A153A),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${SvipSystem.formatInr(rec.amountInr)} रीचार्ज • SVIP ${rec.previousSvipLevel} → SVIP ${rec.newSvipLevel}",
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "$whenStr" + if (rec.bonusCoinsGranted > 0L) " • +${SwarUserIdentity.formatIndianNumber(rec.bonusCoinsGranted)} कॉइंस" else "",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFFAEA8D6),
            )
          }
          SvipBadgePill(svipLevel = rec.newSvipLevel.toInt())
        }
      }
    }
  }
}
