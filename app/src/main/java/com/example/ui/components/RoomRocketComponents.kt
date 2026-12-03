package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.RocketContributorUi
import com.example.data.model.RocketLaunchEvent
import com.example.data.model.RocketPodiumTierShare
import com.example.data.model.RocketTierConfig
import com.example.data.model.RoomRocketState
import com.example.data.model.SwarUserIdentity
import com.example.ui.theme.SwarCoral
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarGold
import com.example.ui.theme.SwarMint
import com.example.ui.theme.SwarViolet
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun RoomRocketCompactWidget(
  rocketState: RoomRocketState?,
  onOpenDetails: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val rocketLevel = (rocketState?.rocketLevel ?: 1).coerceIn(1, 5)
  val spec = remember(rocketLevel) { SwarUserIdentity.rocketTierSpec(rocketLevel) }
  val leader = remember(rocketState) {
    SwarUserIdentity.rankedRocketContributors(rocketState).firstOrNull()
  }

  val pulseTransition = rememberInfiniteTransition(label = "rocket_widget_pulse")
  val rocketFloat by pulseTransition.animateFloat(
    initialValue = -3.2f,
    targetValue = 3.2f,
    animationSpec = infiniteRepeatable(
      animation = tween(1050, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "rocket_float",
  )
  val flamePulse by pulseTransition.animateFloat(
    initialValue = 0.85f,
    targetValue = 1.18f,
    animationSpec = infiniteRepeatable(
      animation = tween(160, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "rocket_flame_pulse",
  )
  val glowAlpha by pulseTransition.animateFloat(
    initialValue = 0.45f,
    targetValue = 0.92f,
    animationSpec = infiniteRepeatable(
      animation = tween(950, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "rocket_glow",
  )

  val density = LocalDensity.current

  Surface(
    onClick = onOpenDetails,
    color = Color.Transparent,
    shape = RoundedCornerShape(18.dp),
    shadowElevation = 0.dp,
    modifier = modifier
      .size(width = 86.dp, height = 114.dp)
      .testTag("room_rocket_widget"),
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .testTag("room_rocket_canvas"),
    ) {
      val wPx = constraints.maxWidth.toFloat()
      val hPx = constraints.maxHeight.toFloat()
      val rocketFloatPx = with(density) { rocketFloat.dp.toPx() }
      val bodyW = wPx * 0.44f
      val bodyH = hPx * 0.56f
      val tierStretch = 1f + (rocketLevel - 1) * 0.035f
      val effectiveBodyH = bodyH * tierStretch
      val centerX = wPx * 0.5f
      val centerY = hPx * 0.43f + rocketFloatPx
      val portholeR = bodyW * (0.27f + (rocketLevel - 1) * 0.01f)
      val portholeCenterY = centerY - effectiveBodyH * 0.08f

      Canvas(modifier = Modifier.fillMaxSize()) {
        // Subtle ambient aura behind floating crystal rocket so it stands out cleanly on any theme
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              spec.primaryColor.copy(alpha = glowAlpha * 0.28f),
              Color.Transparent,
            ),
            center = Offset(centerX, centerY),
            radius = (wPx * 0.48f).coerceAtLeast(10f),
          ),
          radius = (wPx * 0.48f).coerceAtLeast(10f),
          center = Offset(centerX, centerY),
        )

        drawRoyalRocketShip(
          centerX = centerX,
          centerY = centerY,
          bodyWidth = bodyW,
          bodyHeight = bodyH,
          primaryColor = spec.primaryColor,
          flameColor = spec.flameColor,
          flamePulse = flamePulse,
          ascentProgress = 0.40f,
          rocketLevel = rocketLevel,
        )
      }

      // Leader (#1) DP Nestled Directly Inside the Rocket's Circular Porthole Window
      if (leader != null) {
        val dpDiameterPx = (portholeR * 1.90f).coerceAtLeast(16f)
        val dpSize = with(density) { dpDiameterPx.toDp() }
        UserAvatar(
          url = leader.avatarUrl,
          name = leader.displayName,
          size = dpSize,
          borderColor = Color.White.copy(alpha = 0.9f),
          borderWidth = 1.dp,
          modifier = Modifier
            .offset {
              IntOffset(
                x = (centerX - dpDiameterPx * 0.5f).roundToInt(),
                y = (portholeCenterY - dpDiameterPx * 0.5f).roundToInt(),
              )
            }
            .testTag("room_rocket_leader_dp"),
        )
      }

      // Tiny Minimal LV Pill Indicating Active Tier (e.g. LV.1 -> LV.2) Without Clutter or %
      Surface(
        color = Color(0xCC160933),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 2.dp)
          .border(0.8.dp, spec.primaryColor.copy(alpha = 0.85f), RoundedCornerShape(6.dp)),
      ) {
        Text(
          text = "LV.$rocketLevel",
          color = SwarGold,
          fontSize = 8.sp,
          fontWeight = FontWeight.ExtraBold,
          modifier = Modifier
            .padding(horizontal = 5.dp, vertical = 1.dp)
            .testTag("room_rocket_level_text"),
        )
      }
    }
  }
}

@Composable
fun RocketDetailsDialog(
  rocketState: RoomRocketState?,
  rocketTierConfigs: Map<Int, RocketTierConfig> = emptyMap(),
  isAdminUser: Boolean = false,
  isUploadingMedia: Boolean = false,
  onSaveRocketTierConfig: (
    rocketLevel: Int,
    frameLink: String,
    frameUri: Uri?,
    onDone: () -> Unit,
  ) -> Unit = { _, _, _, onDone -> onDone() },
  onDismiss: () -> Unit,
) {
  val rocketLevel = (rocketState?.rocketLevel ?: 1).coerceIn(1, 5)
  var inspectedLevel by remember(rocketLevel) { mutableIntStateOf(rocketLevel) }
  val activeSpec = remember(rocketLevel) { SwarUserIdentity.rocketTierSpec(rocketLevel) }
  val inspectedSpec = remember(inspectedLevel) { SwarUserIdentity.rocketTierSpec(inspectedLevel) }
  val inspectedFrameUrl = rocketTierConfigs[inspectedLevel]?.avatarFrameUrl?.trim().orEmpty()
  var frameLinkInput by remember(inspectedLevel, inspectedFrameUrl) {
    mutableStateOf(inspectedFrameUrl)
  }
  val framePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = { uri ->
      if (uri != null) {
        onSaveRocketTierConfig(inspectedLevel, "", uri) {}
      }
    },
  )
  val targetCoins = (rocketState?.targetCoins ?: activeSpec.targetCoins).coerceAtLeast(1L)
  val currentCoins = (rocketState?.currentCoins ?: 0L).coerceIn(0L, targetCoins)
  val remainingCoins = (targetCoins - currentCoins).coerceAtLeast(0L)
  val progress = (currentCoins.toFloat() / targetCoins.toFloat()).coerceIn(0f, 1f)
  val displayProgress = when {
    inspectedLevel < rocketLevel -> 1f
    inspectedLevel == rocketLevel -> progress
    else -> 0f
  }
  val displayPercent = (displayProgress * 100f).roundToInt().coerceIn(0, 100)
  val contributors = remember(rocketState) { SwarUserIdentity.rankedRocketContributors(rocketState) }
  val top1Share = remember(inspectedLevel) { SwarUserIdentity.podiumShareForRank(inspectedLevel, 1) }
  val top2Share = remember(inspectedLevel) { SwarUserIdentity.podiumShareForRank(inspectedLevel, 2) }
  val top3Share = remember(inspectedLevel) { SwarUserIdentity.podiumShareForRank(inspectedLevel, 3) }

  val scrollState = rememberScrollState()
  val coroutineScope = rememberCoroutineScope()

  val stageInfinite = rememberInfiniteTransition(label = "dialog_stage_rocket")
  val rocketHover by stageInfinite.animateFloat(
    initialValue = -4f,
    targetValue = 4f,
    animationSpec = infiniteRepeatable(
      animation = tween(1150, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "dialog_rocket_hover",
  )
  val flamePulse by stageInfinite.animateFloat(
    initialValue = 0.88f,
    targetValue = 1.18f,
    animationSpec = infiniteRepeatable(
      animation = tween(160, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "dialog_rocket_flame",
  )

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false,
    ),
  ) {
    Surface(
      color = Color(0xFF19083A),
      shape = RectangleShape,
      modifier = Modifier
        .fillMaxSize()
        .testTag("rocket_details_dialog"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(Color(0xFF240B4F), Color(0xFF1A073B), Color(0xFF280C56))
            )
          )
          .statusBarsPadding()
          .navigationBarsPadding()
          .imePadding()
          .verticalScroll(scrollState)
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // 1. Royal Neon Rocket Launchpad Stage (Matches Screenshot Layout)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(322.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
              Brush.radialGradient(
                colors = listOf(Color(0xFF471A8F), Color(0xFF230A4C), Color(0xFF13042C)),
              )
            )
            .border(1.dp, Color(0x44E0B3FF), RoundedCornerShape(20.dp)),
        ) {
          // Center Glowing Launchpad Disc + Hero Crystal Rocket
          Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Soft cosmic stars
            for (i in 0 until 18) {
              val sx = ((i * 53 + 17) % 100) / 100f * w
              val sy = ((i * 37 + 11) % 85) / 100f * h
              drawCircle(Color.White.copy(alpha = 0.25f + (i % 3) * 0.12f), radius = if (i % 2 == 0) 1.6f else 1.1f, center = Offset(sx, sy))
            }

            // Glowing Neon Launchpad Pedestal Disc
            val padY = h * 0.80f
            val padW = w * 0.56f
            val padH = h * 0.14f
            drawOval(
              brush = Brush.radialGradient(
                colors = listOf(Color(0x66FF4DCA), Color(0x33A855F7), Color.Transparent),
                center = Offset(w * 0.5f, padY),
                radius = padW * 0.65f,
              ),
              topLeft = Offset(w * 0.5f - padW * 0.6f, padY - padH * 0.7f),
              size = Size(padW * 1.2f, padH * 1.4f),
            )
            drawOval(
              color = Color(0xFF311163),
              topLeft = Offset(w * 0.5f - padW * 0.5f, padY - padH * 0.5f),
              size = Size(padW, padH),
            )
            drawOval(
              brush = Brush.horizontalGradient(listOf(Color(0xFFEA4CFF), Color.White, Color(0xFFEA4CFF))),
              topLeft = Offset(w * 0.5f - padW * 0.5f, padY - padH * 0.5f),
              size = Size(padW, padH),
              style = Stroke(width = 3.dp.toPx()),
            )
            drawOval(
              brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.85f), Color(0xFF70E8FF), Color.Transparent)),
              topLeft = Offset(w * 0.5f - padW * 0.28f, padY - padH * 0.26f),
              size = Size(padW * 0.56f, padH * 0.52f),
            )

            // Large Sculpted Crystal Rocket Hovering Over Launchpad
            val heroBodyW = minOf(w * 0.23f, 88.dp.toPx())
            val heroBodyH = heroBodyW * 2.42f
            drawRoyalRocketShip(
              centerX = w * 0.5f,
              centerY = h * 0.43f + rocketHover.dp.toPx(),
              bodyWidth = heroBodyW,
              bodyHeight = heroBodyH,
              primaryColor = inspectedSpec.primaryColor,
              flameColor = inspectedSpec.flameColor,
              flamePulse = flamePulse,
              ascentProgress = 0.42f,
              rocketLevel = inspectedLevel,
            )
          }

          // Top-Left Active Level Orb (1..5)
          Box(
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(8.dp)
              .size(42.dp)
              .clip(CircleShape)
              .background(
                Brush.radialGradient(listOf(Color(0xFF9C27B0), Color(0xFF4A148C)))
              )
              .border(2.dp, Color(0xFFE0B3FF), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "$inspectedLevel",
              color = Color.White,
              fontSize = 18.sp,
              fontWeight = FontWeight.ExtraBold,
            )
          }

          // Left Vertical 5-Tier Rocket Selection Rail (LV.5 Top -> LV.1 Bottom)
          Surface(
            color = Color(0x70230D4E),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .align(Alignment.BottomStart)
              .padding(start = 6.dp, bottom = 8.dp)
              .width(56.dp)
              .border(1.dp, Color(0x66D09EFF), RoundedCornerShape(14.dp)),
          ) {
            Column(
              modifier = Modifier.padding(4.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              listOf(5, 4, 3, 2, 1).forEach { lvl ->
                val tier = SwarUserIdentity.rocketTierSpec(lvl)
                val isSelected = lvl == inspectedLevel
                val isCurrent = lvl == rocketLevel
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(45.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSelected) tier.primaryColor.copy(alpha = 0.25f) else Color(0x330A0318))
                    .border(
                      width = if (isSelected) 1.5.dp else 0.8.dp,
                      color = if (isSelected) Color.White else tier.primaryColor.copy(alpha = 0.35f),
                      shape = RoundedCornerShape(9.dp),
                    )
                    .clickable { inspectedLevel = lvl }
                    .testTag("rocket_tier_row_${tier.level}"),
                ) {
                  Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRoyalRocketShip(
                      centerX = size.width * 0.45f,
                      centerY = size.height * 0.46f,
                      bodyWidth = size.width * 0.28f,
                      bodyHeight = size.height * 0.56f,
                      primaryColor = tier.primaryColor,
                      flameColor = tier.flameColor,
                      flamePulse = if (isSelected) flamePulse else 0.92f,
                      ascentProgress = 0.35f,
                      rocketLevel = tier.level,
                    )
                  }
                  Surface(
                    color = if (isCurrent) SwarGold else Color(0xAA160932),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .padding(2.dp),
                  ) {
                    Text(
                      text = "LV.${tier.level}",
                      color = if (isCurrent) Color(0xFF1A0D00) else Color.White,
                      fontSize = 6.5.sp,
                      fontWeight = FontWeight.ExtraBold,
                      modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp),
                    )
                  }
                }
              }
            }
          }

          // Center Bottom Tier Info Pill
          Surface(
            color = Color(0xAA14062E),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .padding(bottom = 8.dp)
              .border(1.dp, inspectedSpec.primaryColor.copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
          ) {
            Text(
              text = "LV.$inspectedLevel • ${inspectedSpec.titleHindi}",
              color = Color.White,
              fontSize = 10.sp,
              fontWeight = FontWeight.ExtraBold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }

          // Right Side: Vertical Neon Plasma Capsule Gauge + Golden % Flag + [X / ? / 📋] Action Buttons
          Column(
            modifier = Modifier
              .align(Alignment.CenterEnd)
              .padding(end = 6.dp, top = 8.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            // Vertical Energy Capsule Tube + Sliding Golden % Flag
            Box(
              modifier = Modifier
                .width(74.dp)
                .height(150.dp),
              contentAlignment = Alignment.CenterEnd,
            ) {
              val tubeHeight = 142.dp
              val flagTravelDp = (tubeHeight - 24.dp) * (1f - displayProgress)

              // Cylindrical Glass & Chrome Capsule Tube
              Box(
                modifier = Modifier
                  .padding(end = 4.dp)
                  .width(24.dp)
                  .height(tubeHeight),
              ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val tw = size.width
                  val th = size.height
                  val capH = 10.dp.toPx()
                  val bodyTop = capH * 0.6f
                  val bodyH = th - capH * 1.2f

                  // Glass cylinder background
                  drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(Color(0x66FFFFFF), Color(0x28A78BFA), Color(0x55FFFFFF))),
                    topLeft = Offset(0f, bodyTop),
                    size = Size(tw, bodyH),
                    cornerRadius = CornerRadius(tw * 0.45f, tw * 0.45f),
                  )

                  // Filled glowing plasma energy rising from bottom
                  if (displayProgress > 0.01f) {
                    val fillH = (bodyH * displayProgress).coerceAtLeast(8f)
                    drawRoundRect(
                      brush = Brush.verticalGradient(
                        listOf(SwarCyan, Color(0xFFB35CFF), Color(0xFF7C3AED)),
                      ),
                      topLeft = Offset(2f, bodyTop + bodyH - fillH),
                      size = Size(tw - 4f, fillH),
                      cornerRadius = CornerRadius(tw * 0.4f, tw * 0.4f),
                    )
                  }

                  // Left specular glass streak
                  drawRoundRect(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(tw * 0.18f, bodyTop + 6f),
                    size = Size(tw * 0.18f, bodyH - 12f),
                    cornerRadius = CornerRadius(4f, 4f),
                  )

                  // Outer glass rim
                  drawRoundRect(
                    color = Color.White.copy(alpha = 0.7f),
                    topLeft = Offset(0f, bodyTop),
                    size = Size(tw, bodyH),
                    cornerRadius = CornerRadius(tw * 0.45f, tw * 0.45f),
                    style = Stroke(width = 1.4.dp.toPx()),
                  )

                  // Metallic chrome top & bottom end caps
                  val capBrush = Brush.horizontalGradient(listOf(Color(0xFF7B849E), Color.White, Color(0xFF6B7390)))
                  drawRoundRect(
                    brush = capBrush,
                    topLeft = Offset(-1f, 0f),
                    size = Size(tw + 2f, capH),
                    cornerRadius = CornerRadius(capH * 0.5f, capH * 0.5f),
                  )
                  drawRoundRect(
                    brush = capBrush,
                    topLeft = Offset(-1f, th - capH),
                    size = Size(tw + 2f, capH),
                    cornerRadius = CornerRadius(capH * 0.5f, capH * 0.5f),
                  )
                }
              }

              // Golden % Pointer Flag Positioned at Exact Fill Height
              Surface(
                color = SwarGold,
                shape = RoundedCornerShape(6.dp),
                shadowElevation = 4.dp,
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .offset(y = flagTravelDp)
                  .border(1.dp, Color(0xFFFFF4C2), RoundedCornerShape(6.dp))
                  .testTag("rocket_details_percent_flag"),
              ) {
                Text(
                  text = "$displayPercent%",
                  color = Color(0xFF1F1100),
                  fontSize = 11.sp,
                  fontWeight = FontWeight.ExtraBold,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
              }
            }

            // 3 Stacked Square Purple Action Buttons ([X], [?], [📋])
            Column(
              verticalArrangement = Arrangement.spacedBy(5.dp),
              horizontalAlignment = Alignment.End,
            ) {
              Surface(
                onClick = onDismiss,
                color = Color(0xFF3E1878),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .size(34.dp)
                  .border(1.2.dp, Color(0xFFD59BFF), RoundedCornerShape(10.dp))
                  .testTag("close_rocket_details_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.Filled.Close, contentDescription = "बंद करें", tint = Color.White, modifier = Modifier.size(18.dp))
                }
              }
              Surface(
                onClick = {
                  coroutineScope.launch { scrollState.animateScrollTo(380) }
                },
                color = Color(0xFF3E1878),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .size(34.dp)
                  .border(1.2.dp, Color(0xFFD59BFF), RoundedCornerShape(10.dp)),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "रॉकेट नियम", tint = Color.White, modifier = Modifier.size(18.dp))
                }
              }
              Surface(
                onClick = {
                  coroutineScope.launch { scrollState.animateScrollTo(scrollState.maxValue) }
                },
                color = Color(0xFF3E1878),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .size(34.dp)
                  .border(1.2.dp, Color(0xFFD59BFF), RoundedCornerShape(10.dp)),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.AutoMirrored.Filled.ListAlt, contentDescription = "भागीदार सूची", tint = Color.White, modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }

        // 1b. Selected Rocket Tier Reward Summary Strip (Instant updates when clicking LV.1 .. LV.5)
        Surface(
          color = Color(0xFF260E54),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, inspectedSpec.primaryColor.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .testTag("rocket_tier_reward_summary"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "LV.$inspectedLevel इनाम विवरण (टॉप-3 शेयर)",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
              )
              Text(
                text = "लक्ष्य: ${SwarUserIdentity.formatIndianNumber(inspectedSpec.targetCoins)} 🪙",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD9CFFF),
                fontWeight = FontWeight.Bold,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                color = SwarCyan.copy(alpha = 0.18f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.border(1.dp, SwarCyan.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
              ) {
                Text(
                  text = "⚡ कुल HP: +${SwarUserIdentity.formatIndianNumber(inspectedSpec.rewardHp)} HP",
                  color = SwarCyan,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.ExtraBold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
              Surface(
                color = SwarGold.copy(alpha = 0.18f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.border(1.dp, SwarGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
              ) {
                Text(
                  text = "🪙 कुल प्राइस: +${SwarUserIdentity.formatIndianNumber(inspectedSpec.rewardCoins)}",
                  color = SwarGold,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.ExtraBold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
              if (inspectedFrameUrl.isNotBlank()) {
                Surface(
                  color = SwarMint.copy(alpha = 0.18f),
                  shape = RoundedCornerShape(8.dp),
                  modifier = Modifier.border(1.dp, SwarMint.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
                ) {
                  Text(
                    text = "👑 फ्रेम",
                    color = SwarMint,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                  )
                }
              }
            }
          }
        }

        // 2. Royal Checkered TOP2 / TOP1 / TOP3 Podium Card With Exact HP & Prize Under Every DP
        Surface(
          color = Color(0xFF2B0E5C),
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, Color(0x66C77DFF), RoundedCornerShape(20.dp))
            .testTag("rocket_podium_card"),
        ) {
          Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle Checkered Floor Grid Behind Podium
            Canvas(
              modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .align(Alignment.BottomCenter),
            ) {
              val cols = 12
              val rows = 4
              val cellW = size.width / cols
              val cellH = size.height / rows
              for (r in 0 until rows) {
                for (c in 0 until cols) {
                  if ((r + c) % 2 == 0) {
                    drawRect(
                      color = Color(0x1AB87BFF),
                      topLeft = Offset(c * cellW, r * cellH),
                      size = Size(cellW, cellH),
                    )
                  }
                }
              }
            }

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
              verticalAlignment = Alignment.Bottom,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              // TOP2 (Left)
              RocketPodiumSlot(
                rankNumber = 2,
                rankLabel = "TOP2",
                contributor = contributors.getOrNull(1),
                tierShare = top2Share,
                rewardFrameUrl = inspectedFrameUrl,
                crownColor = Color(0xFF38BDF8),
                ribbonColor = Color(0xFF0284C7),
                avatarSizeDp = 46,
                modifier = Modifier.weight(1f),
              )
              // TOP1 (Center, Elevated)
              RocketPodiumSlot(
                rankNumber = 1,
                rankLabel = "TOP1",
                contributor = contributors.getOrNull(0),
                tierShare = top1Share,
                rewardFrameUrl = inspectedFrameUrl,
                crownColor = SwarGold,
                ribbonColor = Color(0xFFDC2626),
                avatarSizeDp = 56,
                modifier = Modifier
                  .weight(1f)
                  .padding(bottom = 10.dp),
              )
              // TOP3 (Right)
              RocketPodiumSlot(
                rankNumber = 3,
                rankLabel = "TOP3",
                contributor = contributors.getOrNull(2),
                tierShare = top3Share,
                rewardFrameUrl = inspectedFrameUrl,
                crownColor = Color(0xFFF59E0B),
                ribbonColor = Color(0xFF16A34A),
                avatarSizeDp = 46,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        // 2b. Rocket Reward Frame Preview (All Users) & Frame Link Uploader (Admin Only)
        val previewFrameUrl = if (isAdminUser) {
          frameLinkInput.trim().ifBlank { inspectedFrameUrl }
        } else {
          inspectedFrameUrl
        }
        if (previewFrameUrl.isNotBlank() || isAdminUser) {
          Surface(
            color = Color(0xFF210E47),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.2.dp, SwarGold.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
              .testTag("rocket_frame_config_card"),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                FramedUserAvatar(
                  url = contributors.firstOrNull()?.avatarUrl.orEmpty(),
                  name = contributors.firstOrNull()?.displayName ?: "विजेता",
                  avatarSize = 52.dp,
                  frameUrl = previewFrameUrl,
                  borderColor = SwarGold,
                  borderWidth = 2.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "👑 रॉकेट LV.$inspectedLevel विजेता फ्रेम इनाम",
                    style = MaterialTheme.typography.labelLarge,
                    color = SwarGold,
                    fontWeight = FontWeight.ExtraBold,
                  )
                  Text(
                    text = if (previewFrameUrl.isNotBlank()) {
                      "टॉप-3 विजेताओं को यह फ्रेम ऑटो-मिलेगा और प्रोफ़ाइल व सीट पर दिखेगा।"
                    } else {
                      "अभी इस रॉकेट स्तर के लिए कोई फ्रेम लिंक सेट नहीं है।"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFD6CEFA),
                  )
                }
              }

              if (isAdminUser) {
                OutlinedTextField(
                  value = frameLinkInput,
                  onValueChange = { frameLinkInput = it },
                  singleLine = true,
                  leadingIcon = {
                    Icon(Icons.Filled.Link, contentDescription = null, tint = SwarCyan)
                  },
                  label = {
                    Text(
                      "LV.$inspectedLevel फ्रेम लिंक पेस्ट करें (PNG/GIF/WebP URL)",
                      color = Color(0xFFD0C9EC),
                    )
                  },
                  placeholder = {
                    Text("https://.../frame.png", color = Color(0x88FFFFFF))
                  },
                  colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = SwarCyan,
                    unfocusedBorderColor = Color(0x66D09EFF),
                    cursorColor = SwarGold,
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rocket_frame_link_input"),
                )

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  OutlinedButton(
                    onClick = {
                      framePickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                      )
                    },
                    enabled = !isUploadingMedia,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                      .height(44.dp)
                      .testTag("pick_rocket_frame_button"),
                  ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "गैलरी से चुनें", tint = SwarCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("गैलरी", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                  }

                  Button(
                    onClick = {
                      onSaveRocketTierConfig(inspectedLevel, frameLinkInput, null) {}
                    },
                    enabled = !isUploadingMedia && frameLinkInput.trim().isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                      containerColor = SwarGold,
                      contentColor = Color(0xFF1A0E00),
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                      .weight(1f)
                      .height(44.dp)
                      .testTag("save_rocket_frame_link_button"),
                  ) {
                    if (isUploadingMedia) {
                      CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF1A0E00))
                    } else {
                      Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("सेव करें", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                  }

                  OutlinedButton(
                    onClick = {
                      frameLinkInput = ""
                      onSaveRocketTierConfig(inspectedLevel, "", null) {}
                    },
                    enabled = !isUploadingMedia && (inspectedFrameUrl.isNotBlank() || frameLinkInput.isNotBlank()),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                      .height(44.dp)
                      .testTag("clear_rocket_frame_link_button"),
                  ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "हटाएं", tint = SwarCoral, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("हटाएं", color = SwarCoral, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }

        // 3. Detailed Progress, Rewards & Top-3 Rules Section (Visible on Scroll / [?] Tap)
        Surface(
          color = Color(0xFF210E47),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, inspectedSpec.primaryColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "LV.$inspectedLevel लक्ष्य व इनाम",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "$displayPercent%",
                style = MaterialTheme.typography.titleSmall,
                color = SwarGold,
                fontWeight = FontWeight.ExtraBold,
              )
            }
            LinearProgressIndicator(
              progress = { displayProgress },
              modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(6.dp)),
              color = inspectedSpec.primaryColor,
              trackColor = Color(0x30FFFFFF),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "जमा: ${SwarUserIdentity.formatIndianNumber(if (inspectedLevel == rocketLevel) currentCoins else if (inspectedLevel < rocketLevel) inspectedSpec.targetCoins else 0L)} 🪙",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD6CEFA),
              )
              Text(
                text = if (inspectedLevel == rocketLevel) "बाकी: ${SwarUserIdentity.formatIndianNumber(remainingCoins)} 🪙"
                else "लक्ष्य: ${SwarUserIdentity.formatIndianNumber(inspectedSpec.targetCoins)} 🪙",
                style = MaterialTheme.typography.labelSmall,
                color = SwarGold,
                fontWeight = FontWeight.Bold,
              )
            }
            Text(
              text = "लॉन्च इनाम: 🪙 ${SwarUserIdentity.formatIndianNumber(inspectedSpec.rewardCoins)} कॉइंस  •  ⚡ ${SwarUserIdentity.formatIndianNumber(inspectedSpec.rewardHp)} HP",
              style = MaterialTheme.typography.labelSmall,
              color = SwarCyan,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        // Top-3 Partners Rule Notice
        Surface(
          color = Color(0x28FFB800),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SwarGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.EmojiEvents,
              contentDescription = null,
              tint = SwarGold,
              modifier = Modifier.size(22.dp),
            )
            Text(
              text = "टॉप 3 भागीदार नियम: केवल सबसे ज़्यादा गिफ्ट भेजने वाले #1, #2 और #3 पार्टनर को ही बराबर कॉइंस + HP इनाम मिलेगा (#1 का DP रॉकेट पर उड़कर ब्लास्ट होगा)। #4 से आगे कोई इनाम नहीं।",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFFFF2C2),
            )
          }
        }

        // 4. Full Live Contributors Leaderboard (Visible on Scroll / [📋] Tap)
        Text(
          text = "इस राउंड के भागीदार (${contributors.size})",
          style = MaterialTheme.typography.titleSmall,
          color = Color.White,
          fontWeight = FontWeight.Bold,
        )

        if (contributors.isEmpty()) {
          Surface(
            color = Color(0x18FFFFFF),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "अभी किसी ने गिफ्ट नहीं भेजा है। गिफ्ट भेजकर नंबर #1 बनें और रॉकेट पर अपनी DP उड़ाएं!",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFC5BCE8),
              modifier = Modifier.padding(12.dp),
            )
          }
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            contributors.take(10).forEach { member ->
              val rankBg = when (member.rank) {
                1 -> SwarGold.copy(alpha = 0.16f)
                2 -> Color(0x28E0E6F8)
                3 -> Color(0x28FF8A65)
                else -> Color(0x14FFFFFF)
              }
              val rankAccent = when (member.rank) {
                1 -> SwarGold
                2 -> Color(0xFFE0E6F8)
                3 -> Color(0xFFFFAB91)
                else -> Color(0xFF9C94BC)
              }
              Surface(
                color = rankBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, rankAccent.copy(alpha = if (member.isTop3Partner) 0.55f else 0.18f), RoundedCornerShape(12.dp)),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "#${member.rank}",
                    color = rankAccent,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.width(26.dp),
                  )
                  UserAvatar(
                    url = member.avatarUrl,
                    name = member.displayName,
                    size = 34.dp,
                    borderColor = rankAccent,
                    borderWidth = 1.5.dp,
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = member.displayName,
                      color = Color.White,
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "खर्च: ${SwarUserIdentity.formatIndianNumber(member.contributedCoins)} कॉइंस",
                      color = Color(0xFFD0C9EC),
                      style = MaterialTheme.typography.labelSmall,
                    )
                  }
                  if (member.isTop3Partner) {
                    Column(horizontalAlignment = Alignment.End) {
                      Text(
                        text = "+${SwarUserIdentity.formatIndianNumber(member.projectedRewardCoins)} 🪙",
                        color = SwarGold,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                      )
                      Text(
                        text = "+${SwarUserIdentity.formatIndianNumber(member.projectedRewardHp)} HP",
                        color = SwarCyan,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  } else {
                    Text(
                      text = "टॉप 3 से बाहर",
                      color = Color(0xFF9E96B8),
                      style = MaterialTheme.typography.labelSmall,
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
}

@Composable
private fun RocketPodiumSlot(
  rankNumber: Int,
  rankLabel: String,
  contributor: RocketContributorUi?,
  tierShare: RocketPodiumTierShare,
  rewardFrameUrl: String,
  crownColor: Color,
  ribbonColor: Color,
  avatarSizeDp: Int,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(top = 12.dp),
    ) {
      if (contributor != null) {
        if (rewardFrameUrl.isNotBlank()) {
          FramedUserAvatar(
            url = contributor.avatarUrl,
            name = contributor.displayName,
            avatarSize = avatarSizeDp.dp,
            frameUrl = rewardFrameUrl,
            borderColor = crownColor,
            borderWidth = 2.5.dp,
          )
        } else {
          UserAvatar(
            url = contributor.avatarUrl,
            name = contributor.displayName,
            size = avatarSizeDp.dp,
            borderColor = crownColor,
            borderWidth = 2.5.dp,
          )
        }
      } else {
        Box(
          modifier = Modifier.size(if (rewardFrameUrl.isNotBlank()) (avatarSizeDp + 16).dp else avatarSizeDp.dp),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier = Modifier
              .size(avatarSizeDp.dp)
              .clip(CircleShape)
              .background(
                Brush.radialGradient(listOf(SwarGold.copy(alpha = 0.45f), Color(0xFF3E1978)))
              )
              .border(2.5.dp, crownColor, CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Person,
              contentDescription = rankLabel,
              tint = Color.White,
              modifier = Modifier.size((avatarSizeDp * 0.52f).dp),
            )
          }
          if (rewardFrameUrl.isNotBlank()) {
            AsyncImage(
              model = rewardFrameUrl,
              contentDescription = "रॉकेट फ्रेम पूर्वावलोकन",
              modifier = Modifier.fillMaxSize(),
              contentScale = ContentScale.Fit,
            )
          }
        }
      }
      // Crown Accent on Top
      Icon(
        imageVector = Icons.Filled.WorkspacePremium,
        contentDescription = null,
        tint = crownColor,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .offset(y = (-13).dp)
          .size(20.dp),
      )
      // Ribbon Label Overlapping Bottom
      Surface(
        color = ribbonColor,
        shape = RoundedCornerShape(6.dp),
        shadowElevation = 3.dp,
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .offset(y = 6.dp)
          .border(0.8.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(6.dp)),
      ) {
        Text(
          text = rankLabel,
          color = Color.White,
          fontSize = 8.5.sp,
          fontWeight = FontWeight.ExtraBold,
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
        )
      }
    }
    Spacer(modifier = Modifier.height(4.dp))
    if (contributor != null) {
      Text(
        text = contributor.displayName,
        color = Color.White,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "खर्च: ${SwarUserIdentity.formatIndianNumber(contributor.contributedCoins)} 🪙",
        color = Color(0xFFD6CEFA),
        fontSize = 8.5.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    // Exact Winning HP Under DP
    Surface(
      color = Color(0x3300E5FF),
      shape = RoundedCornerShape(6.dp),
      modifier = Modifier
        .border(0.8.dp, SwarCyan.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
        .testTag("rocket_podium_hp_$rankNumber"),
    ) {
      Text(
        text = "⚡ +${SwarUserIdentity.formatIndianNumber(tierShare.rewardHp)} HP",
        color = SwarCyan,
        fontSize = 8.5.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
      )
    }
    // Exact Winning Prize Coins Under DP
    Surface(
      color = Color(0x33FFB800),
      shape = RoundedCornerShape(6.dp),
      modifier = Modifier
        .border(0.8.dp, SwarGold.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
        .testTag("rocket_podium_prize_$rankNumber"),
    ) {
      Text(
        text = "🪙 +${SwarUserIdentity.formatIndianNumber(tierShare.rewardCoins)}",
        color = SwarGold,
        fontSize = 8.5.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
      )
    }
    if (rewardFrameUrl.isNotBlank()) {
      Surface(
        color = Color(0x332FE6A3),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
          .border(0.8.dp, SwarMint.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
          .testTag("rocket_podium_frame_badge_$rankNumber"),
      ) {
        Text(
          text = "👑 फ्रेम",
          color = SwarMint,
          fontSize = 8.sp,
          fontWeight = FontWeight.ExtraBold,
          maxLines = 1,
          modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
      }
    }
  }
}

@Composable
fun FullScreenRocketLaunchOverlay(
  event: RocketLaunchEvent,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spec = remember(event.rocketLevel) { SwarUserIdentity.rocketTierSpec(event.rocketLevel) }
  val timeline = remember(event.id) { Animatable(0f) }

  LaunchedEffect(event.id) {
    timeline.snapTo(0f)
    timeline.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 8200, easing = LinearEasing),
    )
    onDismiss()
  }

  val infinite = rememberInfiniteTransition(label = "launch_fx")
  val flamePulse by infinite.animateFloat(
    initialValue = 0.85f,
    targetValue = 1.25f,
    animationSpec = infiniteRepeatable(
      animation = tween(140, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "flame_pulse",
  )

  val t = timeline.value
  val rank1Uid = event.winnerUids.firstOrNull().orEmpty()
  val rank1Name = event.winnerNames[rank1Uid].orEmpty().ifBlank { "विजेता #1" }
  val rank1Avatar = event.winnerAvatars[rank1Uid].orEmpty()

  // Ascent phase: 0.0 -> 0.44; Blast phase: 0.40 -> 0.64; Winners card: 0.50 -> 1.0
  val ascentProgress = (t / 0.44f).coerceIn(0f, 1f)
  val easedAscent = FastOutSlowInEasing.transform(ascentProgress)
  val rocketVisible = t < 0.47f
  val blastProgress = ((t - 0.40f) / 0.26f).coerceIn(0f, 1f)
  val cardAlpha = ((t - 0.48f) / 0.14f).coerceIn(0f, 1f)

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(Color(0xF5060214), Color(0xF5140836), Color(0xFA04010C))
        )
      )
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("full_screen_rocket_launch_overlay"),
  ) {
    val boxW = constraints.maxWidth.toFloat()
    val boxH = constraints.maxHeight.toFloat()
    val launchGeometry = if (rocketVisible) {
      computeRocketLaunchGeometry(
        canvasW = boxW,
        canvasH = boxH,
        t = t,
        easedAscent = easedAscent,
        rocketLevel = event.rocketLevel,
      )
    } else null

    // Full-screen cosmic background stars, rocket flames, shockwave rings & blast sparks
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height

      // Twinkling background star streaks
      for (i in 0 until 28) {
        val sx = ((i * 73 + 19) % 100) / 100f * w
        val baseY = ((i * 41 + 7) % 100) / 100f * h
        val sy = (baseY + t * h * 0.65f) % h
        val r = if (i % 3 == 0) 3.2f else 1.8f
        drawCircle(
          color = Color.White.copy(alpha = 0.25f + (i % 4) * 0.15f),
          radius = r,
          center = Offset(sx, sy),
        )
      }

      if (rocketVisible && launchGeometry != null) {
        drawRoyalRocketShip(
          centerX = launchGeometry.rx,
          centerY = launchGeometry.ry,
          bodyWidth = launchGeometry.bodyW,
          bodyHeight = launchGeometry.bodyH,
          primaryColor = spec.primaryColor,
          flameColor = spec.flameColor,
          flamePulse = flamePulse,
          ascentProgress = easedAscent,
          rocketLevel = event.rocketLevel,
        )
      }

      // Dramatic Peak-Altitude Blast Shockwaves & Radial Gold/HP Spark Explosion
      if (blastProgress > 0f && blastProgress < 1f) {
        val bx = w * 0.5f
        val by = h * 0.24f
        val fade = (1f - blastProgress).coerceIn(0f, 1f)
        val maxRadius = maxOf(w, h) * 0.62f

        // Flash core
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              Color.White.copy(alpha = fade * 0.92f),
              SwarGold.copy(alpha = fade * 0.65f),
              spec.flameColor.copy(alpha = fade * 0.3f),
              Color.Transparent,
            ),
            center = Offset(bx, by),
            radius = (80f + maxRadius * blastProgress * 0.65f).coerceAtLeast(10f),
          ),
          radius = (80f + maxRadius * blastProgress * 0.65f).coerceAtLeast(10f),
          center = Offset(bx, by),
        )

        // Triple expanding shockwave rings
        drawCircle(
          color = SwarGold.copy(alpha = fade * 0.9f),
          radius = maxRadius * blastProgress,
          center = Offset(bx, by),
          style = Stroke(width = 10f * fade + 2f),
        )
        drawCircle(
          color = spec.primaryColor.copy(alpha = fade * 0.85f),
          radius = maxRadius * (blastProgress * 0.72f),
          center = Offset(bx, by),
          style = Stroke(width = 7f * fade + 1.5f),
        )

        // 28 exploding reward streaks
        val sparkCount = 28
        for (i in 0 until sparkCount) {
          val angle = (2.0 * PI * i / sparkCount).toFloat()
          val dist = maxRadius * (0.25f + 0.85f * blastProgress) * (0.7f + (i % 3) * 0.18f)
          val px = bx + cos(angle) * dist
          val py = by + sin(angle) * dist
          val tailX = bx + cos(angle) * (dist * 0.72f)
          val tailY = by + sin(angle) * (dist * 0.72f)
          val color = when (i % 3) {
            0 -> SwarGold
            1 -> SwarCyan
            else -> spec.flameColor
          }
          drawLine(
            color = color.copy(alpha = fade),
            start = Offset(tailX, tailY),
            end = Offset(px, py),
            strokeWidth = 6f * fade + 1.5f,
            cap = StrokeCap.Round,
          )
          drawCircle(
            color = Color.White.copy(alpha = fade),
            radius = 6f * fade + 2f,
            center = Offset(px, py),
          )
        }
      }
    }

    // #1 Rank Contributor's DP Riding Concentrically Inside the Rocket's Round Porthole Window
    if (rocketVisible && launchGeometry != null) {
      val density = LocalDensity.current
      val dpDiameterPx = (launchGeometry.portholeRadiusPx * 1.90f).coerceAtLeast(32f)
      val dpSize = with(density) { dpDiameterPx.toDp() }
      val containerW = 96.dp
      val containerHalfWPx = with(density) { (containerW / 2f).toPx() }

      Box(
        modifier = Modifier
          .offset {
            IntOffset(
              x = (launchGeometry.portholeCenterX - containerHalfWPx).roundToInt(),
              y = (launchGeometry.portholeCenterY - dpDiameterPx * 0.5f).roundToInt(),
            )
          }
          .width(containerW)
          .height(dpSize)
          .testTag("rocket_launch_rank1_dp"),
        contentAlignment = Alignment.Center,
      ) {
        UserAvatar(
          url = rank1Avatar,
          name = rank1Name,
          size = dpSize,
          borderColor = Color.White.copy(alpha = 0.92f),
          borderWidth = 1.5.dp,
        )
        Surface(
          color = SwarGold,
          shape = RoundedCornerShape(8.dp),
          shadowElevation = 3.dp,
          modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(y = (-22).dp),
        ) {
          Text(
            text = "👑 #1 सवार",
            color = Color(0xFF1A0E00),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }

      // Top Ascent Banner
      Surface(
        color = Color(0xAA170C35),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 26.dp, start = 20.dp, end = 64.dp)
          .border(1.2.dp, spec.primaryColor.copy(alpha = 0.8f), RoundedCornerShape(18.dp)),
      ) {
        Text(
          text = "🚀 रॉकेट LV.${event.rocketLevel} लॉन्च! $rank1Name रॉकेट पर सवार...",
          color = Color.White,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.ExtraBold,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }
    }

    // Blast Title Flash at Peak
    if (blastProgress > 0.05f && blastProgress < 0.95f) {
      val blastScale = 0.8f + 0.5f * sin(blastProgress * PI.toFloat())
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 32.dp)
          .scale(blastScale),
      ) {
        Text(
          text = "💥 रॉकेट LV.${event.rocketLevel} ब्लास्ट! 💥",
          style = MaterialTheme.typography.headlineSmall,
          color = SwarGold,
          fontWeight = FontWeight.ExtraBold,
          textAlign = TextAlign.Center,
        )
      }
    }

    // Close / Skip Button (always accessible top-right)
    IconButton(
      onClick = onDismiss,
      modifier = Modifier
        .align(Alignment.TopEnd)
        .padding(12.dp)
        .minimumInteractiveComponentSize()
        .clip(CircleShape)
        .background(Color(0x66000000))
        .testTag("rocket_launch_skip_button"),
    ) {
      Icon(Icons.Filled.Close, contentDescription = "एनीमेशन बंद करें", tint = Color.White)
    }

    // Phase 3: Top-3 Winners Reward Payout Card After Blast
    if (cardAlpha > 0.02f) {
      Surface(
        color = Color(0xEE180D34),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 12.dp,
        modifier = Modifier
          .align(Alignment.Center)
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .alpha(cardAlpha)
          .border(
            width = 1.6.dp,
            brush = Brush.linearGradient(listOf(SwarGold, spec.primaryColor, SwarCoral)),
            shape = RoundedCornerShape(24.dp),
          )
          .testTag("rocket_launch_winners_card"),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = SwarGold, modifier = Modifier.size(26.dp))
            Text(
              text = "रॉकेट LV.${event.rocketLevel} ब्लास्ट इनाम!",
              style = MaterialTheme.typography.titleLarge,
              color = Color.White,
              fontWeight = FontWeight.ExtraBold,
            )
          }

          Surface(
            color = Color(0x28FFB800),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.border(1.dp, SwarGold.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = SwarGold, modifier = Modifier.size(16.dp))
                Text(
                  text = "${SwarUserIdentity.formatIndianNumber(event.totalRewardCoins)} कॉइंस",
                  color = SwarGold,
                  fontWeight = FontWeight.ExtraBold,
                  style = MaterialTheme.typography.labelLarge,
                )
              }
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = SwarCyan, modifier = Modifier.size(16.dp))
                Text(
                  text = "${SwarUserIdentity.formatIndianNumber(event.totalRewardHp)} HP",
                  color = SwarCyan,
                  fontWeight = FontWeight.ExtraBold,
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            }
          }

          Text(
            text = "टॉप ${event.winnerUids.size.coerceAtMost(3)} भागीदार विजेता (बाकी भागीदारों को इनाम नहीं)",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFD6CEFA),
            textAlign = TextAlign.Center,
          )

          if (event.rewardFrameUrl.isNotBlank()) {
            Surface(
              color = Color(0x282FE6A3),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .border(1.dp, SwarMint.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                .testTag("rocket_launch_frame_reward_badge"),
            ) {
              Text(
                text = "👑 LV.${event.rocketLevel} रॉकेट विजेता फ्रेम अनलॉक होकर पहना गया!",
                color = SwarMint,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }

          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            event.winnerUids.take(3).forEachIndexed { idx, uid ->
              val name = event.winnerNames[uid].orEmpty().ifBlank { "विजेता #${idx + 1}" }
              val avatar = event.winnerAvatars[uid].orEmpty()
              val rewardCoins = event.winnerRewardCoins[uid] ?: 0L
              val rewardHp = event.winnerRewardHp[uid] ?: 0L
              val contrib = event.winnerContributions[uid] ?: 0L
              val medalColor = when (idx) {
                0 -> SwarGold
                1 -> Color(0xFFE0E6F8)
                else -> Color(0xFFFFAB91)
              }
              Surface(
                color = medalColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, medalColor.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Text(
                    text = "#${idx + 1}",
                    color = medalColor,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleMedium,
                  )
                  if (event.rewardFrameUrl.isNotBlank()) {
                    FramedUserAvatar(
                      url = avatar,
                      name = name,
                      avatarSize = 42.dp,
                      frameUrl = event.rewardFrameUrl,
                      borderColor = medalColor,
                      borderWidth = 2.dp,
                    )
                  } else {
                    UserAvatar(
                      url = avatar,
                      name = name,
                      size = 42.dp,
                      borderColor = medalColor,
                      borderWidth = 2.dp,
                    )
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = name,
                      color = Color.White,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "योगदान: ${SwarUserIdentity.formatIndianNumber(contrib)}",
                      color = Color(0xFFD0C9EC),
                      style = MaterialTheme.typography.labelSmall,
                    )
                  }
                  Column(horizontalAlignment = Alignment.End) {
                    Text(
                      text = "+${SwarUserIdentity.formatIndianNumber(rewardCoins)} 🪙",
                      color = SwarGold,
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                      text = "+${SwarUserIdentity.formatIndianNumber(rewardHp)} HP (लेवल+)",
                      color = SwarMint,
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          }

          Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(
              containerColor = SwarGold,
              contentColor = Color(0xFF1A0E00),
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("dismiss_rocket_launch_button"),
          ) {
            Text("शानदार! ठीक है", fontWeight = FontWeight.ExtraBold)
          }
        }
      }
    }
  }
}

