package com.example.data.model

import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SvipTierSpec(
  val level: Int,
  val titleHindi: String,
  val requiredInrMonthly: Long,
  val rewardCoins: Long,
  val rewardCoinsLabel: String,
  val shieldPrimary: Color,
  val shieldSecondary: Color,
  val rimColor: Color,
  val wingGlow: Color,
)

data class SvipPerkSpec(
  val id: String,
  val titleHindi: String,
  val descriptionHindi: String,
  val requiredSvipLevel: Int,
  val shortBadgeForTier: (Int) -> String = { "" },
)

data class SvipCycleTransition(
  val svipLevel: Long,
  val cycleRechargeInr: Long,
  val cycleStartMs: Long,
  val cycleEndMs: Long,
  val totalRechargeInr: Long,
  val wasChanged: Boolean = false,
  val upgradedFromLevel: Long = svipLevel,
  val upgradedToLevel: Long = svipLevel,
  val demotedFromLevel: Long = svipLevel,
  val demotedToLevel: Long = svipLevel,
  val removedSvip1: Boolean = false,
)

data class SvipAccountStatus(
  val activeLevel: Int,
  val cycleRechargeInr: Long,
  val cycleStartMs: Long,
  val cycleEndMs: Long,
  val totalRechargeInr: Long,
  val daysRemaining: Int,
  val hoursRemaining: Int,
  val nextTierLevel: Int?,
  val nextUpgradeTargetInr: Long,
  val upgradeRemainingInr: Long,
  val upgradeProgress: Float,
  val keepTargetInr: Long,
  val isKeepTargetMet: Boolean,
  val keepRemainingInr: Long,
  val keepProgress: Float,
  val isRewardClaimable: Boolean,
  val claimableRewardCoins: Long,
  val claimableRewardLabel: String,
)

object SvipSystem {
  const val MAX_SVIP_LEVEL: Int = 5
  const val VALIDITY_DAYS: Int = 30
  const val DAY_MS: Long = 24L * 60L * 60L * 1000L
  const val VALIDITY_MS: Long = VALIDITY_DAYS.toLong() * DAY_MS

  val tiers: List<SvipTierSpec> = listOf(
    SvipTierSpec(
      level = 1,
      titleHindi = "SVIP 1",
      requiredInrMonthly = 5_000L,
      rewardCoins = 280_000L,
      rewardCoinsLabel = "280K",
      shieldPrimary = Color(0xFF4EEAC9),
      shieldSecondary = Color(0xFF0A8A7B),
      rimColor = Color(0xFFFFD86B),
      wingGlow = Color(0xFF3BF5D0),
    ),
    SvipTierSpec(
      level = 2,
      titleHindi = "SVIP 2",
      requiredInrMonthly = 10_000L,
      rewardCoins = 560_000L,
      rewardCoinsLabel = "560K",
      shieldPrimary = Color(0xFF42B8FF),
      shieldSecondary = Color(0xFF0F44B8),
      rimColor = Color(0xFFFFE082),
      wingGlow = Color(0xFF3CC2FF),
    ),
    SvipTierSpec(
      level = 3,
      titleHindi = "SVIP 3",
      requiredInrMonthly = 20_000L,
      rewardCoins = 1_200_000L,
      rewardCoinsLabel = "1.2M",
      shieldPrimary = Color(0xFFB374FF),
      shieldSecondary = Color(0xFF5314B5),
      rimColor = Color(0xFFFFD54F),
      wingGlow = Color(0xFFC58AFF),
    ),
    SvipTierSpec(
      level = 4,
      titleHindi = "SVIP 4",
      requiredInrMonthly = 50_000L,
      rewardCoins = 3_200_000L,
      rewardCoinsLabel = "3.2M",
      shieldPrimary = Color(0xFFFF5C8D),
      shieldSecondary = Color(0xFF9C0A38),
      rimColor = Color(0xFFFFE066),
      wingGlow = Color(0xFFFF6D9D),
    ),
    SvipTierSpec(
      level = 5,
      titleHindi = "SVIP 5",
      requiredInrMonthly = 100_000L,
      rewardCoins = 7_000_000L,
      rewardCoinsLabel = "7M",
      shieldPrimary = Color(0xFFFFDF6A),
      shieldSecondary = Color(0xFFC77800),
      rimColor = Color(0xFFFFF5C0),
      wingGlow = Color(0xFFFFD54F),
    ),
  )

