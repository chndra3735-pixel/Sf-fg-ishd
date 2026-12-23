package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.model.CpLevelInfo
import com.example.data.model.SwarUserIdentity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Progressive luxury visual specification for CP Seat Heart-Collision ("दिल-दिल टकराव")
 * across every level 1..20 so each higher level visibly looks richer, brighter, and more royal.
 */
data class CpCollisionTierTheme(
  val level: Int,
  val stage: Int,
  val prestigeRatio: Float,
  val colorA: Color,
  val colorB: Color,
  val accentColor: Color,
  val rimGoldColor: Color,
  val auraBgColors: List<Color>,
  val effectLabelHindi: String,
  val waveCount: Int,
  val wingFeathers: Int,
  val haloRings: Int,
  val orbitParticles: Int,
  val burstParticles: Int,
  val godRayCount: Int,
  val shockwaveRings: Int,
  val crownMode: Int, // 0 = none, 1 = pearl star crest, 2 = royal crown, 3 = imperial diamond crown
  val cycleDurationMs: Int,
  val heartScaleBoost: Float,
)

fun cpCollisionThemeFor(
  info: CpLevelInfo,
  collisionStyle: String = "heart_clash",
): CpCollisionTierTheme {
  val lvl = info.level.coerceIn(1, SwarUserIdentity.MAX_CP_LEVEL)
  val prestige = (lvl - 1).coerceIn(0, 19) / 19f
  val stage = when {
    lvl >= 17 -> 5
    lvl >= 13 -> 4
    lvl >= 9 -> 3
    lvl >= 5 -> 2
    else -> 1
  }

  // Stage-native luxury color harmonies
  val basePalette = when (stage) {
    5 -> listOf(
      Color(0xFFFFD54F), // Sovereign Gold
      Color(0xFF00E5FF), // Celestial Diamond Cyan
      Color(0xFFFF4081), // Rose-Ruby Core Accent
      Color(0xFFFFF8D6), // Champagne Platinum Rim
    )
    4 -> listOf(
      Color(0xFFFF2E7A), // Imperial Crimson Rose
      Color(0xFFFFC107), // Molten Royal Gold
      Color(0xFFFF6E40), // Ember Glow Accent
      Color(0xFFFFE57F), // Warm Gold Rim
    )
    3 -> listOf(
      Color(0xFFB388FF), // Royal Amethyst
      Color(0xFFFFD54F), // Regal Gold
      Color(0xFFFF6EC7), // Orchid Pink Accent
      Color(0xFFF3E5F5), // Pearl Rim
    )
    2 -> listOf(
      Color(0xFF29D9FF), // Sapphire Aqua
      Color(0xFFFF6EC7), // Luminous Rose
      Color(0xFFFFD54F), // Soft Gold Spark
      Color(0xFFE0F7FA), // Crystal Ice Rim
    )
    else -> listOf(
      Color(0xFFFF69A6), // Blush Silk Rose
      Color(0xFFFFB2C9), // Pearl Peach Pink
      Color(0xFFFFE082), // Warm Champagne Spark
      Color(0xFFFFF0F5), // Soft Ivory Rim
    )
  }

  // Harmonize user/admin collisionStyle while retaining level prestige rim & richness
  val (cA, cB, accent, rim) = when (collisionStyle) {
    "royal_hearts" -> listOf(
      Color(0xFFFFD54F),
      Color(0xFFC596FF),
      Color(0xFFFF7EB6),
      Color(0xFFFFF3C4),
    )
    "flame_hearts" -> listOf(
      Color(0xFFFF3D5E),
      Color(0xFFFFB300),
      Color(0xFFFF6E40),
      Color(0xFFFFE57F),
    )
    "starlight_hearts" -> listOf(
      Color(0xFF00E5FF),
      Color(0xFFFFD54F),
      Color(0xFFB388FF),
      Color(0xFFE0F7FA),
    )
    else -> basePalette
  }

  val bgColors = when (stage) {
    5 -> listOf(Color(0xFF3E2608), Color(0xFF1F1233), Color(0xFF0D2535))
    4 -> listOf(Color(0xFF3D132B), Color(0xFF240E26), Color(0xFF331B08))
    3 -> listOf(Color(0xFF2D1752), Color(0xFF1B0D36), Color(0xFF261242))
    2 -> listOf(Color(0xFF14214B), Color(0xFF1B103B), Color(0xFF2A123E))
    else -> listOf(Color(0xFF26123A), Color(0xFF190C29), Color(0xFF241033))
  }

  val effectLabel = when {
    lvl >= 19 -> "अनंत सम्राट मिलन"
    lvl >= 17 -> "दिव्य नक्षत्र पंख"
    lvl >= 15 -> "अग्नि प्रेम मुकुट"
    lvl >= 13 -> "शाही स्वर्ण पंख"
    lvl >= 11 -> "अमिथिस्ट आभा"
    lvl >= 9 -> "परी पंख मिलन"
    lvl >= 7 -> "स्वर्णिम लहर"
    lvl >= 5 -> "नीलम-रोज़ ड्रीम"
    lvl >= 3 -> "चमकदार मोती"
    else -> "रेशमी गुलाबी"
  }

  return CpCollisionTierTheme(
    level = lvl,
    stage = stage,
    prestigeRatio = prestige,
    colorA = cA,
    colorB = cB,
    accentColor = accent,
    rimGoldColor = rim,
    auraBgColors = bgColors,
    effectLabelHindi = effectLabel,
    waveCount = when {
      lvl >= 15 -> 4
      lvl >= 8 -> 3
      lvl >= 3 -> 2
      else -> 1
    },
    wingFeathers = when {
      lvl >= 16 -> 4
      lvl >= 11 -> 3
      lvl >= 7 -> 2
      else -> 0
    },
    haloRings = when {
      lvl >= 12 -> 3
      lvl >= 5 -> 2
      else -> 1
    },
    orbitParticles = (2 + lvl / 2).coerceIn(2, 12),
    burstParticles = (5 + (lvl + 1) / 2).coerceIn(5, 15),
    godRayCount = when {
      lvl >= 17 -> 12 + (lvl - 17) * 2
      lvl >= 13 -> 10
      lvl >= 9 -> 6
      else -> 0
    },
    shockwaveRings = when {
      lvl >= 13 -> 3
      lvl >= 5 -> 2
      else -> 1
    },
    crownMode = when {
      lvl >= 17 -> 3
      lvl >= 13 -> 2
      lvl >= 9 -> 1
      else -> 0
    },
    // Higher tiers feel slightly brisker and more alive while staying romantic & readable
    cycleDurationMs = (2800 - lvl * 28).coerceIn(2200, 2800),
    heartScaleBoost = 0.94f + prestige * 0.34f,
  )
}