private data class RocketLaunchGeometry(
  val rx: Float,
  val ry: Float,
  val bodyW: Float,
  val bodyH: Float,
  val portholeCenterX: Float,
  val portholeCenterY: Float,
  val portholeRadiusPx: Float,
)

private fun computeRocketLaunchGeometry(
  canvasW: Float,
  canvasH: Float,
  t: Float,
  easedAscent: Float,
  rocketLevel: Int,
): RocketLaunchGeometry {
  val shakeX = if (t < 0.10f) sin(t * 160f) * 11f else 0f
  val rx = canvasW * 0.5f + shakeX
  val startY = canvasH * 0.78f
  val endY = canvasH * 0.24f
  val ry = startY + (endY - startY) * easedAscent
  val rocketScale = 1f + 0.12f * sin(easedAscent * PI.toFloat())
  val baseUnit = minOf(canvasW, canvasH).coerceAtLeast(320f)
  val bodyW = (baseUnit * 0.24f).coerceIn(165f, 290f) * rocketScale
  val bodyH = bodyW * 2.55f
  val lvl = rocketLevel.coerceIn(1, 5)
  val tierStretch = 1f + (lvl - 1) * 0.035f
  val effectiveBodyH = bodyH * tierStretch
  val portholeR = bodyW * (0.27f + (lvl - 1) * 0.01f)
  return RocketLaunchGeometry(
    rx = rx,
    ry = ry,
    bodyW = bodyW,
    bodyH = bodyH,
    portholeCenterX = rx,
    portholeCenterY = ry - effectiveBodyH * 0.08f,
    portholeRadiusPx = portholeR,
  )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoyalRocketShip(
  centerX: Float,
  centerY: Float,
  bodyWidth: Float,
  bodyHeight: Float,
  primaryColor: Color,
  flameColor: Color,
  flamePulse: Float,
  ascentProgress: Float,
  rocketLevel: Int = 1,
) {
  val rx = centerX
  val ry = centerY
  val lvl = rocketLevel.coerceIn(1, 5)
  // Progressively sleeker, taller & grander frame from LV.1 up to LV.5
  val tierStretch = 1f + (lvl - 1) * 0.035f
  val bodyW = bodyWidth
  val bodyH = bodyHeight * tierStretch

  // Aura Halo Behind Rocket for LV.3+
  if (lvl >= 3) {
    val auraRadius = bodyW * (1.25f + (lvl - 3) * 0.22f) * (0.94f + 0.08f * flamePulse)
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          if (lvl == 5) SwarGold.copy(alpha = 0.28f) else primaryColor.copy(alpha = 0.24f),
          if (lvl >= 4) SwarCyan.copy(alpha = 0.14f) else flameColor.copy(alpha = 0.12f),
          Color.Transparent,
        ),
        center = Offset(rx, ry - bodyH * 0.05f),
        radius = auraRadius.coerceAtLeast(10f),
      ),
      radius = auraRadius.coerceAtLeast(10f),
      center = Offset(rx, ry - bodyH * 0.05f),
    )
  }

  // 0. Billowing Smoke Clouds Trailing Behind the Rocket (drawn first, behind flame & nozzle)
  val flameTipY = ry + bodyH * 0.48f
  val compactFlameLen = (bodyH * 0.20f + bodyH * 0.12f * ascentProgress) * flamePulse
  val smokeOriginY = flameTipY + compactFlameLen * 0.60f
  val smokeSpread = bodyW * (0.50f + 0.36f * ascentProgress + (lvl - 1) * 0.06f)
  val puffCount = 11 + lvl
  for (i in 0 until puffCount) {
    val frac = i.toFloat() / (puffCount - 1).toFloat()
    val pulsePhase = ((flamePulse - 0.85f) / 0.4f).coerceIn(0f, 1f)
    val drift = (frac + pulsePhase * 0.12f).coerceIn(0f, 1.15f)
    val sideSign = when (i % 3) {
      0 -> 0f
      1 -> -1f
      else -> 1f
    }
    val lateralSpread = sideSign * smokeSpread * (0.24f + frac * 0.95f) +
      sin((frac * 6.0 + ascentProgress * 10.0).toFloat()) * bodyW * 0.08f
    val py = smokeOriginY + bodyH * (0.02f + drift * 0.54f)
    val puffRadius = (bodyW * (0.24f + frac * 0.44f) * (0.94f + 0.08f * pulsePhase)).coerceAtLeast(4f)
    val smokeAlpha = ((1f - frac * 0.78f) * 0.54f).coerceIn(0.06f, 0.54f)
    val innerSmokeColor = if (lvl == 5) Color(0xFFFFF8E1) else Color(0xFFF6F8FF)

    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          innerSmokeColor.copy(alpha = smokeAlpha),
          Color(0xFFC8D2EE).copy(alpha = smokeAlpha * 0.52f),
          Color.Transparent,
        ),
        center = Offset(rx + lateralSpread, py),
        radius = puffRadius,
      ),
      radius = puffRadius,
      center = Offset(rx + lateralSpread, py),
    )
  }

  // 1. Crisp Supersonic Mach-Diamond Exhaust Flames (Center + Boosters)
  drawOval(
    brush = Brush.verticalGradient(
      colors = listOf(
        Color.White,
        Color(0xFFFFF176),
        flameColor,
        flameColor.copy(alpha = 0f),
      ),
      startY = ry + bodyH * 0.44f,
      endY = ry + bodyH * 0.44f + compactFlameLen,
    ),
    topLeft = Offset(rx - bodyW * 0.19f, ry + bodyH * 0.43f),
    size = Size(bodyW * 0.38f, compactFlameLen),
  )
  drawOval(
    color = Color.White.copy(alpha = 0.94f),
    topLeft = Offset(rx - bodyW * 0.09f, ry + bodyH * 0.44f),
    size = Size(bodyW * 0.18f, compactFlameLen * 0.48f),
  )
  // Twin side booster jets (and outer cluster jets on LV.4-5)
  val innerJetX = bodyW * 0.58f
  drawOval(
    brush = Brush.verticalGradient(
      colors = listOf(Color.White, Color(0xFFFFF59D), flameColor, flameColor.copy(alpha = 0f)),
      startY = ry + bodyH * 0.41f,
      endY = ry + bodyH * 0.41f + compactFlameLen * 0.52f,
    ),
    topLeft = Offset(rx - innerJetX - bodyW * 0.07f, ry + bodyH * 0.40f),
    size = Size(bodyW * 0.14f, compactFlameLen * 0.52f),
  )
  drawOval(
    brush = Brush.verticalGradient(
      colors = listOf(Color.White, Color(0xFFFFF59D), flameColor, flameColor.copy(alpha = 0f)),
      startY = ry + bodyH * 0.41f,
      endY = ry + bodyH * 0.41f + compactFlameLen * 0.52f,
    ),
    topLeft = Offset(rx + innerJetX - bodyW * 0.07f, ry + bodyH * 0.40f),
    size = Size(bodyW * 0.14f, compactFlameLen * 0.52f),
  )
  if (lvl >= 4) {
    val outerJetX = bodyW * 0.80f
    drawOval(
      brush = Brush.verticalGradient(
        colors = listOf(Color.White, SwarCyan, flameColor.copy(alpha = 0f)),
        startY = ry + bodyH * 0.42f,
        endY = ry + bodyH * 0.42f + compactFlameLen * 0.42f,
      ),
      topLeft = Offset(rx - outerJetX - bodyW * 0.06f, ry + bodyH * 0.41f),
      size = Size(bodyW * 0.12f, compactFlameLen * 0.42f),
    )
    drawOval(
      brush = Brush.verticalGradient(
        colors = listOf(Color.White, SwarCyan, flameColor.copy(alpha = 0f)),
        startY = ry + bodyH * 0.42f,
        endY = ry + bodyH * 0.42f + compactFlameLen * 0.42f,
      ),
      topLeft = Offset(rx + outerJetX - bodyW * 0.06f, ry + bodyH * 0.41f),
      size = Size(bodyW * 0.12f, compactFlameLen * 0.42f),
    )
  }

  // 2. Ribbed Titanium Nozzle Thruster Bell (Triple-bell cluster on LV.3+)
  val mainNozzle = Path().apply {
    moveTo(rx - bodyW * 0.24f, ry + bodyH * 0.40f)
    lineTo(rx + bodyW * 0.24f, ry + bodyH * 0.40f)
    lineTo(rx + bodyW * 0.33f, ry + bodyH * 0.48f)
    lineTo(rx - bodyW * 0.33f, ry + bodyH * 0.48f)
    close()
  }
  drawPath(
    mainNozzle,
    brush = Brush.horizontalGradient(listOf(Color(0xFF1D1833), Color(0xFF7B84A6), Color(0xFF1D1833))),
  )
  drawPath(mainNozzle, color = SwarGold.copy(alpha = 0.88f), style = Stroke(width = 2f))
  drawLine(
    color = Color.White.copy(alpha = 0.7f),
    start = Offset(rx - bodyW * 0.27f, ry + bodyH * 0.44f),
    end = Offset(rx + bodyW * 0.27f, ry + bodyH * 0.44f),
    strokeWidth = 1.6f,
  )

  // 3. Upper Forward Canard Winglets (LV.2+: makes higher levels sleeker & more futuristic)
  if (lvl >= 2) {
    val canardSpan = bodyW * (0.70f + (lvl - 2) * 0.08f)
    val leftCanard = Path().apply {
      moveTo(rx - bodyW * 0.37f, ry - bodyH * 0.30f)
      lineTo(rx - canardSpan, ry - bodyH * 0.16f)
      lineTo(rx - bodyW * 0.43f, ry - bodyH * 0.14f)
      close()
    }
    val rightCanard = Path().apply {
      moveTo(rx + bodyW * 0.37f, ry - bodyH * 0.30f)
      lineTo(rx + canardSpan, ry - bodyH * 0.16f)
      lineTo(rx + bodyW * 0.43f, ry - bodyH * 0.14f)
      close()
    }
    val canardColor = if (lvl >= 4) SwarGold else primaryColor
    drawPath(leftCanard, brush = Brush.linearGradient(listOf(Color.White, canardColor)))
    drawPath(leftCanard, color = Color.White.copy(alpha = 0.82f), style = Stroke(width = 1.4f))
    drawPath(rightCanard, brush = Brush.linearGradient(listOf(Color.White, canardColor)))
    drawPath(rightCanard, color = Color.White.copy(alpha = 0.82f), style = Stroke(width = 1.4f))
  }

  // 4. Sculpted Two-Tone Swept Delta Wings (Wider & Faceted at Higher Levels)
  val wingSpan = bodyW * (1.04f + (lvl - 1) * 0.07f)
  val wingColorTop = when (lvl) {
    1 -> Color(0xFFFF6D9D)
    2 -> Color(0xFF4BFFCE)
    3 -> Color(0xFFFFDF7E)
    4 -> Color(0xFFFF59B4)
    else -> Color(0xFFFFE57F)
  }
  val wingColorBottom = when (lvl) {
    1 -> Color(0xFF9C1248)
    2 -> Color(0xFF007D5B)
    3 -> Color(0xFFB36500)
    4 -> Color(0xFF880E4F)
    else -> Color(0xFF6A1B9A)
  }
  val leftFinUpper = Path().apply {
    moveTo(rx - bodyW * 0.43f, ry + bodyH * 0.06f)
    lineTo(rx - wingSpan, ry + bodyH * 0.42f)
    lineTo(rx - bodyW * 0.41f, ry + bodyH * 0.32f)
    close()
  }
  val leftFinLower = Path().apply {
    moveTo(rx - wingSpan, ry + bodyH * 0.42f)
    lineTo(rx - bodyW * 0.41f, ry + bodyH * 0.32f)
    lineTo(rx - bodyW * 0.38f, ry + bodyH * 0.40f)
    close()
  }
  val rightFinUpper = Path().apply {
    moveTo(rx + bodyW * 0.43f, ry + bodyH * 0.06f)
    lineTo(rx + wingSpan, ry + bodyH * 0.42f)
    lineTo(rx + bodyW * 0.41f, ry + bodyH * 0.32f)
    close()
  }
  val rightFinLower = Path().apply {
    moveTo(rx + wingSpan, ry + bodyH * 0.42f)
    lineTo(rx + bodyW * 0.41f, ry + bodyH * 0.32f)
    lineTo(rx + bodyW * 0.38f, ry + bodyH * 0.40f)
    close()
  }
  drawPath(leftFinUpper, brush = Brush.linearGradient(listOf(wingColorTop, primaryColor)))
  drawPath(leftFinLower, color = wingColorBottom)
  drawPath(leftFinUpper, color = Color.White.copy(alpha = 0.85f), style = Stroke(width = 1.8f))
  drawPath(rightFinUpper, brush = Brush.linearGradient(listOf(wingColorTop, primaryColor)))
  drawPath(rightFinLower, color = wingColorBottom)
  drawPath(rightFinUpper, color = Color.White.copy(alpha = 0.85f), style = Stroke(width = 1.8f))

  // Glowing wingtip accents for LV.2+
  if (lvl >= 2) {
    val tipColor = if (lvl >= 4) SwarGold else SwarCyan
    drawCircle(tipColor, radius = (bodyW * 0.055f).coerceAtLeast(2.5f), center = Offset(rx - wingSpan, ry + bodyH * 0.42f))
    drawCircle(tipColor, radius = (bodyW * 0.055f).coerceAtLeast(2.5f), center = Offset(rx + wingSpan, ry + bodyH * 0.42f))
  }

  // 5. Pointed Strap-On Side Booster Pods (Double Cluster on LV.1-3, Quad Heavy Cluster on LV.4-5)
  val leftBooster = Path().apply {
    moveTo(rx - bodyW * 0.58f, ry - bodyH * 0.05f)
    lineTo(rx - bodyW * 0.69f, ry + bodyH * 0.06f)
    lineTo(rx - bodyW * 0.69f, ry + bodyH * 0.40f)
    lineTo(rx - bodyW * 0.47f, ry + bodyH * 0.40f)
    lineTo(rx - bodyW * 0.47f, ry + bodyH * 0.06f)
    close()
  }
  val rightBooster = Path().apply {
    moveTo(rx + bodyW * 0.58f, ry - bodyH * 0.05f)
    lineTo(rx + bodyW * 0.69f, ry + bodyH * 0.06f)
    lineTo(rx + bodyW * 0.69f, ry + bodyH * 0.40f)
    lineTo(rx + bodyW * 0.47f, ry + bodyH * 0.40f)
    lineTo(rx + bodyW * 0.47f, ry + bodyH * 0.06f)
    close()
  }
  drawPath(leftBooster, brush = Brush.horizontalGradient(listOf(Color(0xFF28345C), Color(0xFFF5FAFF), primaryColor)))
  drawPath(leftBooster, color = Color.White.copy(alpha = 0.86f), style = Stroke(width = 1.6f))
  drawPath(rightBooster, brush = Brush.horizontalGradient(listOf(primaryColor, Color(0xFFF5FAFF), Color(0xFF28345C))))
  drawPath(rightBooster, color = Color.White.copy(alpha = 0.86f), style = Stroke(width = 1.6f))
  // Booster metallic collar bands & highlights
  drawLine(
    color = SwarGold.copy(alpha = 0.9f),
    start = Offset(rx - bodyW * 0.69f, ry + bodyH * 0.14f),
    end = Offset(rx - bodyW * 0.47f, ry + bodyH * 0.14f),
    strokeWidth = (bodyW * 0.025f).coerceAtLeast(1.4f),
  )
  drawLine(
    color = SwarGold.copy(alpha = 0.9f),
    start = Offset(rx + bodyW * 0.47f, ry + bodyH * 0.14f),
    end = Offset(rx + bodyW * 0.69f, ry + bodyH * 0.14f),
    strokeWidth = (bodyW * 0.025f).coerceAtLeast(1.4f),
  )

  if (lvl >= 4) {
    val outerLeft = Path().apply {
      moveTo(rx - bodyW * 0.80f, ry + bodyH * 0.08f)
      lineTo(rx - bodyW * 0.89f, ry + bodyH * 0.16f)
      lineTo(rx - bodyW * 0.89f, ry + bodyH * 0.41f)
      lineTo(rx - bodyW * 0.71f, ry + bodyH * 0.41f)
      lineTo(rx - bodyW * 0.71f, ry + bodyH * 0.16f)
      close()
    }
    val outerRight = Path().apply {
      moveTo(rx + bodyW * 0.80f, ry + bodyH * 0.08f)
      lineTo(rx + bodyW * 0.89f, ry + bodyH * 0.16f)
      lineTo(rx + bodyW * 0.89f, ry + bodyH * 0.41f)
      lineTo(rx + bodyW * 0.71f, ry + bodyH * 0.41f)
      lineTo(rx + bodyW * 0.71f, ry + bodyH * 0.16f)
      close()
    }
    drawPath(outerLeft, brush = Brush.horizontalGradient(listOf(Color(0xFF1F2746), SwarGold, primaryColor)))
    drawPath(outerLeft, color = Color.White.copy(alpha = 0.88f), style = Stroke(width = 1.6f))
    drawPath(outerRight, brush = Brush.horizontalGradient(listOf(primaryColor, SwarGold, Color(0xFF1F2746))))
    drawPath(outerRight, color = Color.White.copy(alpha = 0.88f), style = Stroke(width = 1.6f))
  }

  // 6. Continuous Aerodynamic Ogive Fuselage Body (Needle Nose -> Tall Hull -> Boat-Tail Skirt)
  val hullPath = Path().apply {
    moveTo(rx, ry - bodyH * 0.67f)
    cubicTo(
      rx - bodyW * 0.25f, ry - bodyH * 0.49f,
      rx - bodyW * 0.44f, ry - bodyH * 0.32f,
      rx - bodyW * 0.45f, ry - bodyH * 0.14f,
    )
    lineTo(rx - bodyW * 0.45f, ry + bodyH * 0.31f)
    lineTo(rx - bodyW * 0.31f, ry + bodyH * 0.41f)
    lineTo(rx + bodyW * 0.31f, ry + bodyH * 0.41f)
    lineTo(rx + bodyW * 0.45f, ry + bodyH * 0.31f)
    lineTo(rx + bodyW * 0.45f, ry - bodyH * 0.14f)
    cubicTo(
      rx + bodyW * 0.44f, ry - bodyH * 0.32f,
      rx + bodyW * 0.25f, ry - bodyH * 0.49f,
      rx, ry - bodyH * 0.67f,
    )
    close()
  }
  drawPath(
    hullPath,
    brush = Brush.horizontalGradient(
      colorStops = arrayOf(
        0.00f to Color(0xFF3E4C7A),
        0.16f to Color(0xFFD6E4FA),
        0.38f to Color(0xFFFFFFFF),
        0.58f to if (lvl >= 4) Color(0xFFFFF8E6) else Color(0xFFEBF3FF),
        0.84f to primaryColor.copy(alpha = 0.88f),
        1.00f to Color(0xFF242D4E),
      ),
      startX = rx - bodyW * 0.45f,
      endX = rx + bodyW * 0.45f,
    ),
  )

  // Glossy Tier-Colored Nose Cap Accent
  val noseCapPath = Path().apply {
    moveTo(rx, ry - bodyH * 0.67f)
    cubicTo(
      rx - bodyW * 0.16f, ry - bodyH * 0.55f,
      rx - bodyW * 0.29f, ry - bodyH * 0.43f,
      rx - bodyW * 0.34f, ry - bodyH * 0.34f,
    )
    lineTo(rx + bodyW * 0.34f, ry - bodyH * 0.34f)
    cubicTo(
      rx + bodyW * 0.29f, ry - bodyH * 0.43f,
      rx + bodyW * 0.16f, ry - bodyH * 0.55f,
      rx, ry - bodyH * 0.67f,
    )
    close()
  }
  val noseColors = when (lvl) {
    1 -> listOf(Color(0xFF1E40AF), Color(0xFF3B82F6), Color(0xFFBAE6FD), Color(0xFF2563EB), Color(0xFF1E3A8A))
    2 -> listOf(Color(0xFF047857), Color(0xFF10B981), Color(0xFFA7F3D0), Color(0xFF059669), Color(0xFF064E3B))
    3 -> listOf(Color(0xFF6D28D9), Color(0xFFA855F7), Color(0xFFF3E8FF), Color(0xFF9333EA), Color(0xFF4C1D95))
    4 -> listOf(Color(0xFF9F1239), Color(0xFFF43F5E), Color(0xFFFFE4E6), Color(0xFFE11D48), Color(0xFF881337))
    else -> listOf(Color(0xFFB37400), SwarGold, Color.White, SwarGold, Color(0xFF9C5E00))
  }
  drawPath(noseCapPath, brush = Brush.horizontalGradient(noseColors))

  // Crystal-Clear Specular Gloss Streak, Panel Seams & Apex Glint
  val glossStreak = Path().apply {
    moveTo(rx - bodyW * 0.05f, ry - bodyH * 0.54f)
    lineTo(rx - bodyW * 0.17f, ry - bodyH * 0.20f)
    lineTo(rx - bodyW * 0.17f, ry + bodyH * 0.31f)
    lineTo(rx - bodyW * 0.06f, ry + bodyH * 0.31f)
    lineTo(rx - bodyW * 0.06f, ry - bodyH * 0.20f)
    close()
  }
  drawPath(glossStreak, color = Color.White.copy(alpha = 0.72f))
  drawLine(
    color = Color(0xFF303E6B).copy(alpha = 0.35f),
    start = Offset(rx - bodyW * 0.28f, ry - bodyH * 0.24f),
    end = Offset(rx - bodyW * 0.28f, ry + bodyH * 0.32f),
    strokeWidth = (bodyW * 0.015f).coerceAtLeast(1f),
  )
  drawLine(
    color = Color(0xFF303E6B).copy(alpha = 0.35f),
    start = Offset(rx + bodyW * 0.28f, ry - bodyH * 0.24f),
    end = Offset(rx + bodyW * 0.28f, ry + bodyH * 0.32f),
    strokeWidth = (bodyW * 0.015f).coerceAtLeast(1f),
  )
  drawPath(
    hullPath,
    color = if (lvl == 5) SwarGold.copy(alpha = 0.96f) else Color.White.copy(alpha = 0.92f),
    style = Stroke(width = if (lvl >= 3) 2.5f else 2.1f),
  )
  drawCircle(
    color = Color.White.copy(alpha = 0.96f),
    radius = (bodyW * 0.048f).coerceAtLeast(2f),
    center = Offset(rx, ry - bodyH * 0.65f),
  )

  // Supersonic Nose Bow Shockwave Arc (LV.4 & LV.5)
  if (lvl >= 4) {
    val bowArc = Path().apply {
      moveTo(rx - bodyW * 0.62f, ry - bodyH * 0.38f)
      quadraticTo(rx, ry - bodyH * 0.82f, rx + bodyW * 0.62f, ry - bodyH * 0.38f)
    }
    drawPath(
      bowArc,
      color = (if (lvl == 5) SwarGold else SwarCyan).copy(alpha = 0.82f),
      style = Stroke(width = 2.5f, cap = StrokeCap.Round),
    )
  }

  // Stage Collar Rings
  drawLine(
    color = if (lvl >= 3) SwarGold else Color(0xFFB4C6E7),
    start = Offset(rx - bodyW * 0.35f, ry - bodyH * 0.33f),
    end = Offset(rx + bodyW * 0.35f, ry - bodyH * 0.33f),
    strokeWidth = (bodyW * 0.045f).coerceAtLeast(2f),
  )
  drawLine(
    color = Color(0xFF232D52).copy(alpha = 0.55f),
    start = Offset(rx - bodyW * 0.36f, ry - bodyH * 0.31f),
    end = Offset(rx + bodyW * 0.36f, ry - bodyH * 0.31f),
    strokeWidth = (bodyW * 0.016f).coerceAtLeast(1f),
  )

  // Center-Front Sculpted Booster Pod (Sits Cleanly Below Porthole Like 3-Pod Reference Rocket)
  val frontPod = Path().apply {
    moveTo(rx, ry + bodyH * 0.13f)
    lineTo(rx - bodyW * 0.15f, ry + bodyH * 0.22f)
    lineTo(rx - bodyW * 0.15f, ry + bodyH * 0.44f)
    lineTo(rx + bodyW * 0.15f, ry + bodyH * 0.44f)
    lineTo(rx + bodyW * 0.15f, ry + bodyH * 0.22f)
    close()
  }
  drawPath(
    frontPod,
    brush = Brush.horizontalGradient(listOf(Color(0xFF425180), Color.White, primaryColor.copy(alpha = 0.85f), Color(0xFF28345C))),
  )
  drawPath(frontPod, color = Color.White.copy(alpha = 0.86f), style = Stroke(width = 1.4f))
  val frontPodCap = Path().apply {
    moveTo(rx, ry + bodyH * 0.13f)
    lineTo(rx - bodyW * 0.13f, ry + bodyH * 0.21f)
    lineTo(rx + bodyW * 0.13f, ry + bodyH * 0.21f)
    close()
  }
  drawPath(frontPodCap, brush = Brush.horizontalGradient(noseColors))

  // 7. Crystal-Clear Starry Cosmic Cockpit Porthole Viewport
  val portholeR = bodyW * (0.27f + (lvl - 1) * 0.01f)
  val portholeCenter = Offset(rx, ry - bodyH * 0.08f)
  if (lvl >= 3) {
    drawLine(
      color = SwarGold,
      start = Offset(portholeCenter.x - portholeR * 1.55f, portholeCenter.y),
      end = Offset(portholeCenter.x + portholeR * 1.55f, portholeCenter.y),
      strokeWidth = (bodyW * 0.055f).coerceAtLeast(2.4f),
      cap = StrokeCap.Round,
    )
  }
  // Brushed chrome & gold outer porthole frame
  drawCircle(
    color = Color(0xFF182040).copy(alpha = 0.6f),
    radius = portholeR + 6.2f,
    center = portholeCenter,
  )
  drawCircle(
    color = if (lvl >= 3) SwarGold else Color(0xFFCBD5E1),
    radius = portholeR + 4.5f,
    center = portholeCenter,
  )
  drawCircle(
    color = primaryColor.copy(alpha = 0.92f),
    radius = portholeR + 2.0f,
    center = portholeCenter,
  )
  // Deep Midnight Starry Glass Dome
  drawCircle(
    brush = Brush.radialGradient(
      colors = when (lvl) {
        5 -> listOf(Color(0xFF2D1060), Color(0xFF160736), Color(0xFF070217))
        4 -> listOf(Color(0xFF3E0B38), Color(0xFF1E051E), Color(0xFF0A010E))
        3 -> listOf(Color(0xFF241154), Color(0xFF11062C), Color(0xFF060214))
        2 -> listOf(Color(0xFF0B3B49), Color(0xFF06202C), Color(0xFF020E18))
        else -> listOf(Color(0xFF102A6B), Color(0xFF08163D), Color(0xFF03091F))
      },
      center = Offset(portholeCenter.x - portholeR * 0.2f, portholeCenter.y - portholeR * 0.2f),
      radius = (portholeR * 1.15f).coerceAtLeast(5f),
    ),
    radius = portholeR,
    center = portholeCenter,
  )
  // Subtle cosmic stars & crisp glass reflection inside viewport
  if (portholeR >= 6f) {
    drawCircle(Color.White.copy(alpha = 0.78f), radius = (portholeR * 0.09f).coerceAtLeast(1.2f), center = Offset(portholeCenter.x + portholeR * 0.34f, portholeCenter.y - portholeR * 0.18f))
    drawCircle(SwarCyan.copy(alpha = 0.7f), radius = (portholeR * 0.07f).coerceAtLeast(1f), center = Offset(portholeCenter.x + portholeR * 0.15f, portholeCenter.y + portholeR * 0.36f))
    drawCircle(Color.White.copy(alpha = 0.6f), radius = (portholeR * 0.06f).coerceAtLeast(1f), center = Offset(portholeCenter.x - portholeR * 0.18f, portholeCenter.y + portholeR * 0.22f))
  }
  drawCircle(
    color = Color.White.copy(alpha = 0.85f),
    radius = (portholeR * 0.23f).coerceAtLeast(2f),
    center = Offset(portholeCenter.x - portholeR * 0.35f, portholeCenter.y - portholeR * 0.35f),
  )
}