  val perks: List<SvipPerkSpec> = listOf(
    SvipPerkSpec(
      id = "wealth_hierarchy",
      titleHindi = "धन पदानुक्रम",
      descriptionHindi = "प्रोफ़ाइल, चैट और रूम कार्ड पर विशिष्ट SVIP शील्ड बैज दिखाई देता है।",
      requiredSvipLevel = 1,
    ),
    SvipPerkSpec(
      id = "gold_coin_reward",
      titleHindi = "कॉइन इनाम",
      descriptionHindi = "SVIP खुलने पर कंपनी की ओर से निर्धारित कॉइन इनाम प्राप्त करें।",
      requiredSvipLevel = 1,
      shortBadgeForTier = { tier -> tierForLevel(tier.coerceIn(1, MAX_SVIP_LEVEL)).rewardCoinsLabel },
    ),
    SvipPerkSpec(
      id = "chat_bubble",
      titleHindi = "चैट बबल",
      descriptionHindi = "वॉइस रूम चैट में चमकदार प्रीमियम SVIP चैट बबल स्टाइल अनलॉक होता है।",
      requiredSvipLevel = 1,
    ),
    SvipPerkSpec(
      id = "dynamic_mic",
      titleHindi = "गतिशील माइक",
      descriptionHindi = "सीट पर बोलने के दौरान एनिमेटेड गोल्ड-नियरॉन माइक आभा रिंग चमकती है।",
      requiredSvipLevel = 2,
    ),
    SvipPerkSpec(
      id = "svip_emotions",
      titleHindi = "SVIP भावनाएँ",
      descriptionHindi = "वॉइस रूम इमोजी पैनल में खास SVIP एनिमेटेड भावनाएँ अनलॉक होती हैं।",
      requiredSvipLevel = 3,
    ),
    SvipPerkSpec(
      id = "list_topping",
      titleHindi = "सूची टॉपिंग",
      descriptionHindi = "रूम के लाइव सदस्यों और लिसनर सूची में आपका नाम सबसे ऊपर चमकता है।",
      requiredSvipLevel = 3,
    ),
    SvipPerkSpec(
      id = "gift_float_screen",
      titleHindi = "उपहार फ्लोट स्क्रीन",
      descriptionHindi = "गिफ्ट भेजने पर रॉयल SVIP फ्लोटिंग अनाउंसमेंट बैज दिखता है।",
      requiredSvipLevel = 4,
    ),
    SvipPerkSpec(
      id = "custom_frame",
      titleHindi = "अनुकूलित फ्रेम",
      descriptionHindi = "प्रोफ़ाइल और सीट DP के चारों ओर शाही SVIP क्राउन-गोल्ड फ्रेम लगता है।",
      requiredSvipLevel = 4,
    ),
    SvipPerkSpec(
      id = "server_wide_gift_news",
      titleHindi = "सर्वर-व्यापी उपहार समाचार",
      descriptionHindi = "सभी लाइव रूम्स में सर्वोच्च सम्राट SVIP 5 गोल्डन गिफ्ट समाचार पट्टी चलती है।",
      requiredSvipLevel = 5,
    ),
  )

  fun tierForLevel(level: Int): SvipTierSpec {
    val safe = level.coerceIn(1, MAX_SVIP_LEVEL)
    return tiers[safe - 1]
  }

  fun requiredInrForLevel(level: Int): Long {
    if (level <= 0) return 0L
    return tierForLevel(level).requiredInrMonthly
  }

  fun rewardCoinsForLevel(level: Int): Long {
    if (level <= 0) return 0L
    return tierForLevel(level).rewardCoins
  }

  fun effectiveRewardCoins(
    level: Int,
    svipConfigs: Map<Int, SvipTierConfig> = emptyMap(),
  ): Long {
    if (level <= 0) return 0L
    val configured = svipConfigs[level]?.rewardCoins ?: 0L
    return if (configured > 0L) configured else rewardCoinsForLevel(level)
  }

  fun formatCompactCoins(coins: Long): String {
    val safe = coins.coerceAtLeast(0L)
    return when {
      safe >= 1_000_000L && safe % 1_000_000L == 0L -> "${safe / 1_000_000L}M"
      safe >= 1_000_000L -> {
        val text = String.format(Locale.US, "%.1f", safe / 1_000_000.0).removeSuffix(".0")
        "${text}M"
      }
      safe >= 1_000L && safe % 1_000L == 0L -> "${safe / 1_000L}K"
      else -> SwarUserIdentity.formatIndianNumber(safe)
    }
  }

  fun effectiveRewardLabel(
    level: Int,
    svipConfigs: Map<Int, SvipTierConfig> = emptyMap(),
  ): String {
    val coins = effectiveRewardCoins(level, svipConfigs)
    return if (coins > 0L) formatCompactCoins(coins) else "0"
  }

  fun formatInr(amount: Long): String {
    return "₹${SwarUserIdentity.formatIndianNumber(amount.coerceAtLeast(0L))}"
  }

