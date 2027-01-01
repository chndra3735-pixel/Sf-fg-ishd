package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarGold

/**
 * Decorative royal banner displayed at the top of official/admin rooms so every visitor
 * sees the recharge and help contact notice in elegant gold-and-ivory typography.
 */
@Composable
fun OfficialRoomSupportBanner(
  modifier: Modifier = Modifier,
  onContactClick: (() -> Unit)? = null,
) {
  val shimmerTransition = rememberInfiniteTransition(label = "supportBannerShimmer")
  val shimmerShift by shimmerTransition.animateFloat(
    initialValue = -160f,
    targetValue = 520f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 3600, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "supportBannerShift",
  )

  val borderBrush = Brush.linearGradient(
    colors = listOf(
      SwarGold.copy(alpha = 0.55f),
      Color(0xFFFFF3B0),
      SwarCyan.copy(alpha = 0.78f),
      SwarGold.copy(alpha = 0.65f),
    ),
    start = Offset(shimmerShift, 0f),
    end = Offset(shimmerShift + 260f, 120f),
  )

  val bgBrush = Brush.horizontalGradient(
    colors = listOf(
      Color(0xE8260F38),
      Color(0xEE180E30),
      Color(0xE82A113C),
    ),
  )

  val interactiveModifier = if (onContactClick != null) {
    Modifier
      .minimumInteractiveComponentSize()
      .clickable(onClick = onContactClick)
  } else {
    Modifier
  }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color.Transparent,
    border = BorderStroke(1.3.dp, borderBrush),
    shadowElevation = 6.dp,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 4.dp)
      .clip(RoundedCornerShape(16.dp))
      .then(interactiveModifier)
      .testTag("official_room_support_banner"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(bgBrush)
        .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(
              Brush.linearGradient(listOf(Color(0x44FFD166), Color(0x3300E5FF))),
            ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.SupportAgent,
            contentDescription = stringResource(id = R.string.official_support_banner_title),
            tint = SwarGold,
            modifier = Modifier.size(20.dp),
          )
        }

        Column(
          modifier = Modifier.weight(1f),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
          Text(
            text = stringResource(id = R.string.helpline_service_center),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Serif,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 10.5.sp,
              letterSpacing = 0.5.sp,
            ),
            color = SwarCyan,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.testTag("official_support_banner_heading"),
          )
          Text(
            text = stringResource(id = R.string.official_support_banner_title),
            style = MaterialTheme.typography.titleSmall.copy(
              fontFamily = FontFamily.Serif,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 14.sp,
              letterSpacing = 0.35.sp,
              shadow = Shadow(
                color = Color(0xAA000000),
                offset = Offset(0f, 1.5f),
                blurRadius = 4f,
              ),
            ),
            color = Color(0xFFFFDF7A),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.testTag("official_support_banner_title"),
          )
          Text(
            text = stringResource(id = R.string.official_support_banner_subtitle),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Serif,
              fontStyle = FontStyle.Italic,
              fontWeight = FontWeight.Medium,
              fontSize = 11.5.sp,
              letterSpacing = 0.2.sp,
            ),
            color = Color(0xFFEAF7FF),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.testTag("official_support_banner_subtitle"),
          )
        }

        Icon(
          imageVector = Icons.Filled.AutoAwesome,
          contentDescription = null,
          tint = SwarCyan.copy(alpha = 0.9f),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}