internal fun traceHeartPath(path: Path, cx: Float, cy: Float, radius: Float) {
  path.reset()
  val r = radius.coerceAtLeast(1.5f)
  path.moveTo(cx, cy + r * 0.88f)
  path.cubicTo(
    cx - r * 1.18f, cy + r * 0.14f,
    cx - r * 1.06f, cy - r * 0.88f,
    cx, cy - r * 0.28f,
  )
  path.cubicTo(
    cx + r * 1.06f, cy - r * 0.88f,
    cx + r * 1.18f, cy + r * 0.14f,
    cx, cy + r * 0.88f,
  )
  path.close()
}

/**
 * Renders an entire progressive luxury CP Heart-Collision animation between [startX] and [endX].
 */
internal fun DrawScope.drawProgressiveCpHeartCollision(
  theme: CpCollisionTierTheme,
  phase: Float,
  startX: Float,
  endX: Float,
  yCenter: Float,
  pathScratch: Path,
  wingScratch: Path,
) {
  val midX = (startX + endX) * 0.5f
  val span = (endX - startX).coerceAtLeast(1f)
  val baseRadius = (size.height * 0.34f).coerceIn(16f, 44f)
  val breath = sin(phase * 2f * PI.toFloat())

  // Physics timeline:
  // 0.00..0.44 approach with sweeping trails & flapping wings
  // 0.44..0.72 passionate collision flash, fused core, god-rays, crown glow & shockwaves
  // 0.72..1.00 gentle celestial dissolve & rebirth
  val approachT = (phase / 0.44f).coerceIn(0f, 1f)
  val easeApproach = approachT * approachT * (3f - 2f * approachT)
  val impactPulse = if (phase in 0.42f..0.74f) {
    sin(((phase - 0.42f) / 0.32f) * PI.toFloat()).coerceIn(0f, 1f)
  } else {
    0f
  }
  val shockwaveT = if (phase >= 0.44f) ((phase - 0.44f) / 0.56f).coerceIn(0f, 1f) else 0f
  val heartFade = when {
    phase < 0.08f -> (phase / 0.08f).coerceIn(0.25f, 1f)
    phase > 0.82f -> ((1f - phase) / 0.18f).coerceIn(0f, 1f)
    else -> 1f
  }

  // 1. Soft atmospheric backdrop bloom bridging the couple seats (richer with stage)
  if (theme.stage >= 2) {
    val bloomAlpha = 0.08f + theme.prestigeRatio * 0.18f + impactPulse * 0.16f
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          theme.accentColor.copy(alpha = bloomAlpha),
          theme.colorA.copy(alpha = bloomAlpha * 0.45f),
          Color.Transparent,
        ),
        center = Offset(midX, yCenter),
        radius = (span * (0.48f + theme.prestigeRatio * 0.14f)).coerceAtLeast(28f),
      ),
      radius = (span * (0.48f + theme.prestigeRatio * 0.14f)).coerceAtLeast(28f),
      center = Offset(midX, yCenter),
    )
  }

  // 2. Layered ornate seat halos around BOTH partner seats
  drawSeatHaloCluster(
    cx = startX,
    cy = yCenter,
    baseRadius = baseRadius,
    primary = theme.colorA,
    secondary = theme.rimGoldColor,
    haloRings = theme.haloRings,
    phase = phase,
    prestige = theme.prestigeRatio,
    direction = 1f,
    breath = breath,
  )
  drawSeatHaloCluster(
    cx = endX,
    cy = yCenter,
    baseRadius = baseRadius,
    primary = theme.colorB,
    secondary = theme.rimGoldColor,
    haloRings = theme.haloRings,
    phase = phase,
    prestige = theme.prestigeRatio,
    direction = -1f,
    breath = -breath,
  )

  // 3. Multi-strand silk/aurora energy bridge connecting the seats
  val steps = 34
  for (w in 0 until theme.waveCount) {
    pathScratch.reset()
    val phaseOffset = w * (1f / theme.waveCount.coerceAtLeast(1))
    val ampScale = (5f + theme.stage * 2.2f + (w % 2) * 3f).coerceAtMost(size.height * 0.24f)
    val freq = 2.2f + w * 0.55f
    val dir = if (w % 2 == 0) 1f else -1f
    for (i in 0..steps) {
      val t = i.toFloat() / steps
      val x = startX + span * t
      val env = sin(t * PI.toFloat())
      val angle = (t * freq - (phase + phaseOffset) * 2f * dir) * PI.toFloat()
      val y = yCenter + sin(angle) * ampScale * env
      if (i == 0) pathScratch.moveTo(x, y) else pathScratch.lineTo(x, y)
    }

    val waveBrush = when (w % 3) {
      0 -> Brush.horizontalGradient(
        colors = listOf(theme.colorA, theme.rimGoldColor, theme.colorB),
        startX = startX,
        endX = endX,
      )
      1 -> Brush.horizontalGradient(
        colors = listOf(theme.colorB, Color.White.copy(alpha = 0.9f), theme.colorA),
        startX = startX,
        endX = endX,
      )
      else -> Brush.horizontalGradient(
        colors = listOf(theme.accentColor, theme.rimGoldColor, theme.accentColor),
        startX = startX,
        endX = endX,
      )
    }

    // Soft outer silk glow behind main wave
    if (w == 0 && theme.stage >= 2) {
      drawPath(
        path = pathScratch,
        brush = waveBrush,
        alpha = 0.26f + theme.prestigeRatio * 0.16f,
        style = Stroke(width = 7.5f + theme.stage * 1.4f, cap = StrokeCap.Round),
      )
    }
    drawPath(
      path = pathScratch,
      brush = waveBrush,
      alpha = if (w == 0) 0.92f else (0.52f + theme.prestigeRatio * 0.22f),
      style = Stroke(
        width = if (w == 0) (3.2f + theme.prestigeRatio * 1.5f) else (1.7f + theme.prestigeRatio * 0.8f),
        cap = StrokeCap.Round,
      ),
    )
  }

  // 4. God-Rays sunburst blooming behind the collision midpoint (Stage 3+)
  if (theme.godRayCount > 0 && (impactPulse > 0.05f || theme.stage >= 5)) {
    val rayStrength = when {
      theme.stage >= 5 -> (0.28f + 0.62f * impactPulse).coerceIn(0f, 0.9f)
      else -> impactPulse * 0.72f
    }
    drawSunburstGodRays(
      cx = midX,
      cy = yCenter,
      rayCount = theme.godRayCount,
      maxLen = (span * (0.28f + 0.14f * impactPulse + theme.prestigeRatio * 0.10f)).coerceAtLeast(18f),
      rotationRad = phase * PI.toFloat() * 0.75f,
      colorA = theme.rimGoldColor,
      colorB = theme.colorB,
      alpha = rayStrength,
    )
  }

  // 5. Orbiting pearls & shooting star comets travelling along the bridge
  for (p in 0 until theme.orbitParticles) {
    val speed = if (p % 3 == 0 && theme.stage >= 3) 1.5f else 1f
    val t = ((phase * speed + p.toFloat() / theme.orbitParticles) % 1f)
    val x = startX + span * t
    val env = sin(t * PI.toFloat())
    val waveY = yCenter + cos((t * 3f - phase * 2f) * PI.toFloat()) * (6f + theme.stage * 2.2f) * env
    val isStar = theme.stage >= 3 && p % 2 == 0
    val pAlpha = (0.35f + 0.65f * env).coerceIn(0f, 1f)
    if (isStar) {
      val sR = (3.5f + theme.prestigeRatio * 2.5f) * (0.65f + 0.45f * env)
      drawFourPointSparkle(
        cx = x,
        cy = waveY,
        outerRadius = sR,
        color = if (p % 4 == 0) theme.rimGoldColor else Color.White,
        alpha = pAlpha,
        path = pathScratch,
      )
    } else {
      val pColor = when (p % 3) {
        0 -> Color.White
        1 -> theme.colorB
        else -> theme.accentColor
      }
      val r = (2.1f + theme.prestigeRatio * 1.4f) * (0.7f + 0.5f * env)
      drawCircle(color = pColor.copy(alpha = pAlpha * 0.35f), radius = r * 2f, center = Offset(x, waveY))
      drawCircle(color = pColor.copy(alpha = pAlpha), radius = r, center = Offset(x, waveY))
    }
  }

  // 6. Approaching / Colliding Twin Hearts with Wings & Comet Trails
  val startOffset = (span * 0.35f) * (1f - easeApproach)
  val rebound = if (phase > 0.46f) {
    val post = ((phase - 0.46f) / 0.22f).coerceIn(0f, 1f)
    sin(post * PI.toFloat()) * (span * 0.03f)
  } else 0f
  val leftHeartX = midX - startOffset - rebound
  val rightHeartX = midX + startOffset + rebound
  val hoverY = yCenter - sin(approachT * PI.toFloat()) * (2f + theme.stage * 0.8f) * (1f - impactPulse)

  val heartR = (size.height * 0.135f).coerceIn(6.5f, 16.5f) *
    theme.heartScaleBoost *
    (1f + 0.34f * impactPulse)

  // Glowing tapered trails behind each approaching heart (Stage 2+)
  if (theme.stage >= 2 && approachT in 0.06f..0.98f) {
    val trailLen = (span * (0.10f + theme.prestigeRatio * 0.09f)) * (1f - impactPulse * 0.7f)
    drawCometTrail(
      headX = leftHeartX,
      tailX = (leftHeartX - trailLen).coerceAtLeast(startX),
      y = hoverY,
      height = heartR * 0.85f,
      color = theme.colorA,
      alpha = 0.55f * heartFade,
    )
    drawCometTrail(
      headX = rightHeartX,
      tailX = (rightHeartX + trailLen).coerceAtMost(endX),
      y = hoverY,
      height = heartR * 0.85f,
      color = theme.colorB,
      alpha = 0.55f * heartFade,
    )
  }

  // Graceful curved angel/seraphim wings behind hearts (Stage 3+ / Lv.7+)
  if (theme.wingFeathers > 0) {
    val flap = 0.18f * sin(phase * 8f * PI.toFloat())
    val wingAlpha = heartFade * (0.72f + theme.prestigeRatio * 0.25f)
    drawHeartWing(
      anchorX = leftHeartX - heartR * 0.48f,
      anchorY = hoverY - heartR * 0.05f,
      wingLength = heartR * (1.25f + theme.wingFeathers * 0.28f),
      direction = -1f, // spreads outward left
      feathers = theme.wingFeathers,
      flapShift = flap,
      primary = theme.rimGoldColor,
      secondary = theme.colorA,
      alpha = wingAlpha,
      path = wingScratch,
    )
    drawHeartWing(
      anchorX = rightHeartX + heartR * 0.48f,
      anchorY = hoverY - heartR * 0.05f,
      wingLength = heartR * (1.25f + theme.wingFeathers * 0.28f),
      direction = 1f, // spreads outward right
      feathers = theme.wingFeathers,
      flapShift = flap,
      primary = theme.rimGoldColor,
      secondary = theme.colorB,
      alpha = wingAlpha,
      path = wingScratch,
    )
  }

  // Left & Right 3D Glossy Jewel Hearts
  drawLuxuryHeart(
    cx = leftHeartX,
    cy = hoverY,
    radius = heartR,
    mainColor = theme.colorA,
    secondaryColor = theme.accentColor,
    rimColor = theme.rimGoldColor,
    alpha = heartFade,
    stage = theme.stage,
    glowBoost = impactPulse,
    path = pathScratch,
  )
  drawLuxuryHeart(
    cx = rightHeartX,
    cy = hoverY,
    radius = heartR,
    mainColor = theme.colorB,
    secondaryColor = theme.colorA,
    rimColor = theme.rimGoldColor,
    alpha = heartFade,
    stage = theme.stage,
    glowBoost = impactPulse,
    path = pathScratch,
  )

  // 7. Fused luminous center heart + crown crest on impact
  if (impactPulse > 0.08f) {
    val coreR = heartR * (0.95f + 0.45f * impactPulse)
    // Bright impact bloom
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          Color.White.copy(alpha = impactPulse * 0.85f),
          theme.rimGoldColor.copy(alpha = impactPulse * 0.55f),
          Color.Transparent,
        ),
        center = Offset(midX, yCenter),
        radius = coreR * 2.5f,
      ),
      radius = coreR * 2.5f,
      center = Offset(midX, yCenter),
    )

    if (theme.stage >= 3) {
      drawLuxuryHeart(
        cx = midX,
        cy = yCenter,
        radius = coreR * 0.92f,
        mainColor = theme.rimGoldColor,
        secondaryColor = theme.accentColor,
        rimColor = Color.White,
        alpha = impactPulse * 0.95f,
        stage = theme.stage,
        glowBoost = 1f,
        path = pathScratch,
      )
    }

    // Floating royal crown / pearl crest right above the fused hearts!
    when (theme.crownMode) {
      1 -> drawFourPointSparkle(
        cx = midX,
        cy = yCenter - coreR * 1.18f,
        outerRadius = coreR * 0.55f * (0.8f + 0.25f * impactPulse),
        color = theme.rimGoldColor,
        alpha = impactPulse,
        path = pathScratch,
      )
      2 -> drawMiniCrown(
        cx = midX,
        cy = yCenter - coreR * 1.12f,
        width = coreR * 1.35f,
        height = coreR * 0.72f,
        goldColor = theme.rimGoldColor,
        jewelColor = theme.colorA,
        alpha = impactPulse,
        imperial = false,
        path = pathScratch,
      )
      3 -> drawMiniCrown(
        cx = midX,
        cy = yCenter - coreR * 1.18f,
        width = coreR * 1.62f,
        height = coreR * 0.88f,
        goldColor = theme.rimGoldColor,
        jewelColor = theme.colorB,
        alpha = (0.35f + impactPulse * 0.65f).coerceIn(0f, 1f),
        imperial = true,
        path = pathScratch,
      )
    }
  } else if (theme.crownMode == 3) {
    // Sovereign Lv.17–20 subtly keeps an ethereal crown halo glowing even between impacts
    drawMiniCrown(
      cx = midX,
      cy = yCenter - heartR * 1.35f,
      width = heartR * 1.18f,
      height = heartR * 0.62f,
      goldColor = theme.rimGoldColor,
      jewelColor = theme.colorB,
      alpha = (0.28f + 0.14f * breath) * heartFade,
      imperial = true,
      path = pathScratch,
    )
  }

  // 8. Expanding multi-ring shockwaves & spiraling burst hearts/diamonds on impact
  if (shockwaveT > 0f) {
    val maxShockR = (span * (0.30f + theme.prestigeRatio * 0.12f)).coerceAtLeast(22f)
    for (ring in 0 until theme.shockwaveRings) {
      val delayed = ((shockwaveT - ring * 0.16f) / (1f - ring * 0.16f).coerceAtLeast(0.2f)).coerceIn(0f, 1f)
      if (delayed <= 0f || delayed >= 1f) continue
      val rAlpha = (1f - delayed).coerceIn(0f, 1f)
      val rRadius = 6f + delayed * maxShockR * (1f + ring * 0.16f)
      val rColor = when (ring) {
        0 -> Color.White
        1 -> theme.rimGoldColor
        else -> theme.colorB
      }
      drawCircle(
        color = rColor.copy(alpha = rAlpha * (0.80f - ring * 0.14f)),
        radius = rRadius,
        center = Offset(midX, yCenter),
        style = Stroke(width = (3.2f - ring * 0.7f) * (1f - delayed * 0.5f)),
      )
    }

    val baseShockAlpha = (1f - shockwaveT).coerceIn(0f, 1f)
    val twistOffset = if (theme.stage >= 3) shockwaveT * 28f else 0f
    for (b in 0 until theme.burstParticles) {
      val deg = b * (360f / theme.burstParticles) + 18f + twistOffset
      val rad = Math.toRadians(deg.toDouble())
      val dist = (6f + shockwaveT * maxShockR * (0.88f + (b % 2) * 0.18f))
      val bx = midX + (cos(rad) * dist).toFloat()
      val by = yCenter + (sin(rad) * dist * 0.72f).toFloat()
      val pColor = when (b % 3) {
        0 -> theme.colorA
        1 -> theme.rimGoldColor
        else -> theme.colorB
      }
      if (theme.stage >= 2 && b % 3 == 1) {
        drawFourPointSparkle(
          cx = bx,
          cy = by,
          outerRadius = (heartR * (0.42f + theme.prestigeRatio * 0.18f)) * baseShockAlpha,
          color = Color.White,
          alpha = baseShockAlpha,
          path = pathScratch,
        )
      } else {
        traceHeartPath(pathScratch, bx, by, (heartR * 0.38f) * baseShockAlpha)
        drawPath(pathScratch, color = pColor.copy(alpha = baseShockAlpha * 0.95f))
        if (theme.stage >= 4) {
          drawPath(
            pathScratch,
            color = Color.White.copy(alpha = baseShockAlpha * 0.65f),
            style = Stroke(width = 0.9f),
          )
        }
      }
    }
  }

  // 9. Crisp center diamond starburst flash at peak collision
  if (impactPulse > 0.18f || theme.stage >= 5) {
    val sAlpha = if (theme.stage >= 5) (0.45f + impactPulse * 0.55f).coerceIn(0f, 1f) else impactPulse
    val starR = (6.5f + theme.prestigeRatio * 5.5f) * (0.8f + 0.5f * impactPulse)
    drawFourPointSparkle(
      cx = midX,
      cy = yCenter,
      outerRadius = starR,
      color = Color.White,
      alpha = sAlpha,
      path = pathScratch,
    )
    if (theme.stage >= 4) {
      drawFourPointSparkle(
        cx = midX,
        cy = yCenter,
        outerRadius = starR * 1.45f,
        color = theme.rimGoldColor,
        alpha = sAlpha * 0.62f,
        path = pathScratch,
      )
    }
  }
}

