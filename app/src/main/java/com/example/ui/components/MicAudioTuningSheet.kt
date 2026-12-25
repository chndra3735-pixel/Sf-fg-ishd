package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.VoiceAudioEngine.MicAudioTuning
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarDeepNight
import com.example.ui.theme.SwarGold
import com.example.ui.theme.SwarViolet
import kotlin.math.roundToInt

/**
 * Live Mic Audio Tuning bottom sheet available in EVERY voice room (including other users' rooms).
 * Lets the speaker control Bass, Mid, Treble, Echo/Reverb, Mic Volume Boost (50%–400%),
 * and toggle the one-tap Pro Boost preset so their voice stays crystal clear and loudest.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MicAudioTuningSheet(
  tuning: MicAudioTuning,
  onUpdateTuning: (MicAudioTuning) -> Unit,
  onResetTuning: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = Color(0xFF15102A),
    contentColor = Color.White,
  ) {
    MicAudioTuningContent(
      tuning = tuning,
      onUpdateTuning = onUpdateTuning,
      onResetTuning = onResetTuning,
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp)
        .padding(bottom = 28.dp),
    )
  }
}

@Composable
internal fun MicAudioTuningContent(
  tuning: MicAudioTuning,
  onUpdateTuning: (MicAudioTuning) -> Unit,
  onResetTuning: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val safe = tuning.sanitized()
  Column(
    modifier = modifier.testTag("mic_tuning_sheet_content"),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Header
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(CircleShape)
          .background(Brush.linearGradient(listOf(SwarCyan, SwarViolet))),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Tune,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(22.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "माइक आवाज़ सेटिंग",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
        Text(
          text = "बास • मिड • ट्रेबल • इको • सबसे ऊँची आवाज़",
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFFBDB4DF),
        )
      }
    }

    // One-tap Pro Boost master card
    val proActive = safe.voicePriorityMax && safe.micBoostPercent >= 300
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = if (proActive) Color(0x33FFD166) else Color(0x1EFFFFFF),
      border = BorderStroke(
        width = 1.2.dp,
        color = if (proActive) SwarGold else Color(0x33FFFFFF),
      ),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("mic_tuning_pro_boost_card"),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (proActive) SwarGold else Color(0x33FFD166)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Bolt,
            contentDescription = null,
            tint = if (proActive) SwarDeepNight else SwarGold,
            modifier = Modifier.size(22.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "सबसे ऊँची आवाज़ (Pro Boost)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (proActive) SwarGold else Color.White,
          )
          Text(
            text = "किसी भी रूम में आपकी आवाज़ साफ़ और सबसे ऊपर रखे (350%)",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFD6CFF0),
          )
        }
        Switch(
          checked = proActive,
          onCheckedChange = { enable ->
            if (enable) {
              onUpdateTuning(MicAudioTuning.PRO_BOOST.copy(echoEnabled = safe.echoEnabled))
            } else {
              onUpdateTuning(MicAudioTuning.NORMAL.copy(echoEnabled = safe.echoEnabled))
            }
          },
          colors = SwitchDefaults.colors(
            checkedThumbColor = SwarDeepNight,
            checkedTrackColor = SwarGold,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = Color(0x44FFFFFF),
          ),
          modifier = Modifier.testTag("mic_tuning_pro_boost_switch"),
        )
      }
    }

    // Presets Row
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PresetChip(
        label = "सामान्य",
        selected = safe == MicAudioTuning.NORMAL,
        onClick = { onUpdateTuning(MicAudioTuning.NORMAL) },
        testTag = "mic_preset_normal",
      )
      PresetChip(
        label = "डीप बास",
        selected = safe.bassDb == MicAudioTuning.DEEP_BASS.bassDb &&
          safe.midDb == MicAudioTuning.DEEP_BASS.midDb &&
          safe.trebleDb == MicAudioTuning.DEEP_BASS.trebleDb &&
          safe.micBoostPercent == MicAudioTuning.DEEP_BASS.micBoostPercent,
        onClick = { onUpdateTuning(MicAudioTuning.DEEP_BASS.copy(echoEnabled = safe.echoEnabled)) },
        testTag = "mic_preset_deep_bass",
      )
      PresetChip(
        label = "क्रिस्टल",
        selected = safe.bassDb == MicAudioTuning.CRYSTAL.bassDb &&
          safe.midDb == MicAudioTuning.CRYSTAL.midDb &&
          safe.trebleDb == MicAudioTuning.CRYSTAL.trebleDb &&
          safe.micBoostPercent == MicAudioTuning.CRYSTAL.micBoostPercent,
        onClick = { onUpdateTuning(MicAudioTuning.CRYSTAL.copy(echoEnabled = safe.echoEnabled)) },
        testTag = "mic_preset_crystal",
      )
      PresetChip(
        label = "सुपर लाउड",
        selected = safe.voicePriorityMax &&
          safe.micBoostPercent == MicAudioTuning.PRO_BOOST.micBoostPercent,
        onClick = { onUpdateTuning(MicAudioTuning.PRO_BOOST.copy(echoEnabled = safe.echoEnabled)) },
        testTag = "mic_preset_super_loud",
      )
    }

    HorizontalDivider(color = Color(0x22FFFFFF))

    // Mic Volume Boost Slider (50% - 400%)
    TuningSliderRow(
      label = "माइक वॉल्यूम बूस्ट",
      valueText = "${safe.micBoostPercent}%",
      icon = Icons.Filled.VolumeUp,
      accent = SwarGold,
      value = safe.micBoostPercent.toFloat(),
      valueRange = MicAudioTuning.MIN_MIC_BOOST_PERCENT.toFloat()..MicAudioTuning.MAX_MIC_BOOST_PERCENT.toFloat(),
      onValueChange = { raw ->
        val pct = (raw / 5f).roundToInt() * 5
        onUpdateTuning(safe.copy(micBoostPercent = pct, voicePriorityMax = pct >= 300))
      },
      testTag = "mic_slider_boost",
    )

    // Bass Slider
    TuningSliderRow(
      label = "बास (Bass)",
      valueText = formatDb(safe.bassDb),
      icon = Icons.Filled.GraphicEq,
      accent = SwarCyan,
      value = safe.bassDb.toFloat(),
      valueRange = MicAudioTuning.MIN_EQ_DB.toFloat()..MicAudioTuning.MAX_EQ_DB.toFloat(),
      onValueChange = { raw ->
        onUpdateTuning(safe.copy(bassDb = raw.roundToInt()))
      },
      testTag = "mic_slider_bass",
    )

    // Mid Slider
    TuningSliderRow(
      label = "मिड (Mid • आवाज़ स्पष्टता)",
      valueText = formatDb(safe.midDb),
      icon = Icons.Filled.GraphicEq,
      accent = Color(0xFF9E8CFF),
      value = safe.midDb.toFloat(),
      valueRange = MicAudioTuning.MIN_EQ_DB.toFloat()..MicAudioTuning.MAX_EQ_DB.toFloat(),
      onValueChange = { raw ->
        onUpdateTuning(safe.copy(midDb = raw.roundToInt()))
      },
      testTag = "mic_slider_mid",
    )

    // Treble Slider
    TuningSliderRow(
      label = "ट्रेबल (Treble • शार्पनेस)",
      valueText = formatDb(safe.trebleDb),
      icon = Icons.Filled.GraphicEq,
      accent = Color(0xFFFF7AA2),
      value = safe.trebleDb.toFloat(),
      valueRange = MicAudioTuning.MIN_EQ_DB.toFloat()..MicAudioTuning.MAX_EQ_DB.toFloat(),
      onValueChange = { raw ->
        onUpdateTuning(safe.copy(trebleDb = raw.roundToInt()))
      },
      testTag = "mic_slider_treble",
    )

    // Echo / Reverb Toggle
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = Color(0x18FFFFFF),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.SurroundSound,
          contentDescription = null,
          tint = SwarCyan,
          modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "इको / रिवर्ब (KTV Echo)",
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "आवाज़ में स्टूडियो जैसी गूँज जोड़ें",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFBDB4DF),
          )
        }
        Switch(
          checked = safe.echoEnabled,
          onCheckedChange = { enabled ->
            onUpdateTuning(safe.copy(echoEnabled = enabled))
          },
          colors = SwitchDefaults.colors(
            checkedThumbColor = SwarDeepNight,
            checkedTrackColor = SwarCyan,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = Color(0x44FFFFFF),
          ),
          modifier = Modifier.testTag("mic_tuning_echo_switch"),
        )
      }
    }

    // Reset button
    OutlinedButton(
      onClick = onResetTuning,
      border = BorderStroke(1.dp, Color(0x44FFFFFF)),
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
        .testTag("mic_tuning_reset_button"),
    ) {
      Icon(
        imageVector = Icons.Filled.Refresh,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "डिफ़ॉल्ट सेटिंग पर रीसेट करें",
        color = Color.White,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

@Composable
private fun PresetChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = {
      Text(
        text = label,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      )
    },
    colors = FilterChipDefaults.filterChipColors(
      containerColor = Color(0x1EFFFFFF),
      labelColor = Color(0xFFD6CFF0),
      selectedContainerColor = SwarCyan,
      selectedLabelColor = SwarDeepNight,
    ),
    border = FilterChipDefaults.filterChipBorder(
      enabled = true,
      selected = selected,
      borderColor = Color(0x33FFFFFF),
      selectedBorderColor = SwarCyan,
    ),
    modifier = Modifier
      .height(48.dp)
      .testTag(testTag),
  )
}

@Composable
private fun TuningSliderRow(
  label: String,
  valueText: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  accent: Color,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
  testTag: String,
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White,
          fontWeight = FontWeight.Medium,
        )
      }
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.2f),
      ) {
        Text(
          text = valueText,
          style = MaterialTheme.typography.labelMedium,
          color = accent,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
      }
    }
    Slider(
      value = value.coerceIn(valueRange.start, valueRange.endInclusive),
      onValueChange = onValueChange,
      valueRange = valueRange,
      colors = SliderDefaults.colors(
        thumbColor = accent,
        activeTrackColor = accent,
        inactiveTrackColor = Color(0x33FFFFFF),
      ),
      modifier = Modifier
        .fillMaxWidth()
        .testTag(testTag),
    )
  }
}

private fun formatDb(db: Int): String = if (db > 0) "+$db dB" else "$db dB"
