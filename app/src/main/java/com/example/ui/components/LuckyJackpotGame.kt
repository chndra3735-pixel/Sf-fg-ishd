package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoubleArrow
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarGold
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale
import kotlin.random.Random

/**
 * Fruit wheel items matching the classic 8-fruit Lucky Pro JACKPOT layout.
 */
enum class LuckyFruit(
  val id: String,
  val hindiName: String,
  val emoji: String,
  val multiplier: Int,
  val weight: Int,
  val accentColorHex: Long,
) {
  ORANGE("orange", "संतरा", "🍊", 5, 22, 0xFFFF8C2B),
  LEMON("lemon", "नींबू", "🍋", 5, 22, 0xFFF4D03F),
  GRAPE("grape", "अंगूर", "🍇", 5, 22, 0xFF9B59B6),
  CHERRY("cherry", "चेरी", "🍒", 5, 22, 0xFFE74C3C),
  APPLE("apple", "सेब", "🍏", 10, 12, 0xFF2ECC71),
  WATERMELON("watermelon", "तरबूज", "🍉", 15, 8, 0xFFFF5E7E),
  MANGO("mango", "आम", "🥭", 25, 4, 0xFFFFB300),
  STRAWBERRY("strawberry", "स्ट्रॉबेरी", "🍓", 45, 2, 0xFFFF2E63);

  val accentColor: Color get() = Color(accentColorHex)
}

data class LuckyChipOption(
  val amount: Long,
  val label: String,
)

data class LuckySpinOutcome(
  val winningFruit: LuckyFruit,
  val isLuckyBonus: Boolean,
  val bonusMultiplier: Int,
  val landedRingIndex: Int,
)

data class LuckyRoundRecord(
  val roundNumber: Int,
  val roundId: Long = roundNumber.toLong(),
  val fruit: LuckyFruit,
  val isLuckyBonus: Boolean,
  val wonCoins: Long,
)

enum class LuckyGamePhase {
  BETTING,
  SPINNING,
  RESULT,
}

data class LuckyLiveRoundSnapshot(
  val roundId: Long,
  val dailyRoundNumber: Int,
  val phase: LuckyGamePhase,
  val secondsLeftInBetting: Int,
  val elapsedInPhaseMs: Long,
  val spinHighlightIndex: Int,
  val outcome: LuckySpinOutcome,
  val poolAmount: Long,
)

object LuckyJackpotEngine {
  const val BETTING_DURATION_SECONDS = 9
  const val BETTING_DURATION_MS = BETTING_DURATION_SECONDS * 1_000L
  const val SPIN_DURATION_MS = 3_000L
  const val RESULT_DURATION_MS = 3_000L
  const val TOTAL_ROUND_DURATION_MS = BETTING_DURATION_MS + SPIN_DURATION_MS + RESULT_DURATION_MS
  const val BASE_JACKPOT_POOL = 38_120_484L
  private const val IST_OFFSET_MS = 19_800_000L // +05:30
  private const val MS_PER_DAY = 86_400_000L
  private const val ROUND_EPOCH_MS = 1_704_067_200_000L // 2024-01-01T00:00:00Z

  /**
   * 10-slot clockwise ring around the center countdown timer:
   * 0: Orange, 1: Lemon, 2: Grape, 3: Cherry, 4: Lucky(Right),
   * 5: Strawberry, 6: Mango, 7: Watermelon, 8: Apple, 9: Lucky(Left)
   */
  val ringFruits: List<LuckyFruit?> = listOf(
    LuckyFruit.ORANGE,
    LuckyFruit.LEMON,
    LuckyFruit.GRAPE,
    LuckyFruit.CHERRY,
    null, // right Lucky
    LuckyFruit.STRAWBERRY,
    LuckyFruit.MANGO,
    LuckyFruit.WATERMELON,
    LuckyFruit.APPLE,
    null, // left Lucky
  )

  val lowStakeChips: List<LuckyChipOption> = listOf(
    LuckyChipOption(1_000L, "1K"),
    LuckyChipOption(5_000L, "5K"),
    LuckyChipOption(10_000L, "10K"),
    LuckyChipOption(50_000L, "50K"),
  )

  val highStakeChips: List<LuckyChipOption> = listOf(
    LuckyChipOption(100_000L, "100K"),
    LuckyChipOption(200_000L, "200K"),
    LuckyChipOption(500_000L, "500K"),
    LuckyChipOption(1_000_000L, "1M"),
  )

  fun ringIndexForFruit(fruit: LuckyFruit): Int {
    val idx = ringFruits.indexOf(fruit)
    return if (idx >= 0) idx else 0
  }

  private fun mix64(seed: Long): Long {
    var z = seed + -0x61c8864680b583ebL
    z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
    z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
    return z xor (z ushr 31)
  }

  private fun rawFruitForRound(roundId: Long): LuckyFruit {
    val rng = Random(mix64(roundId * 0x517cc1b727220a95L))
    return pickWeightedFruit(rng)
  }

  fun pickWeightedFruit(random: Random = Random.Default): LuckyFruit {
    val totalWeight = LuckyFruit.entries.sumOf { it.weight }
    var roll = random.nextInt(totalWeight)
    for (fruit in LuckyFruit.entries) {
      roll -= fruit.weight
      if (roll < 0) return fruit
    }
    return LuckyFruit.ORANGE
  }