private fun DrawScope.drawSeatHaloCluster(
  cx: Float,
  cy: Float,
  baseRadius: Float,
  primary: Color,
  secondary: Color,
  haloRings: Int,
  phase: Float,
  prestige: Float,
  direction: Float,
  breath: Float,
) {
  val glowR = baseRadius * (1.28f + prestige * 0.28f)
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        primary.copy(alpha = 0.22f + prestige * 0.18f + 0.06f * breath),
        secondary.copy(alpha = 0.08f + prestige * 0.08f),
        Color.Transparent,
      ),
      center = Offset(cx, cy),
      radius = glowR,
    ),
    radius = glowR,
    center = Offset(cx, cy),
  )

  if (haloRings >= 2) {
    val ring1R = baseRadius * (0.94f + 0.05f * breath)
    drawCircle(
      color = primary.copy(alpha = 0.42f + prestige * 0.25f),
      radius = ring1R,
      center = Offset(cx, cy),
      style = Stroke(width = 1.8f + prestige * 1.1f),
    )
  }

  if (haloRings >= 3) {
    val ring2R = baseRadius * (1.16f + 0.04f * (-breath))
    val dashLen = (ring2R * 0.26f).coerceAtLeast(6f)
    val dashPhase = phase * direction * (dashLen * 4f)
    drawCircle(
      color = secondary.copy(alpha = 0.52f + prestige * 0.24f),
      radius = ring2R,
      center = Offset(cx, cy),
      style = Stroke(
        width = 1.4f + prestige * 0.9f,
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLen, dashLen * 0.65f), dashPhase),
      ),
    )

    // Orbiting diamond pearl nodes on the outer filigree ring
    val nodes = 4
    for (n in 0 until nodes) {
      val rad = ((phase * direction * 360f) + n * (360f / nodes)) * (PI / 180.0)
      val nx = cx + (cos(rad) * ring2R).toFloat()
      val ny = cy + (sin(rad) * ring2R).toFloat()
      drawCircle(color = Color.White.copy(alpha = 0.85f), radius = 2.4f + prestige * 1.2f, center = Offset(nx, ny))
    }
  }
}

