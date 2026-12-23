package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.model.SvipSystem
import kotlin.math.PI
import kotlin.math.sin

/**
 * Luxury visual theme tokens for built-in SVIP 1..5 badges, entry banners, and typing plaques.
 * Colors harmonize strictly with [SvipSystem.tierForLevel]:
 *  - SVIP 1: Imperial Jade/Emerald Platinum
 *  - SVIP 2: Sovereign Sapphire Blue
 *  - SVIP 3: Royal Amethyst Violet
 *  - SVIP 4: Majestic Ruby Crimson
 *  - SVIP 5: Supreme 24K Obsidian Gold Emperor
 */
data class SvipLuxuryTheme(
  val level: Int,
  val prestigeRatio: Float,
  val titleHindi: String,
  val deepBgStart: Color,
  val deepBgMid: Color,
  val deepBgEnd: Color,
  val jewelPrimary: Color,
  val jewelSecondary: Color,
  val metallicRim: Color,
  val champagneHighlight: Color,
  val wingGlow: Color,
  val crestStarCount: Int,
)

fun svipLuxuryThemeFor(svipLevel: Int): SvipLuxuryTheme {
  val safeLvl = svipLevel.coerceIn(1, SvipSystem.MAX_SVIP_LEVEL)
  val spec = SvipSystem.tierForLevel(safeLvl)
  val prestige = ((safeLvl - 1) / 4f).coerceIn(0f, 1f)
  val (bgStart, bgMid, bgEnd, rankHindi) = when (safeLvl) {
    1 -> listOf(Color(0xFF041D1A), Color(0xFF0B423C), Color(0xFF041614), "जेड VIP")
    2 -> listOf(Color(0xFF061634), Color(0xFF103776), Color(0xFF051128), "नीलम VIP")
    3 -> listOf(Color(0xFF170733), Color(0xFF3E1478), Color(0xFF120526), "अमिथिस्ट VIP")
    4 -> listOf(Color(0xFF2B0512), Color(0xFF690E2A), Color(0xFF1F030C), "रूबी शाही")
    else -> listOf(Color(0xFF160E02), Color(0xFF523505), Color(0xFF140B1F), "सम्राट स्वर्ण")
  }
  return SvipLuxuryTheme(
    level = safeLvl,
    prestigeRatio = prestige,
    titleHindi = rankHindi as String,
    deepBgStart = bgStart as Color,
    deepBgMid = bgMid as Color,
    deepBgEnd = bgEnd as Color,
    jewelPrimary = spec.shieldPrimary,
    jewelSecondary = spec.shieldSecondary,
    metallicRim = spec.rimColor,
    champagneHighlight = Color(0xFFFFFBE6),
    wingGlow = spec.wingGlow,
    crestStarCount = safeLvl,
  )
}

/**
 * Draws an ornate sculpted SVIP royal crest shield with tiny spread wings, perched 3-peak crown,
 * beveled metallic frame, and central faceted diamond jewel. Works cleanly at both pill (14..18dp)
 * and entry-medallion (30..44dp) sizes.
 */