  /**
   * Deterministic, varied outcome per roundId so every player watching at the same time sees the
   * same live winning fruit, and consecutive rounds rotate naturally across all 8 fruits.
   */
  fun outcomeForRound(roundId: Long): LuckySpinOutcome {
    val rng = Random(mix64(roundId))
    var fruit = rawFruitForRound(roundId)
    val prevFruit = rawFruitForRound(roundId - 1L)
    if (fruit == prevFruit && rng.nextInt(100) < 70) {
      val alternatives = LuckyFruit.entries.filter { it != prevFruit }
      val totalWeight = alternatives.sumOf { it.weight }
      var roll = rng.nextInt(totalWeight)
      fruit = alternatives.firstOrNull { candidate ->
        roll -= candidate.weight
        roll < 0
      } ?: alternatives.first()
    }
    val isLuckyBonus = rng.nextInt(100) < 12
    val bonusMult = if (isLuckyBonus) 2 else 1
    val landedRingIndex = if (isLuckyBonus) {
      if (rng.nextBoolean()) 4 else 9
    } else {
      ringIndexForFruit(fruit)
    }
    return LuckySpinOutcome(
      winningFruit = fruit,
      isLuckyBonus = isLuckyBonus,
      bonusMultiplier = bonusMult,
      landedRingIndex = landedRingIndex,
    )
  }

  fun rollOutcome(random: Random = Random.Default): LuckySpinOutcome {
    val fruit = pickWeightedFruit(random)
    val isLuckyBonus = random.nextInt(100) < 12
    val bonusMult = if (isLuckyBonus) 2 else 1
    val landedRingIndex = if (isLuckyBonus) {
      if (random.nextBoolean()) 4 else 9
    } else {
      ringIndexForFruit(fruit)
    }
    return LuckySpinOutcome(
      winningFruit = fruit,
      isLuckyBonus = isLuckyBonus,
      bonusMultiplier = bonusMult,
      landedRingIndex = landedRingIndex,
    )
  }

  fun dailyRoundNumberFor(roundId: Long): Int {
    val roundStartUtcMs = ROUND_EPOCH_MS + (roundId * TOTAL_ROUND_DURATION_MS)
    val istMs = roundStartUtcMs + IST_OFFSET_MS
    val msIntoDay = ((istMs % MS_PER_DAY) + MS_PER_DAY) % MS_PER_DAY
    return (msIntoDay / TOTAL_ROUND_DURATION_MS).toInt() + 1
  }

  fun liveSnapshotForTime(nowMs: Long): LuckyLiveRoundSnapshot {
    val safeNow = nowMs.coerceAtLeast(ROUND_EPOCH_MS)
    val sinceEpoch = safeNow - ROUND_EPOCH_MS
    val roundId = sinceEpoch / TOTAL_ROUND_DURATION_MS
    val elapsedInRound = sinceEpoch % TOTAL_ROUND_DURATION_MS
    val dailyRoundNumber = dailyRoundNumberFor(roundId)
    val outcome = outcomeForRound(roundId)

    val phase: LuckyGamePhase
    val secondsLeftInBetting: Int
    val elapsedInPhaseMs: Long
    val spinHighlightIndex: Int

    when {
      elapsedInRound < BETTING_DURATION_MS -> {
        phase = LuckyGamePhase.BETTING
        elapsedInPhaseMs = elapsedInRound
        val remainingMs = BETTING_DURATION_MS - elapsedInRound
        secondsLeftInBetting = ((remainingMs + 999L) / 1_000L).toInt().coerceIn(1, BETTING_DURATION_SECONDS)
        spinHighlightIndex = -1
      }
      elapsedInRound < BETTING_DURATION_MS + SPIN_DURATION_MS -> {
        phase = LuckyGamePhase.SPINNING
        elapsedInPhaseMs = elapsedInRound - BETTING_DURATION_MS
        secondsLeftInBetting = 0
        val progress = (elapsedInPhaseMs.toFloat() / SPIN_DURATION_MS.toFloat()).coerceIn(0f, 1f)
        // Ease-out deceleration landing cleanly on outcome.landedRingIndex
        val eased = 1f - (1f - progress) * (1f - progress)
        val totalSteps = 20 + outcome.landedRingIndex
        val step = (eased * totalSteps).toInt().coerceIn(0, totalSteps)
        spinHighlightIndex = step % ringFruits.size
      }
      else -> {
        phase = LuckyGamePhase.RESULT
        elapsedInPhaseMs = elapsedInRound - BETTING_DURATION_MS - SPIN_DURATION_MS
        secondsLeftInBetting = 0
        spinHighlightIndex = outcome.landedRingIndex
      }
    }

    // Live pool drifts smoothly each round and gently during betting
    val cycleMod = (dailyRoundNumber % 180).toLong()
    val poolBaseShift = cycleMod * 42_500L
    val intraRoundDrift = (elapsedInRound / 500L) * 3_150L
    val poolAmount = BASE_JACKPOT_POOL + poolBaseShift + intraRoundDrift

    return LuckyLiveRoundSnapshot(
      roundId = roundId,
      dailyRoundNumber = dailyRoundNumber,
      phase = phase,
      secondsLeftInBetting = secondsLeftInBetting,
      elapsedInPhaseMs = elapsedInPhaseMs,
      spinHighlightIndex = spinHighlightIndex,
      outcome = outcome,
      poolAmount = poolAmount,
    )
  }