private fun DrawScope.drawLuxuryHeart(
  cx: Float,
  cy: Float,
  radius: Float,
  mainColor: Color,
  secondaryColor: Color,
  rimColor: Color,
  alpha: Float,
  stage: Int,
  glowBoost: Float,
  path: Path,
) {
  if (alpha <= 0.02f || radius <= 1.5f) return

  // Soft outer radiant aura behind each heart
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        mainColor.copy(alpha = (0.36f + stage * 0.06f + glowBoost * 0.25f) * alpha),
        Color.Transparent,
      ),
      center = Offset(cx, cy),
      radius = radius * (1.85f + stage * 0.14f),
    ),
    radius = radius * (1.85f + stage * 0.14f),
    center = Offset(cx, cy),
  )

  // Main 3D Jewel Gradient Fill
  traceHeartPath(path, cx, cy, radius)
  drawPath(
    path = path,
    brush = Brush.verticalGradient(
      colors = listOf(
        Color.White.copy(alpha = (0.90f * alpha).coerceIn(0f, 1f)),
        mainColor.copy(alpha = (0.98f * alpha).coerceIn(0f, 1f)),
        secondaryColor.copy(alpha = (0.95f * alpha).coerceIn(0f, 1f)),
      ),
      startY = cy - radius * 0.85f,
      endY = cy + radius * 0.90f,
    ),
  )

  // Luminous inner jewel facet core (gives glossy 3D depth)
  traceHeartPath(path, cx, cy - radius * 0.04f, radius * 0.60f)
  drawPath(
    path = path,
    brush = Brush.radialGradient(
      colors = listOf(
        Color.White.copy(alpha = (0.58f + glowBoost * 0.25f) * alpha),
        mainColor.copy(alpha = 0.08f * alpha),
      ),
      center = Offset(cx - radius * 0.14f, cy - radius * 0.20f),
      radius = radius * 0.72f,
    ),
  )

  // Crisp metallic gold/ivory bevel outline
  traceHeartPath(path, cx, cy, radius)
  drawPath(
    path = path,
    color = (if (stage >= 3) rimColor else Color.White).copy(alpha = alpha * (0.72f + stage * 0.05f)),
    style = Stroke(width = 1.2f + stage * 0.22f, join = StrokeJoin.Round),
  )

  // Curved glass specular highlight on top-left lobe
  drawCircle(
    color = Color.White.copy(alpha = (0.78f * alpha).coerceIn(0f, 1f)),
    radius = radius * 0.16f,
    center = Offset(cx - radius * 0.34f, cy - radius * 0.24f),
  )
  drawCircle(
    color = Color.White.copy(alpha = (0.45f * alpha).coerceIn(0f, 1f)),
    radius = radius * 0.09f,
    center = Offset(cx - radius * 0.18f, cy - radius * 0.39f),
  )
}