  fun formatExpiryDate(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(epochMs))
  }

  /**
   * Settles expired 30-day SVIP cycles according to the Rakhen & Star Neeche rules:
   * - If cycleEndMs has passed while activeLevel > 0:
   *   - Rakhen: if cycleRechargeInr >= requiredInr(activeLevel), keep same level for another 30d & reset progress to 0.
   *   - Star Neeche: otherwise demote 1 level (or remove SVIP 1 -> level 0).
   * - If multiple 30-day cycles elapsed while offline, settle sequentially.
   * - If level == 0 and expired, reset cycleRechargeInr to 0.
   */
  fun settleExpiredCycles(
    currentLevel: Long,
    cycleRechargeInr: Long,
    cycleStartMs: Long,
    cycleEndMs: Long,
    totalRechargeInr: Long,
    nowMs: Long = System.currentTimeMillis(),
  ): SvipCycleTransition {
    var level = currentLevel.coerceIn(0L, MAX_SVIP_LEVEL.toLong())
    var cycleInr = cycleRechargeInr.coerceAtLeast(0L)
    var startMs = cycleStartMs.coerceAtLeast(0L)
    var endMs = cycleEndMs.coerceAtLeast(0L)
    val totalInr = totalRechargeInr.coerceAtLeast(0L)
    val initialLevel = level
    var changed = false

    // Normalize missing cycleEnd if somehow active without expiry timestamp
    if (level > 0L && endMs <= 0L) {
      startMs = if (startMs > 0L) startMs else nowMs
      endMs = startMs + VALIDITY_MS
      changed = true
    }

    if (endMs in 1L..nowMs) {
      if (level == 0L) {
        if (cycleInr > 0L) {
          cycleInr = 0L
          changed = true
        }
        startMs = 0L
        endMs = 0L
      } else {
        var safetyIterations = 0
        while (endMs in 1L..nowMs && level > 0L && safetyIterations < 24) {
          safetyIterations++
          changed = true
          val keepTarget = requiredInrForLevel(level.toInt())
          if (cycleInr >= keepTarget) {
            // Rakhen: met current tier target -> keep level, renew 30 days, reset progress
            cycleInr = 0L
            startMs = endMs
            endMs += VALIDITY_MS
          } else {
            // Star Neeche: failed to meet target -> drop 1 level (or remove SVIP 1)
            level -= 1L
            cycleInr = 0L
            if (level > 0L) {
              startMs = endMs
              endMs += VALIDITY_MS
            } else {
              startMs = 0L
              endMs = 0L
            }
          }
        }
        if (safetyIterations >= 24 && endMs <= nowMs) {
          level = 0L
          cycleInr = 0L
          startMs = 0L
          endMs = 0L
          changed = true
        }
      }
    }

    return SvipCycleTransition(
      svipLevel = level,
      cycleRechargeInr = cycleInr,
      cycleStartMs = startMs,
      cycleEndMs = endMs,
      totalRechargeInr = totalInr,
      wasChanged = changed,
      upgradedFromLevel = initialLevel,
      upgradedToLevel = level,
      demotedFromLevel = initialLevel,
      demotedToLevel = level,
      removedSvip1 = initialLevel == 1L && level == 0L,
    )
  }

  /**
   * Applies a verified INR recharge onto the user's SVIP state:
   * 1. Settles any expired 30-day cycle first.
   * 2. Adds addedInr to both cycleRechargeInr and totalRechargeInr.
   * 3. Whenever cycleRechargeInr reaches the next tier target (within 30 days),
   *    immediately upgrades, resets the 30-day validity from nowMs, and resets cycle progress.
   */
  fun applyInrRecharge(
    currentLevel: Long,
    cycleRechargeInr: Long,
    cycleStartMs: Long,
    cycleEndMs: Long,
    totalRechargeInr: Long,
    addedInr: Long,
    nowMs: Long = System.currentTimeMillis(),
  ): SvipCycleTransition {
    val settled = settleExpiredCycles(
      currentLevel = currentLevel,
      cycleRechargeInr = cycleRechargeInr,
      cycleStartMs = cycleStartMs,
      cycleEndMs = cycleEndMs,
      totalRechargeInr = totalRechargeInr,
      nowMs = nowMs,
    )
    if (addedInr <= 0L) return settled

    var level = settled.svipLevel
    var cycleInr = settled.cycleRechargeInr + addedInr
    var startMs = if (settled.cycleStartMs > 0L) settled.cycleStartMs else nowMs
    var endMs = if (settled.cycleEndMs > 0L) settled.cycleEndMs else (nowMs + VALIDITY_MS)
    val nextTotal = settled.totalRechargeInr + addedInr
    val preUpgradeLevel = level

    while (level < MAX_SVIP_LEVEL.toLong()) {
      val nextTarget = requiredInrForLevel((level + 1L).toInt())
      if (cycleInr >= nextTarget) {
        level += 1L
        cycleInr = (cycleInr - nextTarget).coerceAtLeast(0L)
        startMs = nowMs
        endMs = nowMs + VALIDITY_MS
      } else {
        break
      }
    }

    return SvipCycleTransition(
      svipLevel = level,
      cycleRechargeInr = cycleInr,
      cycleStartMs = startMs,
      cycleEndMs = endMs,
      totalRechargeInr = nextTotal,
      wasChanged = true,
      upgradedFromLevel = preUpgradeLevel,
      upgradedToLevel = level,
      demotedFromLevel = currentLevel,
      demotedToLevel = level,
      removedSvip1 = currentLevel == 1L && level == 0L,
    )
  }

  fun statusForProfile(
    profile: UserProfile?,
    nowMs: Long = System.currentTimeMillis(),
    svipConfigs: Map<Int, SvipTierConfig> = emptyMap(),
  ): SvipAccountStatus {
    val settled = settleExpiredCycles(
      currentLevel = profile?.svipLevel ?: 0L,
      cycleRechargeInr = profile?.svipCycleRechargeInr ?: 0L,
      cycleStartMs = profile?.svipCycleStartMs ?: 0L,
      cycleEndMs = profile?.svipCycleEndMs ?: 0L,
      totalRechargeInr = profile?.svipTotalRechargeInr ?: 0L,
      nowMs = nowMs,
    )
    val active = settled.svipLevel.toInt().coerceIn(0, MAX_SVIP_LEVEL)
    val remainingMs = if (settled.cycleEndMs > nowMs) (settled.cycleEndMs - nowMs) else 0L
    val daysRem = if (active > 0 || settled.cycleRechargeInr > 0L) {
      (remainingMs / DAY_MS).toInt().coerceIn(0, VALIDITY_DAYS)
    } else {
      0
    }
    val hoursRem = if (active > 0 || settled.cycleRechargeInr > 0L) {
      ((remainingMs % DAY_MS) / (60L * 60L * 1000L)).toInt().coerceIn(0, 23)
    } else {
      0
    }

    val nextLevel = if (active < MAX_SVIP_LEVEL) active + 1 else null
    val nextTarget = nextLevel?.let { requiredInrForLevel(it) } ?: requiredInrForLevel(MAX_SVIP_LEVEL)
    val upgradeRemaining = if (nextLevel != null) {
      (nextTarget - settled.cycleRechargeInr).coerceAtLeast(0L)
    } else {
      0L
    }
    val upgradeProg = if (nextTarget > 0L) {
      (settled.cycleRechargeInr.toFloat() / nextTarget.toFloat()).coerceIn(0f, 1f)
    } else {
      1f
    }

    val keepTarget = if (active > 0) requiredInrForLevel(active) else requiredInrForLevel(1)
    val isKeepMet = active > 0 && settled.cycleRechargeInr >= keepTarget
    val keepRemaining = if (active > 0) (keepTarget - settled.cycleRechargeInr).coerceAtLeast(0L) else 0L
    val keepProg = if (active > 0 && keepTarget > 0L) {
      (settled.cycleRechargeInr.toFloat() / keepTarget.toFloat()).coerceIn(0f, 1f)
    } else {
      0f
    }

    val alreadyClaimedThisCycle = profile != null &&
      active > 0 &&
      profile.svipClaimedRewardLevel.toInt() == active &&
      profile.svipClaimedRewardCycleMs == settled.cycleStartMs &&
      settled.cycleStartMs > 0L

    val effectiveCoins = if (active > 0) effectiveRewardCoins(active, svipConfigs) else 0L
    val claimableCoins = if (active > 0 && !alreadyClaimedThisCycle) effectiveCoins else 0L
    val claimableLabel = if (active > 0) formatCompactCoins(effectiveCoins) else effectiveRewardLabel(1, svipConfigs)

    return SvipAccountStatus(
      activeLevel = active,
      cycleRechargeInr = settled.cycleRechargeInr,
      cycleStartMs = settled.cycleStartMs,
      cycleEndMs = settled.cycleEndMs,
      totalRechargeInr = settled.totalRechargeInr,
      daysRemaining = daysRem,
      hoursRemaining = hoursRem,
      nextTierLevel = nextLevel,
      nextUpgradeTargetInr = nextTarget,
      upgradeRemainingInr = upgradeRemaining,
      upgradeProgress = upgradeProg,
      keepTargetInr = keepTarget,
      isKeepTargetMet = isKeepMet,
      keepRemainingInr = keepRemaining,
      keepProgress = keepProg,
      isRewardClaimable = active > 0 && !alreadyClaimedThisCycle && claimableCoins > 0L,
      claimableRewardCoins = claimableCoins,
      claimableRewardLabel = claimableLabel,
    )
  }
}