  fun recentHistoryRecords(
    beforeRoundId: Long,
    count: Int = 12,
    playerWinsByRoundId: Map<Long, Long> = emptyMap(),
  ): List<LuckyRoundRecord> {
    return (1..count).map { offset ->
      val rid = (beforeRoundId - offset.toLong()).coerceAtLeast(0L)
      val res = outcomeForRound(rid)
      LuckyRoundRecord(
        roundNumber = dailyRoundNumberFor(rid),
        roundId = rid,
        fruit = res.winningFruit,
        isLuckyBonus = res.isLuckyBonus,
        wonCoins = playerWinsByRoundId[rid] ?: 0L,
      )
    }
  }

  fun calculatePayout(
    bets: Map<LuckyFruit, Long>,
    outcome: LuckySpinOutcome,
  ): Long {
    val staked = bets[outcome.winningFruit] ?: 0L
    if (staked <= 0L) return 0L
    return staked * outcome.winningFruit.multiplier.toLong() * outcome.bonusMultiplier.toLong()
  }

  fun formatCoinsComma(value: Long): String {
    return NumberFormat.getNumberInstance(Locale.US).format(value.coerceAtLeast(0L))
  }

  fun formatChipShort(value: Long): String {
    return when {
      value >= 1_000_000L -> {
        val m = value / 1_000_000.0
        if (value % 1_000_000L == 0L) "${value / 1_000_000L}M" else String.format(Locale.US, "%.1fM", m)
      }
      value >= 1_000L -> {
        val k = value / 1_000.0
        if (value % 1_000L == 0L) "${value / 1_000L}K" else String.format(Locale.US, "%.1fK", k)
      }
      else -> value.toString()
    }
  }
}

/**
 * Small floating side thumbnail button placed directly above the Rocket widget inside the voice room.
 * Tapping opens the interactive Lucky Pro JACKPOT game sheet.
 */
@Composable
fun LuckyJackpotCompactWidget(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  syncedNowMs: Long = System.currentTimeMillis(),
) {
  var liveNowMs by remember { mutableLongStateOf(syncedNowMs) }
  val anchorSynced = remember { mutableLongStateOf(syncedNowMs) }
  val anchorWall = remember { mutableLongStateOf(System.currentTimeMillis()) }
  var elapsedTickMs by remember { mutableLongStateOf(0L) }
  LaunchedEffect(syncedNowMs) {
    val currentEst = anchorSynced.longValue + elapsedTickMs
    if (kotlin.math.abs(syncedNowMs - currentEst) > 2_000L) {
      anchorSynced.longValue = syncedNowMs
      anchorWall.longValue = System.currentTimeMillis()
      elapsedTickMs = 0L
      liveNowMs = syncedNowMs
    }
  }
  LaunchedEffect(Unit) {
    while (true) {
      delay(1_000L)
      val wallDelta = (System.currentTimeMillis() - anchorWall.longValue).coerceAtLeast(0L)
      elapsedTickMs = maxOf(elapsedTickMs + 1_000L, wallDelta)
      liveNowMs = anchorSynced.longValue + elapsedTickMs
    }
  }
  val snapshot = remember(liveNowMs) {
    LuckyJackpotEngine.liveSnapshotForTime(liveNowMs)
  }
  val badgeLabel = when (snapshot.phase) {
    LuckyGamePhase.BETTING -> "LIVE ${snapshot.secondsLeftInBetting}s"
    LuckyGamePhase.SPINNING -> "SPIN!"
    LuckyGamePhase.RESULT -> "${snapshot.outcome.winningFruit.emoji} WIN"
  }

  val transition = rememberInfiniteTransition(label = "lucky_widget_pulse")
  val pulseScale by transition.animateFloat(
    initialValue = 0.96f,
    targetValue = 1.05f,
    animationSpec = infiniteRepeatable(
      animation = tween(950, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "lucky_pulse_scale",
  )
  val glowAlpha by transition.animateFloat(
    initialValue = 0.55f,
    targetValue = 0.95f,
    animationSpec = infiniteRepeatable(
      animation = tween(800, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "lucky_glow_alpha",
  )

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF280509),
    shadowElevation = 6.dp,
    border = BorderStroke(1.5.dp, SwarGold.copy(alpha = glowAlpha)),
    modifier = modifier
      .minimumInteractiveComponentSize()
      .size(width = 74.dp, height = 66.dp)
      .scale(pulseScale)
      .testTag("room_lucky_game_widget"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            listOf(Color(0xFF4A0A0E), Color(0xFF280509), Color(0xFF591408)),
          ),
        ),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0x55FFD166), Color.Transparent),
            center = Offset(size.width / 2f, size.height * 0.42f),
            radius = size.width * 0.55f,
          ),
          radius = size.width * 0.55f,
          center = Offset(size.width / 2f, size.height * 0.42f),
        )
      }
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
      ) {
        Text(
          text = "🍓🍇🥭",
          fontSize = 14.sp,
          maxLines = 1,
        )
        Text(
          text = "JACKPOT",
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Black,
            fontSize = 9.5.sp,
            letterSpacing = 0.4.sp,
            shadow = Shadow(
              color = Color(0xCC000000),
              offset = Offset(0f, 1.5f),
              blurRadius = 3f,
            ),
          ),
          color = Color(0xFFFFDF7A),
          maxLines = 1,
        )
        Surface(
          color = when (snapshot.phase) {
            LuckyGamePhase.BETTING -> Color(0xFFE53935)
            LuckyGamePhase.SPINNING -> Color(0xFF6A1B9A)
            LuckyGamePhase.RESULT -> Color(0xFF2E7D32)
          },
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = badgeLabel,
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.ExtraBold,
              fontSize = 8.sp,
            ),
            color = Color.White,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
          )
        }
      }
    }
  }
}