private fun DrawScope.drawHeartWing(
  anchorX: Float,
  anchorY: Float,
  wingLength: Float,
  direction: Float, // -1f = left, +1f = right
  feathers: Int,
  flapShift: Float,
  primary: Color,
  secondary: Color,
  alpha: Float,
  path: Path,
) {
  if (feathers <= 0 || alpha <= 0.02f) return
  for (f in 0 until feathers) {
    val ratio = f.toFloat() / feathers.coerceAtLeast(1)
    val len = wingLength * (1f - ratio * 0.22f)
    val lift = (-0.58f + ratio * 0.42f + flapShift * (1f - ratio * 0.3f)) * len
    val droop = (0.14f + ratio * 0.26f) * len
    val tipX = anchorX + direction * len
    val tipY = anchorY + lift

    path.reset()
    path.moveTo(anchorX, anchorY + f * 1.4f)
    path.quadraticTo(
      anchorX + direction * (len * 0.46f),
      anchorY + lift * 1.18f - len * 0.14f,
      tipX,
      tipY,
    )
    path.quadraticTo(
      anchorX + direction * (len * 0.62f),
      anchorY + lift * 0.25f + droop,
      anchorX,
      anchorY + droop * 0.48f + f * 1.6f,
    )
    path.close()

    drawPath(
      path = path,
      brush = Brush.linearGradient(
        colors = listOf(
          primary.copy(alpha = alpha * (0.95f - ratio * 0.18f)),
          secondary.copy(alpha = alpha * (0.72f - ratio * 0.15f)),
          Color.White.copy(alpha = alpha * 0.85f),
        ),
        start = Offset(anchorX, anchorY),
        end = Offset(tipX, tipY),
      ),
    )
    drawPath(
      path = path,
      color = Color.White.copy(alpha = alpha * 0.55f),
      style = Stroke(width = 0.85f),
    )
  }
}