@Composable
fun LobbyRocketPreviewCard(
  selectedLevel: Int,
  onCycleLevel: () -> Unit,
  onLaunchClick: () -> Unit,
  modifier: Modifier = Modifier,
  onSelectLevel: (Int) -> Unit = { _ -> onCycleLevel() },
) {
  val spec = remember(selectedLevel) { SwarUserIdentity.rocketTierSpec(selectedLevel) }
  val infinite = rememberInfiniteTransition(label = "lobby_rocket_idle")
  val hoverOffset by infinite.animateFloat(
    initialValue = -3f,
    targetValue = 3f,
    animationSpec = infiniteRepeatable(
      animation = tween(900, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "lobby_rocket_hover",
  )
  val flamePulse by infinite.animateFloat(
    initialValue = 0.85f,
    targetValue = 1.2f,
    animationSpec = infiniteRepeatable(
      animation = tween(150, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "lobby_rocket_flame",
  )

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = Color(0xFF130B2E),
    shadowElevation = 6.dp,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 14.dp, vertical = 6.dp)
      .border(
        width = 1.2.dp,
        brush = Brush.horizontalGradient(
          listOf(spec.primaryColor.copy(alpha = 0.85f), SwarGold, SwarCoral.copy(alpha = 0.85f))
        ),
        shape = RoundedCornerShape(20.dp),
      )
      .testTag("lobby_rocket_preview_card"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.horizontalGradient(
            listOf(Color(0xFF1D0F46), Color(0xFF110829), Color(0xFF230E3C))
          )
        )
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Live Rocket Launchpad Visual
      Box(
        modifier = Modifier
          .size(width = 96.dp, height = 136.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(Color(0xFF0A041C))
          .border(1.2.dp, spec.primaryColor.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
          .testTag("lobby_rocket_canvas"),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height
          // Star specks
          drawCircle(Color.White.copy(alpha = 0.55f), radius = 1.8f, center = Offset(w * 0.18f, h * 0.16f))
          drawCircle(SwarCyan.copy(alpha = 0.65f), radius = 2.2f, center = Offset(w * 0.84f, h * 0.22f))
          drawCircle(SwarGold.copy(alpha = 0.6f), radius = 1.8f, center = Offset(w * 0.80f, h * 0.78f))

          drawRoyalRocketShip(
            centerX = w * 0.5f,
            centerY = h * 0.44f + hoverOffset,
            bodyWidth = w * 0.34f,
            bodyHeight = h * 0.54f,
            primaryColor = spec.primaryColor,
            flameColor = spec.flameColor,
            flamePulse = flamePulse,
            ascentProgress = 0.45f,
            rocketLevel = selectedLevel,
          )
        }
      }

      // Rocket Info & Direct 1..5 Rocket Model Selector
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "रूम रॉकेट #${selectedLevel}",
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Surface(
            onClick = onCycleLevel,
            color = spec.primaryColor.copy(alpha = 0.22f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
              .border(1.dp, spec.primaryColor.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
              .testTag("lobby_rocket_level_chip"),
          ) {
            Text(
              text = "LV.$selectedLevel ↻",
              style = MaterialTheme.typography.labelSmall,
              color = SwarGold,
              fontWeight = FontWeight.ExtraBold,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
        Text(
          text = spec.titleHindi,
          style = MaterialTheme.typography.labelSmall,
          color = spec.primaryColor,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        // Quick 1..5 Selector Pills for all 5 Progressive Rocket Designs
        Row(
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          (1..5).forEach { lvl ->
            val active = lvl == selectedLevel
            val tierSpec = SwarUserIdentity.rocketTierSpec(lvl)
            Surface(
              onClick = { onSelectLevel(lvl) },
              color = if (active) tierSpec.primaryColor else Color(0x33FFFFFF),
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier
                .border(
                  width = 1.dp,
                  color = if (active) Color.White else tierSpec.primaryColor.copy(alpha = 0.45f),
                  shape = RoundedCornerShape(8.dp),
                )
                .testTag("lobby_rocket_tier_btn_$lvl"),
            ) {
              Text(
                text = "$lvl",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (active) Color(0xFF130B2E) else Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }
        Text(
          text = "1 से 5 तक हर रॉकेट को बदलकर उड़ाएं",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFD0C7F2),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      // Primary Launch Button
      Button(
        onClick = onLaunchClick,
        colors = ButtonDefaults.buttonColors(
          containerColor = SwarGold,
          contentColor = Color(0xFF1A0D00),
        ),
        shape = RoundedCornerShape(14.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        modifier = Modifier
          .height(48.dp)
          .testTag("lobby_rocket_launch_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.RocketLaunch,
          contentDescription = "रॉकेट उड़ाएं",
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
          text = "उड़ाएं",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.ExtraBold,
        )
      }
    }
  }
}

private fun formatCompactCoins(value: Long): String {
  return when {
    value >= 10_000_000L -> "${"%.1f".format(value / 10_000_000.0)}Cr"
    value >= 100_000L -> "${"%.1f".format(value / 100_000.0)}L"
    value >= 1_000L -> "${value / 1_000L}K"
    else -> value.toString()
  }
}