/**
 * Full bottom-sheet arcade game matching the Lucky Pro JACKPOT fruit wheel layout.
 */
@Composable
fun LuckyJackpotGameSheet(
  userCoins: Long,
  onApplyCoinDelta: ((Long) -> Unit)? = null,
  onShowToast: (String) -> Unit = {},
  onDismiss: () -> Unit,
  syncedNowMs: Long = System.currentTimeMillis(),
) {
  var localCoinsPreview by remember { mutableLongStateOf(if (userCoins > 0L) userCoins else 250_000L) }
  val isLiveCoins = onApplyCoinDelta != null
  val displayedCoins = if (isLiveCoins) userCoins else localCoinsPreview

  var liveNowMs by remember { mutableLongStateOf(syncedNowMs) }
  val anchorSynced = remember { mutableLongStateOf(syncedNowMs) }
  val anchorWall = remember { mutableLongStateOf(System.currentTimeMillis()) }
  var elapsedTickMs by remember { mutableLongStateOf(0L) }
  LaunchedEffect(syncedNowMs) {
    val currentEst = anchorSynced.longValue + elapsedTickMs
    if (kotlin.math.abs(syncedNowMs - currentEst) > 2_000L) {
      anchorSynced.longValue = syncedNowMs
      anchorWall.longValue = System.currentTimeMillis()
      elapsedTickMs = 0L
      liveNowMs = syncedNowMs
    }
  }
  LaunchedEffect(Unit) {
    while (true) {
      delay(100L)
      val wallDelta = (System.currentTimeMillis() - anchorWall.longValue).coerceAtLeast(0L)
      elapsedTickMs = maxOf(elapsedTickMs + 100L, wallDelta)
      liveNowMs = anchorSynced.longValue + elapsedTickMs
    }
  }

  val snapshot = remember(liveNowMs) {
    LuckyJackpotEngine.liveSnapshotForTime(liveNowMs)
  }
  val roundId = snapshot.roundId
  val roundNumber = snapshot.dailyRoundNumber
  val phase = snapshot.phase
  val secondsLeft = snapshot.secondsLeftInBetting
  val highlightedRingIndex = snapshot.spinHighlightIndex
  val currentOutcome = snapshot.outcome

  var userBetPoolBoost by remember { mutableLongStateOf(0L) }
  val jackpotPool = snapshot.poolAmount + userBetPoolBoost
  var todayWin by remember { mutableLongStateOf(0L) }
  var lastRoundWin by remember { mutableLongStateOf(0L) }
  var showHelpOverlay by remember { mutableStateOf(false) }
  var showHistoryOverlay by remember { mutableStateOf(false) }

  // Page 0 = low stakes (1K..50K) so players with smaller balances can play easily; Page 1 = high stakes (100K..1M)
  var chipPageIndex by remember { mutableIntStateOf(if (displayedCoins >= 100_000L) 1 else 0) }
  val activeChips = if (chipPageIndex == 0) LuckyJackpotEngine.lowStakeChips else LuckyJackpotEngine.highStakeChips
  var selectedChipAmount by remember { mutableLongStateOf(activeChips.first().amount) }

  val currentBets = remember { mutableStateMapOf<LuckyFruit, Long>() }
  var bettingRoundId by remember { mutableLongStateOf(roundId) }
  val settledRoundIds = remember { mutableStateListOf<Long>() }
  val playerWinsByRoundId = remember { mutableStateMapOf<Long, Long>() }

  // Recent results automatically reflect the real completed rounds (including the just-finished round during RESULT)
  val latestCompletedRoundId = if (phase == LuckyGamePhase.RESULT) roundId + 1L else roundId
  val recentHistory = remember(latestCompletedRoundId, playerWinsByRoundId.size) {
    LuckyJackpotEngine.recentHistoryRecords(
      beforeRoundId = latestCompletedRoundId,
      count = 12,
      playerWinsByRoundId = playerWinsByRoundId.toMap(),
    )
  }

  // Keep selected chip aligned when paging between low and high stakes
  LaunchedEffect(chipPageIndex) {
    if (activeChips.none { it.amount == selectedChipAmount }) {
      selectedChipAmount = activeChips.first().amount
    }
  }

  // Automatically settle bets as soon as the round reaches RESULT, and clear bets when a new round begins
  LaunchedEffect(roundId, phase) {
    if (phase == LuckyGamePhase.RESULT && bettingRoundId == roundId && roundId !in settledRoundIds) {
      settledRoundIds.add(roundId)
      if (currentBets.isNotEmpty()) {
        val payout = LuckyJackpotEngine.calculatePayout(currentBets.toMap(), currentOutcome)
        lastRoundWin = payout
        playerWinsByRoundId[roundId] = payout
        if (payout > 0L) {
          todayWin += payout
          if (isLiveCoins) {
            onApplyCoinDelta?.invoke(payout)
          } else {
            localCoinsPreview += payout
          }
          onShowToast(
            "🎉 ${currentOutcome.winningFruit.emoji} ${currentOutcome.winningFruit.hindiName} आया! जीत: +${LuckyJackpotEngine.formatCoinsComma(payout)} कॉइंस",
          )
        }
        currentBets.clear()
      } else {
        lastRoundWin = 0L
      }
    } else if (roundId != bettingRoundId && phase == LuckyGamePhase.BETTING) {
      // Handle clock jump past RESULT gracefully: clear stale bets and sync to new live round
      if (bettingRoundId !in settledRoundIds && currentBets.isNotEmpty()) {
        val prevOutcome = LuckyJackpotEngine.outcomeForRound(bettingRoundId)
        val payout = LuckyJackpotEngine.calculatePayout(currentBets.toMap(), prevOutcome)
        settledRoundIds.add(bettingRoundId)
        playerWinsByRoundId[bettingRoundId] = payout
        if (payout > 0L) {
          todayWin += payout
          if (isLiveCoins) {
            onApplyCoinDelta?.invoke(payout)
          } else {
            localCoinsPreview += payout
          }
        }
      }
      currentBets.clear()
      lastRoundWin = 0L
      bettingRoundId = roundId
    }
  }

  // Safely refund unspun bets if the dialog is closed during active BETTING
  DisposableEffect(Unit) {
    onDispose {
      val liveNowSnapshot = LuckyJackpotEngine.liveSnapshotForTime(liveNowMs)
      if (liveNowSnapshot.phase == LuckyGamePhase.BETTING &&
        bettingRoundId == liveNowSnapshot.roundId &&
        currentBets.isNotEmpty() &&
        bettingRoundId !in settledRoundIds
      ) {
        val refund = currentBets.values.sum()
        if (refund > 0L) {
          if (isLiveCoins) {
            onApplyCoinDelta?.invoke(refund)
          } else {
            localCoinsPreview += refund
          }
          currentBets.clear()
        }
      }
    }
  }

  fun placeBet(fruit: LuckyFruit) {
    if (phase != LuckyGamePhase.BETTING) {
      onShowToast("स्पिन चल रहा है — अगले दौर में लगाएं।")
      return
    }
    if (displayedCoins < selectedChipAmount) {
      onShowToast("कॉइन कम हैं — बाएँ तीर (<<) से छोटे चिप चुनें।")
      return
    }
    if (bettingRoundId != roundId) {
      currentBets.clear()
      bettingRoundId = roundId
    }
    if (isLiveCoins) {
      onApplyCoinDelta?.invoke(-selectedChipAmount)
    } else {
      localCoinsPreview = (localCoinsPreview - selectedChipAmount).coerceAtLeast(0L)
    }
    currentBets[fruit] = (currentBets[fruit] ?: 0L) + selectedChipAmount
    userBetPoolBoost += (selectedChipAmount / 10L).coerceAtLeast(1L)
  }

  val lastOutcome: LuckySpinOutcome? = if (phase == LuckyGamePhase.RESULT) currentOutcome else null

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      dismissOnClickOutside = true,
    ),
  ) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.BottomCenter,
    ) {
      Box(
        modifier = Modifier
          .matchParentSize()
          .clickable(onClick = onDismiss),
      )
      Surface(
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = Color(0xFF3E1907),
        border = BorderStroke(1.6.dp, SwarGold.copy(alpha = 0.8f)),
        shadowElevation = 18.dp,
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 520.dp)
          .testTag("lucky_jackpot_game_sheet"),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              Brush.verticalGradient(
                listOf(
                  Color(0xFF42060A),
                  Color(0xFF5D130D),
                  Color(0xFF3E1907),
                  Color(0xFF2B1206),
                ),
              ),
            )
            .navigationBarsPadding()
            .padding(bottom = 10.dp),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            // Top bar: History (left), Title Banner (center), Help + Close (right)
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = Color(0xCC5A2A0A),
                border = BorderStroke(1.dp, SwarGold),
                modifier = Modifier.align(Alignment.TopStart),
              ) {
                IconButton(
                  onClick = {
                    showHistoryOverlay = !showHistoryOverlay
                    if (showHistoryOverlay) showHelpOverlay = false
                  },
                  modifier = Modifier.testTag("lucky_game_history_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = "इतिहास",
                    tint = Color(0xFFFFDF7A),
                  )
                }
              }

              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                  .align(Alignment.TopCenter)
                  .padding(top = 2.dp),
              ) {
                Text(
                  text = "🍓🍇🍒",
                  fontSize = 18.sp,
                )
                Text(
                  text = "Lucky Pro",
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    shadow = Shadow(color = Color.Black, offset = Offset(0f, 2f), blurRadius = 4f),
                  ),
                  color = Color(0xFFFFEB8A),
                )
                Text(
                  text = "JACKPOT",
                  style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 24.sp,
                    letterSpacing = 1.6.sp,
                    shadow = Shadow(color = Color(0xFF7D2500), offset = Offset(0f, 3f), blurRadius = 6f),
                  ),
                  color = Color(0xFFFFD147),
                )
              }

              Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color = Color(0xCC5A2A0A),
                  border = BorderStroke(1.dp, SwarGold),
                ) {
                  IconButton(
                    onClick = {
                      showHelpOverlay = !showHelpOverlay
                      if (showHelpOverlay) showHistoryOverlay = false
                    },
                    modifier = Modifier.testTag("lucky_game_help_button"),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                      contentDescription = "नियम",
                      tint = Color(0xFFFFDF7A),
                    )
                  }
                }
                Surface(
                  shape = CircleShape,
                  color = Color(0xCC5A2A0A),
                  border = BorderStroke(1.dp, SwarGold),
                ) {
                  IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("lucky_game_close_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Close,
                      contentDescription = "बंद करें",
                      tint = Color(0xFFFFDF7A),
                    )
                  }
                }
              }
            }

            // Jackpot Pool Red-Gold Plaque
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(18.dp))
                  .background(
                    Brush.horizontalGradient(
                      listOf(Color(0xFF9C120B), Color(0xFFD62218), Color(0xFF9C120B)),
                    ),
                  )
                  .border(2.dp, Color(0xFFFFD75E), RoundedCornerShape(18.dp))
                  .testTag("lucky_jackpot_pool_banner"),
              ) {
                Text(
                  text = LuckyJackpotEngine.formatCoinsComma(jackpotPool),
                  style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 24.sp,
                    letterSpacing = 1.sp,
                    shadow = Shadow(color = Color(0x99000000), offset = Offset(0f, 2f), blurRadius = 4f),
                  ),
                  color = Color(0xFFFFF0A6),
                  textAlign = TextAlign.Center,
                  modifier = Modifier.padding(vertical = 6.dp),
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Live rotating round badge ("आज का दौर N • ऑटो लाइव")
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color(0xCC2C0F06),
              border = BorderStroke(1.dp, SwarGold.copy(alpha = 0.55f)),
            ) {
              val phaseTag = when (phase) {
                LuckyGamePhase.BETTING -> "लाइव • दांव लगाएं"
                LuckyGamePhase.SPINNING -> "स्पिन हो रहा है..."
                LuckyGamePhase.RESULT -> "परिणाम अपडेट!"
              }
              val dotColor = when (phase) {
                LuckyGamePhase.BETTING -> Color(0xFF4ADE80)
                LuckyGamePhase.SPINNING -> Color(0xFFFFD147)
                LuckyGamePhase.RESULT -> Color(0xFF38BDF8)
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
                )
                Icon(
                  imageVector = Icons.Filled.Schedule,
                  contentDescription = null,
                  tint = Color(0xFFFFDF7A),
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = "आज का दौर $roundNumber • $phaseTag",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color(0xFFFFECC2),
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.testTag("lucky_round_label"),
                )
              }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Result announcement banner when a round finishes
            AnimatedVisibility(visible = phase == LuckyGamePhase.RESULT && lastOutcome != null) {
              val res = lastOutcome
              if (res != null) {
                val won = lastRoundWin > 0L
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = if (won) Color(0xE614532D) else Color(0xE63D1216),
                  border = BorderStroke(1.2.dp, if (won) Color(0xFF86EFAC) else SwarGold.copy(alpha = 0.6f)),
                  modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .testTag("lucky_round_result_banner"),
                ) {
                  Text(
                    text = buildString {
                      if (res.isLuckyBonus) append("✨ LUCKY 2×! ")
                      append("${res.winningFruit.emoji} ${res.winningFruit.hindiName} आया! ")
                      if (won) append("जीत: +${LuckyJackpotEngine.formatCoinsComma(lastRoundWin)} कॉइंस")
                      else append("अगले दौर में कोशिश करें")
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (won) Color(0xFFD1FAE5) else Color(0xFFFFE4C4),
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  )
                }
              }
            }

            // Main 4×3 Fruit Grid Frame with Gold Border
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = Color(0xFF280D05),
              border = BorderStroke(2.5.dp, Color(0xFFFFD35A)),
              shadowElevation = 10.dp,
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                // Row 1: Orange, Lemon, Grape, Cherry
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  listOf(LuckyFruit.ORANGE, LuckyFruit.LEMON, LuckyFruit.GRAPE, LuckyFruit.CHERRY).forEach { fruit ->
                    val ringIdx = LuckyJackpotEngine.ringIndexForFruit(fruit)
                    LuckyFruitTile(
                      fruit = fruit,
                      betAmount = currentBets[fruit] ?: 0L,
                      isHighlighted = highlightedRingIndex == ringIdx,
                      isWinner = phase == LuckyGamePhase.RESULT && lastOutcome?.winningFruit == fruit,
                      onClick = { placeBet(fruit) },
                      modifier = Modifier.weight(1f),
                    )
                  }
                }

                // Row 2: Lucky(Left) | Digital Countdown Timer | Lucky(Right)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  LuckyMysteryTile(
                    isHighlighted = highlightedRingIndex == 9,
                    modifier = Modifier.weight(1f),
                  )

                  // Center Digital Red LED Timer
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF470609),
                    border = BorderStroke(2.dp, Color(0xFFD93829)),
                    modifier = Modifier
                      .weight(2f)
                      .height(78.dp)
                      .testTag("lucky_countdown_box"),
                  ) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier
                        .fillMaxSize()
                        .background(
                          Brush.radialGradient(
                            listOf(Color(0xFF7D0D12), Color(0xFF330406)),
                          ),
                        ),
                    ) {
                      val centerText = when (phase) {
                        LuckyGamePhase.BETTING -> String.format(Locale.US, "%02d", secondsLeft)
                        LuckyGamePhase.SPINNING -> "SPIN"
                        LuckyGamePhase.RESULT -> lastOutcome?.winningFruit?.emoji ?: "🎉"
                      }
                      Text(
                        text = centerText,
                        style = MaterialTheme.typography.displaySmall.copy(
                          fontFamily = FontFamily.Monospace,
                          fontWeight = FontWeight.Black,
                          fontSize = if (phase == LuckyGamePhase.SPINNING) 24.sp else 36.sp,
                          letterSpacing = 3.sp,
                          shadow = Shadow(
                            color = Color(0xCCFFCA28),
                            offset = Offset(0f, 0f),
                            blurRadius = 10f,
                          ),
                        ),
                        color = Color(0xFFFFF08A),
                        maxLines = 1,
                      )
                    }
                  }

                  LuckyMysteryTile(
                    isHighlighted = highlightedRingIndex == 4,
                    modifier = Modifier.weight(1f),
                  )
                }

                // Row 3: Apple, Watermelon, Mango, Strawberry
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  listOf(LuckyFruit.APPLE, LuckyFruit.WATERMELON, LuckyFruit.MANGO, LuckyFruit.STRAWBERRY).forEach { fruit ->
                    val ringIdx = LuckyJackpotEngine.ringIndexForFruit(fruit)
                    LuckyFruitTile(
                      fruit = fruit,
                      betAmount = currentBets[fruit] ?: 0L,
                      isHighlighted = highlightedRingIndex == ringIdx,
                      isWinner = phase == LuckyGamePhase.RESULT && lastOutcome?.winningFruit == fruit,
                      onClick = { placeBet(fruit) },
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4 Tactile 3D Arcade Chip Buttons with << / >> page toggles
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              IconButton(
                onClick = { chipPageIndex = 0 },
                modifier = Modifier.testTag("lucky_chip_prev_page"),
              ) {
                Icon(
                  imageVector = Icons.Filled.DoubleArrow,
                  contentDescription = "छोटे चिप",
                  tint = if (chipPageIndex == 0) Color(0xFF8D755B) else Color(0xFFFFD147),
                  modifier = Modifier.rotate(180f),
                )
              }

              activeChips.forEach { chip ->
                val isSelected = selectedChipAmount == chip.amount
                ArcadeChipButton(
                  chip = chip,
                  isSelected = isSelected,
                  onClick = { selectedChipAmount = chip.amount },
                  modifier = Modifier.weight(1f),
                )
              }

              IconButton(
                onClick = { chipPageIndex = 1 },
                modifier = Modifier.testTag("lucky_chip_next_page"),
              ) {
                Icon(
                  imageVector = Icons.Filled.DoubleArrow,
                  contentDescription = "बड़े चिप",
                  tint = if (chipPageIndex == 1) Color(0xFF8D755B) else Color(0xFFFFD147),
                )
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Footer Balance & Today's Win Cards
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xCC4B2A10),
                border = BorderStroke(1.dp, Color(0xFFD5A14B).copy(alpha = 0.7f)),
                modifier = Modifier
                  .weight(1f)
                  .testTag("lucky_balance_card"),
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                ) {
                  Text(
                    text = "कॉइन बैलेंस",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFE5B8),
                  )
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.MonetizationOn,
                      contentDescription = null,
                      tint = SwarGold,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = LuckyJackpotEngine.formatCoinsComma(displayedCoins),
                      style = MaterialTheme.typography.titleSmall,
                      color = Color(0xFFFFF3C4),
                      fontWeight = FontWeight.Black,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }

              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xCC4B2A10),
                border = BorderStroke(1.dp, Color(0xFFD5A14B).copy(alpha = 0.7f)),
                modifier = Modifier
                  .weight(1f)
                  .testTag("lucky_today_win_card"),
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                ) {
                  Text(
                    text = "आज की जीत",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFE5B8),
                  )
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.MonetizationOn,
                      contentDescription = null,
                      tint = SwarGold,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = LuckyJackpotEngine.formatCoinsComma(todayWin),
                      style = MaterialTheme.typography.titleSmall,
                      color = Color(0xFFFFF3C4),
                      fontWeight = FontWeight.Black,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Recent Results Strip ("परिणाम:")
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xB31B0A04))
                .padding(horizontal = 14.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "परिणाम:",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFFFE2B3),
                fontWeight = FontWeight.Bold,
              )
              Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                recentHistory.take(8).forEachIndexed { index, record ->
                  Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = record.fruit.emoji, fontSize = 18.sp)
                    if (index == 0) {
                      Surface(
                        color = Color(0xFFFF9800),
                        shape = RoundedCornerShape(4.dp),
                      ) {
                        Text(
                          text = "new",
                          style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                          color = Color.White,
                          fontWeight = FontWeight.Bold,
                          modifier = Modifier.padding(horizontal = 3.dp),
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          // Optional Help overlay
          AnimatedVisibility(
            visible = showHelpOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
          ) {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = Color(0xF5261006),
              border = BorderStroke(1.5.dp, SwarGold),
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "कैसे खेलें (Lucky Pro)",
                    style = MaterialTheme.typography.titleMedium,
                    color = SwarGold,
                    fontWeight = FontWeight.Bold,
                  )
                  IconButton(onClick = { showHelpOverlay = false }) {
                    Icon(Icons.Filled.Close, contentDescription = "बंद करें", tint = Color.White)
                  }
                }
                Text(
                  text = "• नीचे से चिप राशि चुनें (1K–50K के लिए << या 100K–1M के लिए >>)।\n" +
                    "• 9 सेकंड के अंदर किसी भी फल पर टैप करके अपने कॉइंस लगाएं।\n" +
                    "• संतरा/नींबू/अंगूर/चेरी = 5×, सेब = 10×, तरबूज = 15×, आम = 25×, स्ट्रॉबेरी = 45×!\n" +
                    "• अगर 'Lucky' पर रुकता है तो आपकी जीत दोगुनी (2×) हो जाती है।",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFFFFECC2),
                )
              }
            }
          }

          // Optional History overlay
          AnimatedVisibility(
            visible = showHistoryOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
          ) {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = Color(0xF5261006),
              border = BorderStroke(1.5.dp, SwarGold),
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "पिछले दौर का इतिहास",
                    style = MaterialTheme.typography.titleMedium,
                    color = SwarGold,
                    fontWeight = FontWeight.Bold,
                  )
                  IconButton(onClick = { showHistoryOverlay = false }) {
                    Icon(Icons.Filled.Close, contentDescription = "बंद करें", tint = Color.White)
                  }
                }
                recentHistory.take(8).forEach { rec ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "दौर #${rec.roundNumber}  ${rec.fruit.emoji} ${rec.fruit.hindiName}" +
                        if (rec.isLuckyBonus) " (Lucky 2×)" else "",
                      style = MaterialTheme.typography.bodySmall,
                      color = Color(0xFFFFECC2),
                    )
                    Text(
                      text = if (rec.wonCoins > 0L) "+${LuckyJackpotEngine.formatCoinsComma(rec.wonCoins)}" else "—",
                      style = MaterialTheme.typography.labelSmall,
                      color = if (rec.wonCoins > 0L) Color(0xFF86EFAC) else Color(0xFFB39B84),
                      fontWeight = FontWeight.Bold,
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
private fun LuckyFruitTile(
  fruit: LuckyFruit,
  betAmount: Long,
  isHighlighted: Boolean,
  isWinner: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val borderColor = when {
    isWinner -> Color(0xFF86EFAC)
    isHighlighted -> Color(0xFFFFEB3B)
    betAmount > 0L -> SwarGold
    else -> Color(0xFF5D3418)
  }
  val bgColor = when {
    isWinner -> Color(0xFF1F4E2D)
    isHighlighted -> Color(0xFF6B3E07)
    betAmount > 0L -> Color(0xFF47210D)
    else -> Color(0xFF33140A)
  }

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = bgColor,
    border = BorderStroke(if (isHighlighted || isWinner || betAmount > 0L) 2.dp else 1.dp, borderColor),
    modifier = modifier
      .minimumInteractiveComponentSize()
      .height(84.dp)
      .testTag("lucky_fruit_tile_${fruit.id}"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(4.dp),
    ) {
      if (betAmount > 0L) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = Color(0xE60B2A47),
          border = BorderStroke(0.8.dp, SwarCyan),
          modifier = Modifier
            .align(Alignment.TopCenter)
            .testTag("lucky_fruit_bet_badge_${fruit.id}"),
        ) {
          Text(
            text = LuckyJackpotEngine.formatChipShort(betAmount),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = Color(0xFFFFE57F),
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
          )
        }
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
          .align(Alignment.Center)
          .padding(top = if (betAmount > 0L) 10.dp else 0.dp),
      ) {
        Text(
          text = fruit.emoji,
          fontSize = 28.sp,
        )
        Text(
          text = "${fruit.multiplier} बार",
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
          ),
          color = if (isHighlighted || isWinner) Color.White else Color(0xFFFFDFB0),
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun LuckyMysteryTile(
  isHighlighted: Boolean,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .height(78.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(
        Brush.linearGradient(
          listOf(Color(0xFF005B96), Color(0xFF4A148C), Color(0xFF00838F)),
        ),
      )
      .border(
        width = if (isHighlighted) 2.2.dp else 1.2.dp,
        color = if (isHighlighted) Color(0xFFFFEB3B) else SwarCyan,
        shape = RoundedCornerShape(12.dp),
      ),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.fillMaxSize(),
    ) {
      Icon(
        imageVector = Icons.Filled.AutoAwesome,
        contentDescription = "Lucky बोनस",
        tint = if (isHighlighted) Color(0xFFFFEB3B) else Color(0xFFFFDF7A),
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = "Lucky",
        style = MaterialTheme.typography.titleSmall.copy(
          fontFamily = FontFamily.Serif,
          fontWeight = FontWeight.Black,
          fontSize = 14.sp,
        ),
        color = Color(0xFFFFF199),
      )
    }
  }
}

@Composable
private fun ArcadeChipButton(
  chip: LuckyChipOption,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clickable(onClick = onClick)
      .testTag("lucky_chip_${chip.label}"),
  ) {
    Surface(
      shape = RoundedCornerShape(10.dp),
      color = if (isSelected) Color(0xFF4A3AFF) else Color(0xCC4B2A10),
      border = BorderStroke(1.dp, if (isSelected) Color(0xFFC7C2FF) else SwarGold.copy(alpha = 0.7f)),
    ) {
      Text(
        text = chip.label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
        color = if (isSelected) Color.White else Color(0xFFFFE599),
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }
    Spacer(modifier = Modifier.height(4.dp))
    // 3D Arcade push-button cylinder look matching screenshot
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(width = 56.dp, height = 34.dp),
    ) {
      // Base rim
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF8C5A00),
        border = BorderStroke(1.dp, Color(0xFFFFDF7A)),
        modifier = Modifier
          .fillMaxSize()
          .padding(top = 6.dp),
      ) {}
      // Button cap (electric blue/purple when selected, gold otherwise)
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, if (isSelected) Color(0xFFE0DBFF) else Color(0xFFFFF3B0)),
        modifier = Modifier
          .size(width = 48.dp, height = 24.dp)
          .align(Alignment.TopCenter)
          .clip(RoundedCornerShape(18.dp))
          .background(
            Brush.verticalGradient(
              if (isSelected) {
                listOf(Color(0xFF9E8CFF), Color(0xFF4F38E8))
              } else {
                listOf(Color(0xFFFFF0A0), Color(0xFFE5A41F))
              },
            ),
          ),
      ) {}
    }
  }
}