private fun DrawScope.drawCometTrail(
  headX: Float,
  tailX: Float,
  y: Float,
  height: Float,
  color: Color,
  alpha: Float,
) {
  if (alpha <= 0.02f) return
  drawLine(
    brush = Brush.horizontalGradient(
      colors = listOf(
        Color.Transparent,
        color.copy(alpha = alpha * 0.65f),
        Color.White.copy(alpha = alpha),
      ),
      startX = tailX,
      endX = headX,
    ),
    start = Offset(tailX, y),
    end = Offset(headX, y),
    strokeWidth = height.coerceAtLeast(3f),
    cap = StrokeCap.Round,
  )
}

private fun DrawScope.drawSunburstGodRays(
  cx: Float,
  cy: Float,
  rayCount: Int,
  maxLen: Float,
  rotationRad: Float,
  colorA: Color,
  colorB: Color,
  alpha: Float,
) {
  if (rayCount <= 0 || alpha <= 0.02f) return
  for (i in 0 until rayCount) {
    val angle = rotationRad + (i.toFloat() / rayCount) * 2f * PI.toFloat()
    val len = maxLen * if (i % 2 == 0) 1f else 0.68f
    val endX = cx + cos(angle) * len
    val endY = cy + sin(angle) * len * 0.82f
    val color = if (i % 2 == 0) colorA else colorB
    drawLine(
      brush = Brush.linearGradient(
        colors = listOf(color.copy(alpha = alpha), Color.Transparent),
        start = Offset(cx, cy),
        end = Offset(endX, endY),
      ),
      start = Offset(cx, cy),
      end = Offset(endX, endY),
      strokeWidth = if (i % 2 == 0) 3.2f else 1.8f,
      cap = StrokeCap.Round,
    )
  }
}