internal fun DrawScope.drawRoyalSvipEmblem(
  theme: SvipLuxuryTheme,
  cx: Float,
  cy: Float,
  radius: Float,
  glowPulse: Float,
  showWings: Boolean = true,
  path: Path,
) {
  val r = radius.coerceAtLeast(4f)

  // Soft outer aura
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        theme.wingGlow.copy(alpha = 0.45f * glowPulse),
        theme.metallicRim.copy(alpha = 0.16f * glowPulse),
        Color.Transparent,
      ),
      center = Offset(cx, cy),
      radius = r * 1.55f,
    ),
    radius = r * 1.55f,
    center = Offset(cx, cy),
  )

  // Side micro-seraphim wings behind the shield
  if (showWings) {
    val wingW = r * (0.95f + theme.prestigeRatio * 0.25f)
    val wingH = r * 0.52f
    listOf(-1f, 1f).forEach { dir ->
      path.reset()
      path.moveTo(cx + dir * r * 0.45f, cy - wingH * 0.18f)
      path.lineTo(cx + dir * (r * 0.45f + wingW), cy - wingH * 0.72f)
      path.lineTo(cx + dir * (r * 0.45f + wingW * 0.72f), cy - wingH * 0.05f)
      path.lineTo(cx + dir * (r * 0.45f + wingW * 0.52f), cy + wingH * 0.34f)
      path.lineTo(cx + dir * r * 0.42f, cy + wingH * 0.26f)
      path.close()
      drawPath(
        path = path,
        brush = Brush.linearGradient(
          colors = listOf(theme.champagneHighlight, theme.metallicRim, theme.jewelPrimary),
          start = Offset(cx, cy),
          end = Offset(cx + dir * (r + wingW), cy - wingH * 0.5f),
        ),
      )
      drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.65f),
        style = Stroke(width = (r * 0.08f).coerceAtLeast(0.6f), join = StrokeJoin.Round),
      )
    }
  }

  // Heraldic beveled shield body
  val shieldTop = cy - r * 0.68f
  val shieldBottom = cy + r * 0.88f
  val shieldHalfW = r * 0.68f
  path.reset()
  path.moveTo(cx, shieldTop)
  path.lineTo(cx + shieldHalfW, shieldTop + r * 0.26f)
  path.lineTo(cx + shieldHalfW * 0.84f, cy + r * 0.34f)
  path.lineTo(cx, shieldBottom)
  path.lineTo(cx - shieldHalfW * 0.84f, cy + r * 0.34f)
  path.lineTo(cx - shieldHalfW, shieldTop + r * 0.26f)
  path.close()

  drawPath(
    path = path,
    brush = Brush.verticalGradient(
      colors = listOf(
        theme.jewelPrimary,
        theme.deepBgMid,
        theme.jewelSecondary,
      ),
      startY = shieldTop,
      endY = shieldBottom,
    ),
  )
  drawPath(
    path = path,
    brush = Brush.linearGradient(
      colors = listOf(theme.champagneHighlight, theme.metallicRim, theme.jewelPrimary, theme.metallicRim),
      start = Offset(cx - shieldHalfW, shieldTop),
      end = Offset(cx + shieldHalfW, shieldBottom),
    ),
    style = Stroke(width = (r * 0.14f).coerceAtLeast(1.0f), join = StrokeJoin.Round),
  )

  // Center faceted diamond jewel inside the shield
  val gemR = r * 0.34f
  val gemCy = cy + r * 0.06f
  path.reset()
  path.moveTo(cx, gemCy - gemR)
  path.lineTo(cx + gemR * 0.82f, gemCy)
  path.lineTo(cx, gemCy + gemR)
  path.lineTo(cx - gemR * 0.82f, gemCy)
  path.close()
  drawPath(
    path = path,
    brush = Brush.verticalGradient(
      colors = listOf(Color.White, theme.jewelPrimary, theme.metallicRim),
      startY = gemCy - gemR,
      endY = gemCy + gemR,
    ),
  )
  drawPath(
    path = path,
    color = Color.White.copy(alpha = 0.85f),
    style = Stroke(width = (r * 0.06f).coerceAtLeast(0.5f)),
  )

  // Crisp tiny 3-peak crown perched atop shield
  val cw = r * 0.72f
  val ch = r * 0.34f
  val cBaseY = shieldTop + r * 0.08f
  path.reset()
  path.moveTo(cx - cw * 0.5f, cBaseY)
  path.lineTo(cx - cw * 0.56f, cBaseY - ch * 0.72f)
  path.lineTo(cx - cw * 0.22f, cBaseY - ch * 0.28f)
  path.lineTo(cx, cBaseY - ch)
  path.lineTo(cx + cw * 0.22f, cBaseY - ch * 0.28f)
  path.lineTo(cx + cw * 0.56f, cBaseY - ch * 0.72f)
  path.lineTo(cx + cw * 0.5f, cBaseY)
  path.close()
  drawPath(
    path = path,
    brush = Brush.verticalGradient(
      colors = listOf(theme.champagneHighlight, theme.metallicRim),
      startY = cBaseY - ch,
      endY = cBaseY,
    ),
  )
}

/**
 * Draws imperial diagonal spotlight auroras, engraved inner bevel frame, top-edge diamond tier pips
 * (1..5 diamonds matching SVIP level), and gilded corner chevrons inside the SVIP entry banner chariot.
 */
internal fun DrawScope.drawRoyalSvipEntryChariotOverlay(
  theme: SvipLuxuryTheme,
  sparklePhase: Float,
  glowPulse: Float,
  compact: Boolean,
  path: Path,
) {
  val w = size.width
  val h = size.height

  // 1. Twin sweeping golden-jewel spotlight beams across the dark velvet banner
  val beam1X = w * ((sparklePhase * 1.35f) % 1.25f - 0.12f)
  val beam2X = w * (1.12f - ((sparklePhase * 1.05f) % 1.25f))
  drawLine(
    brush = Brush.verticalGradient(
      listOf(theme.champagneHighlight.copy(alpha = 0.26f * glowPulse), theme.metallicRim.copy(alpha = 0.14f), Color.Transparent)
    ),
    start = Offset(beam1X, 0f),
    end = Offset(beam1X + h * 0.58f, h),
    strokeWidth = (if (compact) 9.dp else 16.dp).toPx(),
  )
  drawLine(
    brush = Brush.verticalGradient(
      listOf(theme.jewelPrimary.copy(alpha = 0.26f * glowPulse), Color.Transparent)
    ),
    start = Offset(beam2X, 0f),
    end = Offset(beam2X - h * 0.48f, h),
    strokeWidth = (if (compact) 7.dp else 12.dp).toPx(),
  )

  // 2. Engraved inner metallic bevel line tracing the chamfered chariot edges
  val inset = if (compact) 2.5.dp.toPx() else 3.8.dp.toPx()
  val cut = (if (compact) 10f else 18f).coerceAtMost((h - inset * 2f) * 0.28f)
  path.reset()
  path.moveTo(inset + cut, inset)
  path.lineTo(w - inset - cut, inset)
  path.lineTo(w - inset, inset + cut)
  path.lineTo(w - inset, h - inset - cut)
  path.lineTo(w - inset - cut, h - inset)
  path.lineTo(inset + cut, h - inset)
  path.lineTo(inset, h - inset - cut)
  path.lineTo(inset, inset + cut)
  path.close()
  drawPath(
    path = path,
    brush = Brush.horizontalGradient(
      colors = listOf(
        theme.metallicRim.copy(alpha = 0.20f),
        theme.champagneHighlight.copy(alpha = 0.65f * glowPulse),
        theme.jewelPrimary.copy(alpha = 0.52f),
        theme.champagneHighlight.copy(alpha = 0.65f * glowPulse),
        theme.metallicRim.copy(alpha = 0.20f),
      )
    ),
    style = Stroke(width = if (compact) 0.75.dp.toPx() else 1.1.dp.toPx()),
  )

  // 3. 4 Faceted corner diamond cabochons with bright specular centers
  val gemOff = if (compact) 5.5.dp.toPx() else 9.dp.toPx()
  val gemR = if (compact) 2.4.dp.toPx() else 3.8.dp.toPx()
  listOf(
    Offset(gemOff, gemOff),
    Offset(w - gemOff, gemOff),
    Offset(gemOff, h - gemOff - 2.dp.toPx()),
    Offset(w - gemOff, h - gemOff - 2.dp.toPx()),
  ).forEach { c ->
    path.reset()
    path.moveTo(c.x, c.y - gemR)
    path.lineTo(c.x + gemR, c.y)
    path.lineTo(c.x, c.y + gemR)
    path.lineTo(c.x - gemR, c.y)
    path.close()
    drawPath(path, theme.jewelPrimary.copy(alpha = 0.92f * glowPulse))
    drawPath(path, Color.White.copy(alpha = 0.88f), style = Stroke(0.75.dp.toPx()))
    drawCircle(Color.White.copy(alpha = 0.9f), radius = gemR * 0.28f, center = Offset(c.x - gemR * 0.16f, c.y - gemR * 0.16f))
  }

  // 4. Top-edge SVIP Rank Diamond Pips (1..5 glowing diamonds indicating exact SVIP tier!)
  val pipCount = theme.crestStarCount.coerceIn(1, 5)
  val pipSpacing = if (compact) 7.dp.toPx() else 10.dp.toPx()
  val pipY = if (compact) 3.5.dp.toPx() else 5.5.dp.toPx()
  val pipStartX = w * 0.5f - ((pipCount - 1) * pipSpacing * 0.5f)
  val pipR = if (compact) 1.7.dp.toPx() else 2.5.dp.toPx()
  for (i in 0 until pipCount) {
    val px = pipStartX + i * pipSpacing
    val twinkle = (0.72f + 0.28f * sin((sparklePhase * 2f * PI + i * 0.9).toDouble()).toFloat()).coerceIn(0.45f, 1f)
    path.reset()
    path.moveTo(px, pipY - pipR)
    path.lineTo(px + pipR * 0.82f, pipY)
    path.lineTo(px, pipY + pipR)
    path.lineTo(px - pipR * 0.82f, pipY)
    path.close()
    drawPath(path, theme.champagneHighlight.copy(alpha = twinkle))
    drawPath(path, theme.metallicRim.copy(alpha = twinkle * 0.9f), style = Stroke(0.55.dp.toPx()))
  }

  // 5. Gilded horizontal side chevrons reinforcing royal VIP insignia
  val chevH = if (compact) 4.dp.toPx() else 6.dp.toPx()
  val chevY = h * 0.5f
  drawLine(
    brush = Brush.horizontalGradient(listOf(theme.metallicRim.copy(alpha = 0.78f), Color.Transparent)),
    start = Offset(if (compact) 4.dp.toPx() else 6.dp.toPx(), chevY - chevH),
    end = Offset(if (compact) 12.dp.toPx() else 18.dp.toPx(), chevY),
    strokeWidth = 1.dp.toPx(),
    cap = StrokeCap.Round,
  )
  drawLine(
    brush = Brush.horizontalGradient(listOf(theme.metallicRim.copy(alpha = 0.78f), Color.Transparent)),
    start = Offset(if (compact) 4.dp.toPx() else 6.dp.toPx(), chevY + chevH),
    end = Offset(if (compact) 12.dp.toPx() else 18.dp.toPx(), chevY),
    strokeWidth = 1.dp.toPx(),
    cap = StrokeCap.Round,
  )
}