private fun DrawScope.drawFourPointSparkle(
  cx: Float,
  cy: Float,
  outerRadius: Float,
  color: Color,
  alpha: Float,
  path: Path,
) {
  if (alpha <= 0.02f || outerRadius <= 1f) return
  val inner = outerRadius * 0.24f
  path.reset()
  path.moveTo(cx, cy - outerRadius)
  path.quadraticTo(cx + inner, cy - inner, cx + outerRadius, cy)
  path.quadraticTo(cx + inner, cy + inner, cx, cy + outerRadius)
  path.quadraticTo(cx - inner, cy + inner, cx - outerRadius, cy)
  path.quadraticTo(cx - inner, cy - inner, cx, cy - outerRadius)
  path.close()
  drawPath(path = path, color = color.copy(alpha = alpha.coerceIn(0f, 1f)))
}

private fun DrawScope.drawMiniCrown(
  cx: Float,
  cy: Float,
  width: Float,
  height: Float,
  goldColor: Color,
  jewelColor: Color,
  alpha: Float,
  imperial: Boolean,
  path: Path,
) {
  if (alpha <= 0.02f || width <= 2f) return
  val halfW = width * 0.5f
  val baseY = cy + height * 0.45f
  val peakY = cy - height * 0.55f
  val sidePeakY = cy - height * 0.22f
  val valleyY = cy + height * 0.08f

  path.reset()
  path.moveTo(cx - halfW, baseY)
  path.lineTo(cx - halfW * 0.92f, sidePeakY)
  path.lineTo(cx - halfW * 0.40f, valleyY)
  path.lineTo(cx, peakY)
  path.lineTo(cx + halfW * 0.40f, valleyY)
  path.lineTo(cx + halfW * 0.92f, sidePeakY)
  path.lineTo(cx + halfW, baseY)
  path.close()

  drawPath(
    path = path,
    brush = Brush.verticalGradient(
      colors = listOf(
        Color.White.copy(alpha = alpha),
        goldColor.copy(alpha = alpha),
        Color(0xFFE69A00).copy(alpha = alpha),
      ),
      startY = peakY,
      endY = baseY,
    ),
  )
  drawPath(
    path = path,
    color = Color.White.copy(alpha = alpha * 0.75f),
    style = Stroke(width = 1f, join = StrokeJoin.Round),
  )

  // Center crown jewel + tip pearls
  val jewelR = (height * 0.16f).coerceAtLeast(1.8f)
  drawCircle(color = jewelColor.copy(alpha = alpha), radius = jewelR, center = Offset(cx, cy + height * 0.12f))
  drawCircle(color = Color.White.copy(alpha = alpha), radius = jewelR * 0.7f, center = Offset(cx, peakY - jewelR * 0.5f))
  if (imperial) {
    drawCircle(color = jewelColor.copy(alpha = alpha), radius = jewelR * 0.72f, center = Offset(cx - halfW * 0.92f, sidePeakY - jewelR * 0.4f))
    drawCircle(color = jewelColor.copy(alpha = alpha), radius = jewelR * 0.72f, center = Offset(cx + halfW * 0.92f, sidePeakY - jewelR * 0.4f))
  }
}
