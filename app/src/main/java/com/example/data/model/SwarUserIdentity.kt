package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.SwarCoral
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarGold
import com.example.ui.theme.SwarMint
import com.example.ui.theme.SwarViolet
import java.security.MessageDigest

data class UserLevelInfo(
  val level: Int,
  val title: String,
  val progress: Float,
  val badgeColor: Color,
  val nextLevelRemainingCoins: Long,
  val currentHp: Long = 0L,
  val currentLevelFloorHp: Long = 0L,
  val nextLevelTargetHp: Long = 0L,
  val intoLevelHp: Long = 0L,
  val levelSpanHp: Long = 1L,
)

data class CpLevelInfo(
  val level: Int,
  val title: String,
  val progress: Float,
  val xpIntoLevel: Long,
  val xpForNextLevel: Long,
  val remainingXp: Long,
  val ageDays: Long,
  val ageLabel: String,
  val auraTier: Int,
  val auraLabel: String,
  val primaryColor: Color,
  val secondaryColor: Color,
)

data class CpLevelTierSpec(
  val cpLevel: Int,
  val badgeLabel: String,
  val titleHindi: String,
  val requiredXp: Long,
  val primaryColor: Color,
  val secondaryColor: Color,
  val glowColor: Color,
  val defaultCollisionStyle: String,
)

data class LevelTierSpec(
  val badgeLevel: Int,
  val minLevel: Int,
  val maxLevel: Int,
  val badgeLabel: String,
  val rangeLabel: String,
  val titleHindi: String,
  val capsuleTopColor: Color,
  val capsuleBottomColor: Color,
  val rimColor: Color,
  val wingHighlightColor: Color,
  val wingShadowColor: Color,
  val gemColor: Color,
  val textColor: Color,
  val glowColor: Color,
)

data class LevelRoadmapMilestone(
  val level: Int,
  val totalHp: Long,
  val deltaFromPrevious: Long,
  val isHalfwayZoneAfter: Boolean = false,
)

data class RocketTierSpec(
  val level: Int,
  val titleHindi: String,
  val targetCoins: Long,
  val rewardHp: Long,
  val rewardCoins: Long,
  val primaryColor: Color,
  val flameColor: Color,
  val glowColor: Color,
)

data class RocketWinnerShare(
  val rank: Int,
  val uid: String,
  val displayName: String,
  val avatarUrl: String,
  val contributedCoins: Long,
  val rewardCoins: Long,
  val rewardHp: Long,
)

data class RocketContributorUi(
  val rank: Int,
  val uid: String,
  val displayName: String,
  val avatarUrl: String,
  val contributedCoins: Long,
  val isTop3Partner: Boolean,
  val projectedRewardCoins: Long,
  val projectedRewardHp: Long,
)

data class RocketPodiumTierShare(
  val rank: Int,
  val rewardHp: Long,
  val rewardCoins: Long,
)

data class GiftProgressionDelta(
  val cpXpDelta: Long,
  val senderIdHpDelta: Long,
)

data class ResolvedTypingAppearance(
  val bannerUrl: String,
  val senderLevel: Int,
  val svipLevel: Int,
  val cpLevel: Int,
  val rankTitle: String,
)

enum class EntryPattiCategory {
  LEVEL,
  CP,
  SVIP,
}

data class ResolvedEntryAppearance(
  val category: EntryPattiCategory,
  val displayLevel: Int,
  val userBaseLevel: Int,
  val svipLevel: Int,
  val cpLevel: Int,
  val partnerName: String = "",
  val titleHindi: String = "",
  val subtitleHindi: String = "",
  val badgeLabel: String = "",
)

object SwarUserIdentity {

  const val MAX_LEVEL_120_HP: Long = 4_778_163L
  const val HALFWAY_HP_X2: Long = 4_778_163L // 2,389,081.5 HP at ~LV.85

  val levelThresholds: LongArray = LongArray(121).apply {
    this[1] = 0L
    var acc = 0L
    for (lvl in 1 until 120) {
      val stepCost = when {
        lvl in 1..9 -> 829L + (lvl - 1).toLong() * 658L
        lvl in 10..19 -> 7_080L + (lvl - 10).toLong() * 658L
        lvl in 20..25 -> 17_686L + (lvl - 20).toLong() * 658L
        lvl in 26..29 -> 17_445L + (lvl - 26).toLong() * 658L
        else -> 20_240L + (lvl - 30).toLong() * 658L
      }
      acc += stepCost
      this[lvl + 1] = acc
    }
  }

  val levelRoadmapMilestones: List<LevelRoadmapMilestone> by lazy {
    val milestoneLevels = listOf(1, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 110, 120)
    milestoneLevels.mapIndexed { idx, lvl ->
      val total = requiredHpForLevel(lvl)
      val prev = if (idx == 0) 0L else requiredHpForLevel(milestoneLevels[idx - 1])
      LevelRoadmapMilestone(
        level = lvl,
        totalHp = total,
        deltaFromPrevious = (total - prev).coerceAtLeast(0L),
        isHalfwayZoneAfter = lvl == 80,
      )
    }
  }

  fun requiredHpForLevel(level: Int): Long {
    return levelThresholds[level.coerceIn(1, 120)]
  }

  /**
   * Extends the main LV.1..120 progression seamlessly beyond LV.120 using the exact same
   * linear per-level slope (+658/level) so 10-level CP tiers scale consistently through CP Lv.20.
   */
  fun extendedMainHpForLevel(level: Int): Long {
    val safe = level.coerceAtLeast(1)
    if (safe <= 120) return levelThresholds[safe]
    var acc = levelThresholds[120]
    for (lvl in 120 until safe) {
      val stepCost = 20_240L + (lvl - 30).toLong() * 658L
      acc += stepCost
    }
    return acc
  }

  fun formatIndianNumber(value: Long): String {
    val negative = value < 0L
    val raw = kotlin.math.abs(value).toString()
    if (raw.length <= 3) return if (negative) "-$raw" else raw
    val lastThree = raw.takeLast(3)
    val rest = raw.dropLast(3)
    val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
    return (if (negative) "-" else "") + "$groupedRest,$lastThree"
  }

  fun formatHalfHp(value: Long): String {
    val absVal = kotlin.math.abs(value)
    val whole = absVal / 2L
    val suffix = if (absVal % 2L != 0L) ".5" else ""
    return (if (value < 0L) "-" else "") + formatIndianNumber(whole) + suffix
  }

  val levelTiers: List<LevelTierSpec> = listOf(
    LevelTierSpec(
      badgeLevel = 1,
      minLevel = 1,
      maxLevel = 9,
      badgeLabel = "LV.1",
      rangeLabel = "LV.1~LV.9",
      titleHindi = "नया स्वर",
      capsuleTopColor = Color(0xFF7CA4DE),
      capsuleBottomColor = Color(0xFF39568C),
      rimColor = Color(0xFFE3ECFA),
      wingHighlightColor = Color(0xFFF5F8FF),
      wingShadowColor = Color(0xFF8392AC),
      gemColor = Color(0xFFB3E5FC),
      textColor = Color(0xFFF7FAFF),
      glowColor = Color(0xFF6B9BE8),
    ),
    LevelTierSpec(
      badgeLevel = 10,
      minLevel = 10,
      maxLevel = 19,
      badgeLabel = "LV.10",
      rangeLabel = "LV.10~LV.19",
      titleHindi = "सिल्वर स्टार",
      capsuleTopColor = Color(0xFF2FE6A3),
      capsuleBottomColor = Color(0xFF068663),
      rimColor = Color(0xFFFFD54F),
      wingHighlightColor = Color(0xFFFFF59D),
      wingShadowColor = Color(0xFF2CA874),
      gemColor = Color(0xFFFFEE58),
      textColor = Color(0xFFFFFDE7),
      glowColor = Color(0xFF1ED99A),
    ),
    LevelTierSpec(
      badgeLevel = 20,
      minLevel = 20,
      maxLevel = 29,
      badgeLabel = "LV.20",
      rangeLabel = "LV.20~LV.29",
      titleHindi = "गोल्डन वॉइस",
      capsuleTopColor = Color(0xFFFFBE3B),
      capsuleBottomColor = Color(0xFFC86900),
      rimColor = Color(0xFFFFE57F),
      wingHighlightColor = Color(0xFFFFF59D),
      wingShadowColor = Color(0xFFD68910),
      gemColor = Color(0xFFFF8F00),
      textColor = Color(0xFFFFF8E1),
      glowColor = Color(0xFFFFB300),
    ),
    LevelTierSpec(
      badgeLevel = 30,
      minLevel = 30,
      maxLevel = 39,
      badgeLabel = "LV.30",
      rangeLabel = "LV.30~LV.39",
      titleHindi = "डायमंड होस्ट",
      capsuleTopColor = Color(0xFFFF59B4),
      capsuleBottomColor = Color(0xFFAE0F66),
      rimColor = Color(0xFFFFDF7E),
      wingHighlightColor = Color(0xFFFFF3B0),
      wingShadowColor = Color(0xFFC88719),
      gemColor = Color(0xFFFFEB3B),
      textColor = Color(0xFFFFF8E7),
      glowColor = Color(0xFFFF409F),
    ),
    LevelTierSpec(
      badgeLevel = 40,
      minLevel = 40,
      maxLevel = 49,
      badgeLabel = "LV.40",
      rangeLabel = "LV.40~LV.49",
      titleHindi = "पर्पल क्राउन",
      capsuleTopColor = Color(0xFFAA4DFF),
      capsuleBottomColor = Color(0xFF530EC4),
      rimColor = Color(0xFFFFD86B),
      wingHighlightColor = Color(0xFFFFF59D),
      wingShadowColor = Color(0xFFB87609),
      gemColor = Color(0xFFFF5252),
      textColor = Color(0xFFFFF8E1),
      glowColor = Color(0xFF9C3CFF),
    ),
    LevelTierSpec(
      badgeLevel = 50,
      minLevel = 50,
      maxLevel = 59,
      badgeLabel = "LV.50",
      rangeLabel = "LV.50~LV.59",
      titleHindi = "एमराल्ड चैंपियन",
      capsuleTopColor = Color(0xFF28B91C),
      capsuleBottomColor = Color(0xFF0A5C0C),
      rimColor = Color(0xFFFFE082),
      wingHighlightColor = Color(0xFFFFF8DC),
      wingShadowColor = Color(0xFFD6A022),
      gemColor = Color(0xFFFFD54F),
      textColor = Color(0xFFFFFDE7),
      glowColor = Color(0xFF2ECC40),
    ),
    LevelTierSpec(
      badgeLevel = 60,
      minLevel = 60,
      maxLevel = 69,
      badgeLabel = "LV.60",
      rangeLabel = "LV.60~LV.69",
      titleHindi = "कोबाल्ट नाइट",
      capsuleTopColor = Color(0xFF2D68FF),
      capsuleBottomColor = Color(0xFF00149E),
      rimColor = Color(0xFFFFE57F),
      wingHighlightColor = Color(0xFFFFFDE7),
      wingShadowColor = Color(0xFFD4971A),
      gemColor = Color(0xFFFFCA28),
      textColor = Color(0xFFFFF9E6),
      glowColor = Color(0xFF2962FF),
    ),
    LevelTierSpec(
      badgeLevel = 70,
      minLevel = 70,
      maxLevel = 79,
      badgeLabel = "LV.70",
      rangeLabel = "LV.70~LV.79",
      titleHindi = "शाही अमेथिस्ट",
      capsuleTopColor = Color(0xFF9C1EFF),
      capsuleBottomColor = Color(0xFF3E0075),
      rimColor = Color(0xFFFFDE73),
      wingHighlightColor = Color(0xFFFFF8D6),
      wingShadowColor = Color(0xFFC48614),
      gemColor = Color(0xFFFFB300),
      textColor = Color(0xFFFFF8E1),
      glowColor = Color(0xFF8E24AA),
    ),
    LevelTierSpec(
      badgeLevel = 80,
      minLevel = 80,
      maxLevel = 89,
      badgeLabel = "LV.80",
      rangeLabel = "LV.80~LV.89",
      titleHindi = "फ्लेम एम्परर",
      capsuleTopColor = Color(0xFFFF7A18),
      capsuleBottomColor = Color(0xFFB72400),
      rimColor = Color(0xFFFFE57F),
      wingHighlightColor = Color(0xFFFFF3B0),
      wingShadowColor = Color(0xFFCC7700),
      gemColor = Color(0xFFFF5252),
      textColor = Color(0xFFFFF8E1),
      glowColor = Color(0xFFFF5722),
    ),
    LevelTierSpec(
      badgeLevel = 90,
      minLevel = 90,
      maxLevel = 99,
      badgeLabel = "LV.90",
      rangeLabel = "LV.90~LV.99",
      titleHindi = "रॉयल रूबी",
      capsuleTopColor = Color(0xFFE51C23),
      capsuleBottomColor = Color(0xFF6D0008),
      rimColor = Color(0xFFFFDF70),
      wingHighlightColor = Color(0xFFFFF8DC),
      wingShadowColor = Color(0xFFC58516),
      gemColor = Color(0xFFFFD54F),
      textColor = Color(0xFFFFF5C0),
      glowColor = Color(0xFFD50000),
    ),
    LevelTierSpec(
      badgeLevel = 100,
      minLevel = 100,
      maxLevel = 109,
      badgeLabel = "LV.100",
      rangeLabel = "LV.100~LV.109",
      titleHindi = "ब्लैक गोल्ड लीजेंड",
      capsuleTopColor = Color(0xFF3A342B),
      capsuleBottomColor = Color(0xFF100E0B),
      rimColor = Color(0xFFFFD75E),
      wingHighlightColor = Color(0xFFFFF3B0),
      wingShadowColor = Color(0xFFB87F14),
      gemColor = Color(0xFFFFCA28),
      textColor = Color(0xFFFFE082),
      glowColor = Color(0xFFFFC107),
    ),
    LevelTierSpec(
      badgeLevel = 110,
      minLevel = 110,
      maxLevel = 119,
      badgeLabel = "LV.110",
      rangeLabel = "LV.110~LV.119",
      titleHindi = "कॉस्मिक ऑर्किड",
      capsuleTopColor = Color(0xFFEA6BFF),
      capsuleBottomColor = Color(0xFF7B1FA2),
      rimColor = Color(0xFFF3E5F5),
      wingHighlightColor = Color(0xFFFFFFFF),
      wingShadowColor = Color(0xFFCE93D8),
      gemColor = Color(0xFFFFF59D),
      textColor = Color(0xFFFFF59D),
      glowColor = Color(0xFFE040FB),
    ),
    LevelTierSpec(
      badgeLevel = 120,
      minLevel = 120,
      maxLevel = 120,
      badgeLabel = "LV.120",
      rangeLabel = "LV.120",
      titleHindi = "सुप्रीम सेलेस्टियल",
      capsuleTopColor = Color(0xFF53C9FF),
      capsuleBottomColor = Color(0xFF1A58B8),
      rimColor = Color(0xFFFFE57F),
      wingHighlightColor = Color(0xFFE1F5FE),
      wingShadowColor = Color(0xFF4FC3F7),
      gemColor = Color(0xFFFFD54F),
      textColor = Color(0xFFFFF59D),
      glowColor = Color(0xFF40C4FF),
    ),
  )

  fun tierForLevel(level: Int): LevelTierSpec {
    val safeLevel = level.coerceIn(1, 120)
    return levelTiers.firstOrNull { safeLevel in it.minLevel..it.maxLevel } ?: levelTiers.first()
  }

  fun normalizeEmail(email: String): String = email.trim().lowercase()

  fun isValidNormalizedEmail(email: String): Boolean {
    val clean = normalizeEmail(email)
    return clean.length in 3..120 &&
      Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+$").matches(clean)
  }

  /**
   * Generates a deterministic, unique 10-digit numeric ID (1000000000..9999999999)
   * from a user's Firebase UID so every user gets a distinct numeric ID across all screens.
   */
  fun numericIdForUid(uid: String): String {
    val clean = uid.trim().ifBlank { "swar_guest_default" }
    val digest = MessageDigest.getInstance("SHA-256")
      .digest(clean.toByteArray(Charsets.UTF_8))
    var raw = 0L
    for (i in 0 until 8) {
      raw = (raw shl 8) or (digest[i].toLong() and 0xFFL)
    }
    val positive = raw and Long.MAX_VALUE
    val tenDigit = 1_000_000_000L + (positive % 9_000_000_000L)
    return tenDigit.toString()
  }

  /**
   * Generates a permanent 10-digit numeric ID (1000000000..9999999999).
   * When [email] is provided, the ID is derived canonically from the normalized Google email
   * so one Gmail always keeps the exact same permanent ID across any number of logins/logouts.
   */
  fun numericIdForAccount(uid: String, email: String = ""): String {
    val cleanEmail = normalizeEmail(email)
    if (cleanEmail.isNotBlank()) {
      val digest = MessageDigest.getInstance("SHA-256")
        .digest("email:$cleanEmail".toByteArray(Charsets.UTF_8))
      var raw = 0L
      for (i in 0 until 8) {
        raw = (raw shl 8) or (digest[i].toLong() and 0xFFL)
      }
      val positive = raw and Long.MAX_VALUE
      val tenDigit = 1_000_000_000L + (positive % 9_000_000_000L)
      return tenDigit.toString()
    }
    return numericIdForUid(uid)
  }

  fun levelForCoins(coins: Long): UserLevelInfo {
    val safeCoins = coins.coerceAtLeast(0L)
    var level = 1
    for (lvl in 120 downTo 1) {
      if (safeCoins >= levelThresholds[lvl]) {
        level = lvl
        break
      }
    }
    val currentThreshold = levelThresholds[level]
    val nextThreshold = if (level >= 120) currentThreshold else levelThresholds[level + 1]
    val span = (nextThreshold - currentThreshold).coerceAtLeast(1L)
    val intoLevel = (safeCoins - currentThreshold).coerceAtLeast(0L)
    val progress = if (level >= 120) 1f else (intoLevel.toFloat() / span.toFloat()).coerceIn(0f, 1f)
    val remaining = if (level >= 120) 0L else (nextThreshold - safeCoins).coerceAtLeast(0L)
    val (title, color) = when {
      level >= 120 -> "सुप्रीम सेलेस्टियल" to SwarCyan
      level >= 100 -> "ब्लैक गोल्ड लीजेंड" to SwarGold
      level >= 50 -> "रॉयल लीजेंड" to SwarCoral
      level >= 30 -> "डायमंड होस्ट" to SwarViolet
      level >= 15 -> "गोल्डन वॉइस" to SwarGold
      level >= 5 -> "सिल्वर स्टार" to SwarMint
      else -> "नया स्वर" to SwarCyan
    }
    return UserLevelInfo(
      level = level,
      title = title,
      progress = progress,
      badgeColor = color,
      nextLevelRemainingCoins = remaining,
      currentHp = safeCoins,
      currentLevelFloorHp = currentThreshold,
      nextLevelTargetHp = nextThreshold,
      intoLevelHp = if (level >= 120) span else intoLevel,
      levelSpanHp = span,
    )
  }

  fun effectiveHpForProfile(profile: UserProfile?): Long {
    return profile?.hp?.coerceAtLeast(0L) ?: 0L
  }

  fun levelForProfile(profile: UserProfile?): UserLevelInfo {
    return levelForCoins(effectiveHpForProfile(profile))
  }

  val rocketTiers: List<RocketTierSpec> = listOf(
    RocketTierSpec(
      level = 1,
      titleHindi = "रॉकेट LV.1 • स्पार्क फाल्कन",
      targetCoins = 1_063_040L,
      rewardHp = 2_000L,
      rewardCoins = 28_000L,
      primaryColor = Color(0xFF00E5FF),
      flameColor = Color(0xFFFF9100),
      glowColor = Color(0xFF18FFFF),
    ),
    RocketTierSpec(
      level = 2,
      titleHindi = "रॉकेट LV.2 • स्टार ब्लेज़",
      targetCoins = 1_900_040L,
      rewardHp = 6_000L,
      rewardCoins = 52_500L,
      primaryColor = Color(0xFF2FE6A3),
      flameColor = Color(0xFFFFAB40),
      glowColor = Color(0xFF00E676),
    ),
    RocketTierSpec(
      level = 3,
      titleHindi = "रॉकेट LV.3 • सोलर टाइटन",
      targetCoins = 5_725_640L,
      rewardHp = 9_000L,
      rewardCoins = 175_000L,
      primaryColor = Color(0xFFFFC107),
      flameColor = Color(0xFFFF5722),
      glowColor = Color(0xFFFFD54F),
    ),
    RocketTierSpec(
      level = 4,
      titleHindi = "रॉकेट LV.4 • रूबी स्टॉर्म",
      targetCoins = 13_168_972L,
      rewardHp = 15_000L,
      rewardCoins = 700_000L,
      primaryColor = Color(0xFFFF4D94),
      flameColor = Color(0xFFFFEA00),
      glowColor = Color(0xFFFF4081),
    ),
    RocketTierSpec(
      level = 5,
      titleHindi = "रॉकेट LV.5 • ब्रह्मांड सम्राट",
      targetCoins = 30_288_636L,
      rewardHp = 24_000L,
      rewardCoins = 2_450_000L,
      primaryColor = Color(0xFFB388FF),
      flameColor = Color(0xFFFF6E40),
      glowColor = Color(0xFFFFD740),
    ),
  )

  fun rocketTierSpec(level: Int): RocketTierSpec {
    val safeLevel = level.coerceIn(1, 5)
    return rocketTiers.firstOrNull { it.level == safeLevel } ?: rocketTiers.first()
  }

  fun nextRocketLevel(level: Int): Int {
    val safeLevel = level.coerceIn(1, 5)
    return if (safeLevel >= 5) 1 else safeLevel + 1
  }

  const val ROCKET_RESET_HOUR_OF_DAY = 6
  const val ROCKET_DEFAULT_TIMEZONE_ID = "Asia/Kolkata"

  /**
   * Returns the epoch millis of the active 24-hour Rocket cycle's 06:00:00.000 AM start
   * containing [nowMs] in [timeZone] (default Asia/Kolkata / IST).
   */
  fun currentRocketCycleStartMs(
    nowMs: Long = System.currentTimeMillis(),
    timeZone: java.util.TimeZone = java.util.TimeZone.getTimeZone(ROCKET_DEFAULT_TIMEZONE_ID),
  ): Long {
    val cal = java.util.Calendar.getInstance(timeZone).apply {
      timeInMillis = nowMs
    }
    if (cal.get(java.util.Calendar.HOUR_OF_DAY) < ROCKET_RESET_HOUR_OF_DAY) {
      cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
    }
    cal.set(java.util.Calendar.HOUR_OF_DAY, ROCKET_RESET_HOUR_OF_DAY)
    cal.set(java.util.Calendar.MINUTE, 0)
    cal.set(java.util.Calendar.SECOND, 0)
    cal.set(java.util.Calendar.MILLISECOND, 0)
    return cal.timeInMillis
  }

  /**
   * Returns the epoch millis of the next daily 06:00:00.000 AM Rocket reset after [nowMs].
   */
  fun nextRocketResetAtMs(
    nowMs: Long = System.currentTimeMillis(),
    timeZone: java.util.TimeZone = java.util.TimeZone.getTimeZone(ROCKET_DEFAULT_TIMEZONE_ID),
  ): Long {
    val startMs = currentRocketCycleStartMs(nowMs, timeZone)
    return java.util.Calendar.getInstance(timeZone).apply {
      timeInMillis = startMs
      add(java.util.Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis
  }

  fun formatRocketResetCountdown(
    nowMs: Long = System.currentTimeMillis(),
    timeZone: java.util.TimeZone = java.util.TimeZone.getTimeZone(ROCKET_DEFAULT_TIMEZONE_ID),
  ): String {
    val nextMs = nextRocketResetAtMs(nowMs, timeZone)
    val remainingSec = ((nextMs - nowMs).coerceAtLeast(0L)) / 1000L
    val hours = remainingSec / 3600L
    val minutes = (remainingSec % 3600L) / 60L
    val seconds = remainingSec % 60L
    return "%02d:%02d:%02d".format(java.util.Locale.US, hours, minutes, seconds)
  }

  /**
   * Returns true if [rocket] belongs to an earlier 06:00 AM daily cycle.
   * Unstamped local/preview fixtures (cycleStartAtMs <= 0L && updatedAt == null) remain active in
   * their current session until an explicit cycle or server timestamp is recorded.
   */
  fun isRocketCycleExpired(
    rocket: RoomRocketState?,
    nowMs: Long = System.currentTimeMillis(),
    timeZone: java.util.TimeZone = java.util.TimeZone.getTimeZone(ROCKET_DEFAULT_TIMEZONE_ID),
  ): Boolean {
    if (rocket == null) return false
    val activeCycleStart = currentRocketCycleStartMs(nowMs, timeZone)
    val recordedCycleStart = when {
      rocket.cycleStartAtMs > 0L -> rocket.cycleStartAtMs
      rocket.updatedAt != null -> currentRocketCycleStartMs(rocket.updatedAt.toDate().time, timeZone)
      else -> return false
    }
    return recordedCycleStart < activeCycleStart
  }

  /**
   * Returns a clean LV.1 / 0-coin [RoomRocketState] starting from scratch whenever [rocket]
   * belongs to a previous 06:00 AM daily window.
   */
  fun effectiveRocketState(
    rocket: RoomRocketState?,
    nowMs: Long = System.currentTimeMillis(),
    timeZone: java.util.TimeZone = java.util.TimeZone.getTimeZone(ROCKET_DEFAULT_TIMEZONE_ID),
  ): RoomRocketState? {
    if (rocket == null) return null
    if (!isRocketCycleExpired(rocket, nowMs, timeZone)) return rocket
    val lv1Spec = rocketTierSpec(1)
    return rocket.copy(
      rocketLevel = 1,
      currentCoins = 0L,
      targetCoins = lv1Spec.targetCoins,
      contributors = emptyMap(),
      contributorNames = emptyMap(),
      contributorAvatars = emptyMap(),
      cycleStartAtMs = currentRocketCycleStartMs(nowMs, timeZone),
    )
  }

  /**
   * Standard 3-partner Top-3 split per rank (1..3) for a given Rocket Tier (LV.1..LV.5).
   * Rank #1 receives any indivisible remainder (+1/+2), matching computeRocketTop3Distribution.
   */
  fun podiumShareForRank(rocketLevel: Int, rank: Int): RocketPodiumTierShare {
    val spec = rocketTierSpec(rocketLevel)
    val safeRank = rank.coerceIn(1, 3)
    val partnerCount = 3L
    val baseCoins = spec.rewardCoins / partnerCount
    val remCoins = spec.rewardCoins % partnerCount
    val baseHp = spec.rewardHp / partnerCount
    val remHp = spec.rewardHp % partnerCount
    return RocketPodiumTierShare(
      rank = safeRank,
      rewardHp = baseHp + if (safeRank == 1) remHp else 0L,
      rewardCoins = baseCoins + if (safeRank == 1) remCoins else 0L,
    )
  }

  fun computeRocketTop3Distribution(
    contributors: Map<String, Long>,
    names: Map<String, String>,
    avatars: Map<String, String>,
    rocketLevel: Int,
  ): List<RocketWinnerShare> {
    val spec = rocketTierSpec(rocketLevel)
    val ranked = contributors.entries
      .filter { (uid, coins) -> uid.isNotBlank() && coins > 0L }
      .sortedWith(
        compareByDescending<Map.Entry<String, Long>> { it.value }
          .thenBy { it.key }
      )
      .take(3)
    if (ranked.isEmpty()) return emptyList()
    val partnerCount = ranked.size.toLong()
    val baseCoins = spec.rewardCoins / partnerCount
    val remCoins = spec.rewardCoins % partnerCount
    val baseHp = spec.rewardHp / partnerCount
    val remHp = spec.rewardHp % partnerCount
    return ranked.mapIndexed { idx, (uid, contributed) ->
      val coinsShare = baseCoins + if (idx == 0) remCoins else 0L
      val hpShare = baseHp + if (idx == 0) remHp else 0L
      RocketWinnerShare(
        rank = idx + 1,
        uid = uid,
        displayName = names[uid].orEmpty().ifBlank { "पार्टनर #${idx + 1}" },
        avatarUrl = avatars[uid].orEmpty(),
        contributedCoins = contributed,
        rewardCoins = coinsShare,
        rewardHp = hpShare,
      )
    }
  }

  fun rankedRocketContributors(
    rocket: RoomRocketState?,
  ): List<RocketContributorUi> {
    if (rocket == null) return emptyList()
    val spec = rocketTierSpec(rocket.rocketLevel)
    val sorted = rocket.contributors.entries
      .filter { (uid, coins) -> uid.isNotBlank() && coins > 0L }
      .sortedWith(
        compareByDescending<Map.Entry<String, Long>> { it.value }
          .thenBy { it.key }
      )
    if (sorted.isEmpty()) return emptyList()
    val partnerCount = minOf(sorted.size, 3).toLong().coerceAtLeast(1L)
    val baseCoins = spec.rewardCoins / partnerCount
    val remCoins = spec.rewardCoins % partnerCount
    val baseHp = spec.rewardHp / partnerCount
    val remHp = spec.rewardHp % partnerCount
    return sorted.mapIndexed { idx, (uid, contributed) ->
      val isTop3 = idx < 3
      RocketContributorUi(
        rank = idx + 1,
        uid = uid,
        displayName = rocket.contributorNames[uid].orEmpty().ifBlank { "सदस्य" },
        avatarUrl = rocket.contributorAvatars[uid].orEmpty(),
        contributedCoins = contributed,
        isTop3Partner = isTop3,
        projectedRewardCoins = if (isTop3) baseCoins + if (idx == 0) remCoins else 0L else 0L,
        projectedRewardHp = if (isTop3) baseHp + if (idx == 0) remHp else 0L else 0L,
      )
    }
  }

  fun unlockedTiersForLevel(level: Int): List<LevelTierSpec> {
    val safeLevel = level.coerceIn(1, 120)
    return levelTiers.filter { safeLevel >= it.minLevel }
  }

  fun highestUnlockedFrameUrl(
    level: Int,
    configs: Map<Int, LevelTierConfig>,
  ): String {
    val unlocked = unlockedTiersForLevel(level).asReversed()
    for (tier in unlocked) {
      val url = configs[tier.badgeLevel]?.avatarFrameUrl?.trim().orEmpty()
      if (url.isNotBlank()) return url
    }
    return ""
  }

  fun highestUnlockedEntryVideo(
    level: Int,
    configs: Map<Int, LevelTierConfig>,
  ): Pair<LevelTierSpec, String>? {
    val unlocked = unlockedTiersForLevel(level).asReversed()
    for (tier in unlocked) {
      val url = configs[tier.badgeLevel]?.entryVideoUrl?.trim().orEmpty()
      if (url.isNotBlank()) return tier to url
    }
    return null
  }

  const val BUILTIN_TYPING_PREFIX = "builtin://golden_typing_"
  const val BUILTIN_SVIP_TYPING_PREFIX = "builtin://svip_typing_"
  const val BUILTIN_LEVEL_TYPING_PREFIX = "builtin://level_typing_"
  const val BUILTIN_CP_TYPING_PREFIX = "builtin://cp_typing_"
  val TYPING_BOX_TIER_LEVELS: Set<Int> = setOf(30, 60, 90, 120)

  fun isTypingBoxTier(badgeLevel: Int): Boolean = badgeLevel in TYPING_BOX_TIER_LEVELS

  fun encodeSvipBagChoice(svipLevel: Int): Long =
    svipLevel.coerceIn(1, SvipSystem.MAX_SVIP_LEVEL).toLong() + 1L

  fun decodeSvipBagChoice(choice: Long): Int? =
    if (choice in 2L..6L) (choice - 1L).toInt() else null

  fun defaultTypingBannerForTier(badgeLevel: Int): String {
    return if (isTypingBoxTier(badgeLevel)) "$BUILTIN_TYPING_PREFIX$badgeLevel" else ""
  }

  fun builtinSvipTypingBannerUrl(svipLevel: Int): String {
    if (svipLevel <= 0) return ""
    return "$BUILTIN_SVIP_TYPING_PREFIX${svipLevel.coerceIn(1, SvipSystem.MAX_SVIP_LEVEL)}"
  }

  fun builtinSvipTypingLevelFromUrl(bannerUrl: String): Int? {
    val trimmed = bannerUrl.trim()
    if (!trimmed.startsWith(BUILTIN_SVIP_TYPING_PREFIX)) return null
    return trimmed.removePrefix(BUILTIN_SVIP_TYPING_PREFIX).toIntOrNull()?.coerceIn(1, SvipSystem.MAX_SVIP_LEVEL)
  }

  fun builtinLevelTypingBannerUrl(level: Int): String {
    return "$BUILTIN_LEVEL_TYPING_PREFIX${level.coerceIn(1, 120)}"
  }

  fun builtinLevelTypingFromUrl(bannerUrl: String): Int? {
    val trimmed = bannerUrl.trim()
    if (!trimmed.startsWith(BUILTIN_LEVEL_TYPING_PREFIX)) return null
    return trimmed.removePrefix(BUILTIN_LEVEL_TYPING_PREFIX).toIntOrNull()?.coerceIn(1, 120)
  }

  fun builtinCpTypingBannerUrl(cpLevel: Int): String {
    if (cpLevel <= 0) return ""
    return "$BUILTIN_CP_TYPING_PREFIX${cpLevel.coerceIn(1, MAX_CP_LEVEL)}"
  }

  fun builtinCpTypingLevelFromUrl(bannerUrl: String): Int? {
    val trimmed = bannerUrl.trim()
    if (!trimmed.startsWith(BUILTIN_CP_TYPING_PREFIX)) return null
    return trimmed.removePrefix(BUILTIN_CP_TYPING_PREFIX).toIntOrNull()?.coerceIn(1, MAX_CP_LEVEL)
  }

  fun effectiveTierTypingBannerUrl(
    badgeLevel: Int,
    configs: Map<Int, LevelTierConfig>,
  ): String {
    if (!isTypingBoxTier(badgeLevel)) return ""
    val custom = configs[badgeLevel]?.typingBannerUrl?.trim().orEmpty()
    return custom.ifBlank { defaultTypingBannerForTier(badgeLevel) }
  }

  fun effectiveBagLevelTypingBannerUrl(
    badgeLevel: Int,
    configs: Map<Int, LevelTierConfig>,
  ): String {
    val safe = badgeLevel.coerceIn(1, 120)
    if (isTypingBoxTier(safe)) {
      return effectiveTierTypingBannerUrl(safe, configs)
    }
    return builtinLevelTypingBannerUrl(safe)
  }

  fun isUniversalEntryPattiEnabled(
    equippedEntryVideoLevel: Long,
    cpLevel: Int,
    equippedCpEntryVideoLevel: Long,
  ): Boolean {
    return !(equippedEntryVideoLevel == 0L && (cpLevel <= 0 || equippedCpEntryVideoLevel == 0L))
  }

  fun builtinTypingTierFromUrl(bannerUrl: String): Int? {
    val trimmed = bannerUrl.trim()
    if (!trimmed.startsWith(BUILTIN_TYPING_PREFIX)) return null
    return trimmed.removePrefix(BUILTIN_TYPING_PREFIX).toIntOrNull()?.takeIf { isTypingBoxTier(it) }
  }

  fun typingBoxThemeTitle(bannerUrl: String): String {
    builtinSvipTypingLevelFromUrl(bannerUrl)?.let { svip ->
      return when (svip) {
        1 -> "SVIP 1 एमराल्ड गोल्ड बॉक्स"
        2 -> "SVIP 2 सफायर गोल्ड बॉक्स"
        3 -> "SVIP 3 अमेथिस्ट रॉयल गोल्ड बॉक्स"
        4 -> "SVIP 4 इंपीरियल रूबी गोल्ड बॉक्स"
        else -> "SVIP 5 महाराजा 24K गोल्ड बॉक्स"
      }
    }
    builtinCpTypingLevelFromUrl(bannerUrl)?.let { cp ->
      val spec = cpTierForLevel(cp)
      return "CP Lv.$cp गोल्डन कपल बॉक्स • ${spec.titleHindi}"
    }
    builtinLevelTypingFromUrl(bannerUrl)?.let { lvl ->
      val spec = tierForLevel(lvl)
      return "LV.$lvl गोल्डन प्रीमियम बॉक्स • ${spec.titleHindi}"
    }
    return when (builtinTypingTierFromUrl(bannerUrl)) {
      30 -> "गोल्डन चैंपेन प्रीमियम (LV.30)"
      60 -> "रॉयल सफायर गोल्ड (LV.60)"
      90 -> "इंपीरियल रूबी गोल्ड (LV.90)"
      120 -> "सुप्रीम 24K महाराजा गोल्ड (LV.120)"
      else -> "गोल्डन प्रीमियम टाइपिंग पट्टी"
    }
  }

  fun highestUnlockedTypingBannerUrl(
    level: Int,
    configs: Map<Int, LevelTierConfig>,
  ): String {
    val unlocked = unlockedTiersForLevel(level).asReversed()
    for (tier in unlocked) {
      if (isTypingBoxTier(tier.badgeLevel)) {
        val url = effectiveTierTypingBannerUrl(tier.badgeLevel, configs)
        if (url.isNotBlank()) return url
      }
    }
    return ""
  }

  /**
   * Resolves active DP frame URL based on user choice:
   * - equippedLevel == 0L  -> plain / no frame ("")
   * - equippedLevel > 0L   -> chosen unlocked tier's frame (falls back to highest unlocked if locked/blank)
   * - equippedLevel < 0L   -> auto highest unlocked frame
   */
  fun resolvedFrameUrl(
    level: Int,
    configs: Map<Int, LevelTierConfig>,
    equippedLevel: Long = -1L,
  ): String {
    if (equippedLevel == 0L) return ""
    val safeLevel = level.coerceIn(1, 120)
    if (equippedLevel > 0L) {
      val tier = levelTiers.firstOrNull { it.badgeLevel == equippedLevel.toInt() }
      if (tier != null && safeLevel >= tier.minLevel) {
        val url = configs[tier.badgeLevel]?.avatarFrameUrl?.trim().orEmpty()
        if (url.isNotBlank()) return url
      }
    }
    return highestUnlockedFrameUrl(safeLevel, configs)
  }

  fun resolvedFrameUrl(
    profile: UserProfile?,
    configs: Map<Int, LevelTierConfig>,
  ): String {
    val lvl = levelForProfile(profile).level
    return resolvedFrameUrl(lvl, configs, profile?.equippedFrameLevel ?: -1L)
  }

  fun resolvedRocketFrameUrl(
    awardedRocketFrames: Map<String, String>,
    equippedRocketFrameLevel: Long,
  ): String {
    if (equippedRocketFrameLevel !in 1L..5L) return ""
    return awardedRocketFrames[equippedRocketFrameLevel.toString()]?.trim().orEmpty()
  }

  fun resolvedRocketFrameUrl(profile: UserProfile?): String {
    if (profile == null) return ""
    return resolvedRocketFrameUrl(profile.awardedRocketFrames, profile.equippedRocketFrameLevel)
  }

  fun highestUnlockedSvipFrameUrl(
    svipLevel: Int,
    svipConfigs: Map<Int, SvipTierConfig>,
  ): String {
    val safeSvip = svipLevel.coerceIn(0, SvipSystem.MAX_SVIP_LEVEL)
    if (safeSvip <= 0) return ""
    for (lvl in safeSvip downTo 1) {
      val url = svipConfigs[lvl]?.avatarFrameUrl?.trim().orEmpty()
      if (url.isNotBlank()) return url
    }
    return ""
  }

  fun svipBadgeUrlForTier(
    svipLevel: Int,
    svipConfigs: Map<Int, SvipTierConfig>,
  ): String {
    val safeSvip = svipLevel.coerceIn(0, SvipSystem.MAX_SVIP_LEVEL)
    if (safeSvip <= 0) return ""
    return svipConfigs[safeSvip]?.badgeUrl?.trim().orEmpty()
  }

  fun resolvedSvipBadgeUrl(
    svipLevel: Int,
    svipConfigs: Map<Int, SvipTierConfig>,
  ): String {
    val safeSvip = svipLevel.coerceIn(0, SvipSystem.MAX_SVIP_LEVEL)
    if (safeSvip <= 0) return ""
    val exact = svipBadgeUrlForTier(safeSvip, svipConfigs)
    if (exact.isNotBlank()) return exact
    for (lvl in safeSvip downTo 1) {
      val url = svipConfigs[lvl]?.badgeUrl?.trim().orEmpty()
      if (url.isNotBlank()) return url
    }
    return ""
  }

  fun resolvedCombinedFrameUrl(
    baseLevel: Int,
    levelConfigs: Map<Int, LevelTierConfig>,
    equippedFrameLevel: Long,
    cpLevel: Int = 0,
    cpLevelConfigs: Map<Int, CpLevelTierConfig> = emptyMap(),
    equippedCpFrameLevel: Long = -1L,
    awardedRocketFrames: Map<String, String> = emptyMap(),
    equippedRocketFrameLevel: Long = 0L,
    svipLevel: Int = 0,
    svipConfigs: Map<Int, SvipTierConfig> = emptyMap(),
  ): String {
    val rocketFrame = resolvedRocketFrameUrl(awardedRocketFrames, equippedRocketFrameLevel)
    if (rocketFrame.isNotBlank()) return rocketFrame
    val cpExplicit = if (cpLevel > 0 && equippedCpFrameLevel > 0L) {
      resolvedCpFrameUrl(cpLevel, cpLevelConfigs, equippedCpFrameLevel)
    } else ""
    if (cpExplicit.isNotBlank()) return cpExplicit

    val explicitSvipTier = decodeSvipBagChoice(equippedFrameLevel)
    val explicitSvipFrame = if (explicitSvipTier != null && explicitSvipTier in 1..svipLevel.coerceIn(0, SvipSystem.MAX_SVIP_LEVEL)) {
      svipConfigs[explicitSvipTier]?.avatarFrameUrl?.trim().orEmpty()
    } else ""
    if (explicitSvipFrame.isNotBlank()) return explicitSvipFrame

    val regularExplicit = if (equippedFrameLevel > 0L && explicitSvipTier == null) {
      resolvedFrameUrl(baseLevel, levelConfigs, equippedFrameLevel)
    } else ""
    if (regularExplicit.isNotBlank()) return regularExplicit

    if (equippedFrameLevel == 0L) return ""

    val svipAuto = highestUnlockedSvipFrameUrl(svipLevel, svipConfigs)
    val regularAuto = resolvedFrameUrl(baseLevel, levelConfigs, equippedFrameLevel)
    val cpAuto = if (cpLevel > 0 && equippedCpFrameLevel != 0L) {
      resolvedCpFrameUrl(cpLevel, cpLevelConfigs, -1L)
    } else ""
    return svipAuto.ifBlank { regularAuto }.ifBlank { cpAuto }
  }

  fun resolvedCombinedFrameUrl(
    profile: UserProfile?,
    levelConfigs: Map<Int, LevelTierConfig>,
    cpLevelConfigs: Map<Int, CpLevelTierConfig> = emptyMap(),
    cpLevel: Int = 0,
    svipConfigs: Map<Int, SvipTierConfig> = emptyMap(),
  ): String {
    val baseLevel = levelForProfile(profile).level
    val activeSvip = SvipSystem.statusForProfile(profile).activeLevel
    return resolvedCombinedFrameUrl(
      baseLevel = baseLevel,
      levelConfigs = levelConfigs,
      equippedFrameLevel = profile?.equippedFrameLevel ?: -1L,
      cpLevel = cpLevel,
      cpLevelConfigs = cpLevelConfigs,
      equippedCpFrameLevel = profile?.equippedCpFrameLevel ?: -1L,
      awardedRocketFrames = profile?.awardedRocketFrames ?: emptyMap(),
      equippedRocketFrameLevel = profile?.equippedRocketFrameLevel ?: 0L,
      svipLevel = activeSvip,
      svipConfigs = svipConfigs,
    )
  }

  /**
   * Resolves active chat typing banner URL based on user choice (0L = plain bubble, >0L = chosen unlocked milestone tier 30/60/90/120, -1L = auto highest).
   */
  fun resolvedTypingBannerUrl(
    level: Int,
    configs: Map<Int, LevelTierConfig>,
    equippedLevel: Long = -1L,
  ): String {
    if (equippedLevel == 0L) return ""
    val safeLevel = level.coerceIn(1, 120)
    if (equippedLevel > 0L) {
      val targetBadge = equippedLevel.toInt()
      if (isTypingBoxTier(targetBadge)) {
        val tier = levelTiers.firstOrNull { it.badgeLevel == targetBadge }
        if (tier != null && safeLevel >= tier.minLevel) {
          val url = effectiveTierTypingBannerUrl(tier.badgeLevel, configs)
          if (url.isNotBlank()) return url
        }
      }
    }
    return highestUnlockedTypingBannerUrl(safeLevel, configs)
  }

  fun resolvedTypingBannerUrl(
    profile: UserProfile?,
    configs: Map<Int, LevelTierConfig>,
  ): String {
    val lvl = levelForProfile(profile).level
    return resolvedTypingBannerUrl(lvl, configs, profile?.equippedTypingLevel ?: -1L)
  }

  /**
   * Resolves active room entry video based on user choice (0L = none/plain, >0L = chosen unlocked tier, -1L = auto highest).
   */
  fun resolvedEntryVideo(
    level: Int,
    configs: Map<Int, LevelTierConfig>,
    equippedLevel: Long = -1L,
  ): Pair<LevelTierSpec, String>? {
    if (equippedLevel == 0L) return null
    val safeLevel = level.coerceIn(1, 120)
    if (equippedLevel > 0L) {
      val tier = levelTiers.firstOrNull { it.badgeLevel == equippedLevel.toInt() }
      if (tier != null && safeLevel >= tier.minLevel) {
        val url = configs[tier.badgeLevel]?.entryVideoUrl?.trim().orEmpty()
        if (url.isNotBlank()) return tier to url
      }
    }
    return highestUnlockedEntryVideo(safeLevel, configs)
  }

  fun resolvedEntryVideo(
    profile: UserProfile?,
    configs: Map<Int, LevelTierConfig>,
  ): Pair<LevelTierSpec, String>? {
    val lvl = levelForProfile(profile).level
    return resolvedEntryVideo(lvl, configs, profile?.equippedEntryVideoLevel ?: -1L)
  }

  /**
   * Builds the canonical sorted pair ID matching firestore.rules (`cp_<uid0>_<uid1>`).
   */
  fun cpPairId(uidA: String, uidB: String): String {
    val sorted = listOf(uidA.trim(), uidB.trim()).sorted()
    return "cp_${sorted[0]}_${sorted[1]}"
  }

  fun findAcceptedCpForUser(
    uid: String,
    acceptedLinks: List<CpRelationship>,
  ): CpRelationship? {
    if (uid.isBlank()) return null
    return acceptedLinks.firstOrNull { it.status == "accepted" && uid in it.memberUids }
  }

  fun areAcceptedCpPartners(
    uidA: String,
    uidB: String,
    acceptedLinks: List<CpRelationship>,
  ): CpRelationship? {
    if (uidA.isBlank() || uidB.isBlank() || uidA == uidB) return null
    val expectedId = cpPairId(uidA, uidB)
    return acceptedLinks.firstOrNull {
      it.status == "accepted" && (it.id == expectedId || (uidA in it.memberUids && uidB in it.memberUids))
    }
  }

  const val MAX_CP_LEVEL = 20

  val cpLevelThresholds: LongArray = LongArray(MAX_CP_LEVEL + 1).apply {
    this[1] = 0L                         // CP Lv.1 -> 0 XP (प्रारंभिक स्तर)
    for (cpLvl in 2..MAX_CP_LEVEL) {
      // CP Lv.2 -> ID LV.20 (1,31,559), CP Lv.3 -> ID LV.30 (3,21,273), ...,
      // CP Lv.10 -> ID LV.100 (33,27,143), ..., CP Lv.20 -> ID LV.200
      val equivalentMainLevel = cpLvl * 10
      this[cpLvl] = extendedMainHpForLevel(equivalentMainLevel)
    }
  }

  fun requiredXpForCpLevel(level: Int): Long {
    return cpLevelThresholds[level.coerceIn(1, MAX_CP_LEVEL)]
  }

  val cpLevelTiers: List<CpLevelTierSpec> by lazy {
    val titles = listOf(
      "पहली मुलाकात",       // 1
      "मीठी मुस्कान",        // 2
      "पक्के दोस्त",          // 3
      "सच्चा साथ",          // 4
      "दिल की धड़कन",       // 5
      "सुनहरा बंधन",         // 6
      "प्यार की लहर",        // 7
      "दिल से जुड़े साथी",    // 8
      "चाँद-सितारे जोड़ी",     // 9
      "गोल्डन हार्ट्स",        // 10
      "नीलम सोलमेट",        // 11
      "इंद्रधनुषी मिलन",      // 12
      "डायमंड कपल",        // 13
      "शाही दिल टकराव",      // 14
      "अग्नि प्रेम बंधन",     // 15
      "अनमोल दिव्य जोड़ी",    // 16
      "रॉयल स्टार पार्टनर्स", // 17
      "स्वर्णिम महाराजा जोड़ी", // 18
      "ब्रह्मांड नक्षत्र CP",  // 19
      "अनंत सोलमेट सम्राट",  // 20
    )
    (1..MAX_CP_LEVEL).map { lvl ->
      val (primary, secondary, glow, style) = when {
        lvl >= 17 -> listOf(Color(0xFFFFD54F), Color(0xFF00E5FF), Color(0xFFFFC107), "starlight_hearts")
        lvl >= 13 -> listOf(Color(0xFFFF4D94), Color(0xFFFFB300), Color(0xFFFF5252), "flame_hearts")
        lvl >= 9 -> listOf(Color(0xFFB388FF), Color(0xFFFFD54F), Color(0xFFE040FB), "royal_hearts")
        lvl >= 5 -> listOf(Color(0xFF00E5FF), Color(0xFFFF6EC7), Color(0xFF40C4FF), "heart_clash")
        else -> listOf(Color(0xFFFF7EB6), Color(0xFFFFB3C7), Color(0xFFFF4081), "heart_clash")
      }
      CpLevelTierSpec(
        cpLevel = lvl,
        badgeLabel = "CP Lv.$lvl",
        titleHindi = titles[lvl - 1],
        requiredXp = requiredXpForCpLevel(lvl),
        primaryColor = primary as Color,
        secondaryColor = secondary as Color,
        glowColor = glow as Color,
        defaultCollisionStyle = style as String,
      )
    }
  }

  fun cpTierForLevel(level: Int): CpLevelTierSpec {
    val safeLevel = level.coerceIn(1, MAX_CP_LEVEL)
    return cpLevelTiers[safeLevel - 1]
  }

  fun unlockedCpTiersForLevel(cpLevel: Int): List<CpLevelTierSpec> {
    val safeLevel = cpLevel.coerceIn(0, MAX_CP_LEVEL)
    return cpLevelTiers.filter { it.cpLevel <= safeLevel }
  }

  fun resolvedCpCollisionConfig(
    cpLevel: Int,
    configs: Map<Int, CpLevelTierConfig>,
    equippedLevel: Long = -1L,
  ): CpLevelTierConfig? {
    if (equippedLevel == 0L || cpLevel <= 0) return null
    val capped = cpLevel.coerceIn(1, MAX_CP_LEVEL)
    if (equippedLevel in 1L..capped.toLong()) {
      return configs[equippedLevel.toInt()]
    }
    return unlockedCpTiersForLevel(capped).asReversed().firstNotNullOfOrNull { tier ->
      configs[tier.cpLevel]?.takeIf {
        it.seatCollisionUrl.isNotBlank() || it.collisionStyle.isNotBlank()
      }
    }
  }

  fun resolvedCpFrameUrl(
    cpLevel: Int,
    configs: Map<Int, CpLevelTierConfig>,
    equippedLevel: Long = -1L,
  ): String {
    if (equippedLevel == 0L || cpLevel <= 0) return ""
    val capped = cpLevel.coerceIn(1, MAX_CP_LEVEL)
    if (equippedLevel in 1L..capped.toLong()) {
      return configs[equippedLevel.toInt()]?.avatarFrameUrl?.trim().orEmpty()
    }
    for (tier in unlockedCpTiersForLevel(capped).asReversed()) {
      val url = configs[tier.cpLevel]?.avatarFrameUrl?.trim().orEmpty()
      if (url.isNotBlank()) return url
    }
    return ""
  }

  fun resolvedCpTypingBannerUrl(
    cpLevel: Int,
    configs: Map<Int, CpLevelTierConfig>,
    equippedLevel: Long = -1L,
  ): String {
    if (equippedLevel == 0L || cpLevel <= 0) return ""
    val capped = cpLevel.coerceIn(1, MAX_CP_LEVEL)
    if (equippedLevel in 1L..capped.toLong()) {
      val chosen = equippedLevel.toInt()
      return configs[chosen]?.typingBannerUrl?.trim().orEmpty().ifBlank { builtinCpTypingBannerUrl(chosen) }
    }
    for (tier in unlockedCpTiersForLevel(capped).asReversed()) {
      val url = configs[tier.cpLevel]?.typingBannerUrl?.trim().orEmpty()
      if (url.isNotBlank()) return url
    }
    return builtinCpTypingBannerUrl(capped)
  }

  /**
   * Resolves the glowing golden chat typing box across ALL tiers (SVIP 1..5, Level 1..120, CP Lv.1..20)
   * with zero external links required, while still honoring custom admin-uploaded banners when configured.
   */
  fun resolvedUniversalTypingAppearance(
    senderLevel: Int,
    svipLevel: Int = 0,
    cpLevel: Int = 0,
    levelConfigs: Map<Int, LevelTierConfig> = emptyMap(),
    cpLevelConfigs: Map<Int, CpLevelTierConfig> = emptyMap(),
    equippedTypingLevel: Long = -1L,
    equippedCpTypingLevel: Long = -1L,
  ): ResolvedTypingAppearance {
    val safeLevel = senderLevel.coerceIn(1, 120)
    val safeSvip = svipLevel.coerceIn(0, SvipSystem.MAX_SVIP_LEVEL)
    val safeCp = cpLevel.coerceIn(0, MAX_CP_LEVEL)

    val cpExplicit = if (safeCp > 0 && equippedCpTypingLevel > 0L) {
      resolvedCpTypingBannerUrl(safeCp, cpLevelConfigs, equippedCpTypingLevel)
    } else ""

    val svipExplicit = decodeSvipBagChoice(equippedTypingLevel)?.takeIf { it <= safeSvip }
    val levelExplicitTier = if (equippedTypingLevel > 0L && decodeSvipBagChoice(equippedTypingLevel) == null) {
      levelTiers.firstOrNull { it.badgeLevel == equippedTypingLevel.toInt() && safeLevel >= it.minLevel }
    } else null
    val levelExplicitBanner = levelExplicitTier?.let {
      effectiveBagLevelTypingBannerUrl(it.badgeLevel, levelConfigs)
    }.orEmpty()

    val regularCustomOrMilestone = if (equippedTypingLevel != 0L && decodeSvipBagChoice(equippedTypingLevel) == null) {
      resolvedTypingBannerUrl(safeLevel, levelConfigs, equippedTypingLevel)
    } else ""

    val hasExternalCustomMilestone = regularCustomOrMilestone.isNotBlank() &&
      !regularCustomOrMilestone.startsWith(BUILTIN_TYPING_PREFIX)

    val chosenBanner = when {
      cpExplicit.isNotBlank() -> cpExplicit
      svipExplicit != null -> builtinSvipTypingBannerUrl(svipExplicit)
      levelExplicitBanner.isNotBlank() -> levelExplicitBanner
      equippedTypingLevel == 0L && (safeCp <= 0 || equippedCpTypingLevel == 0L) -> ""
      equippedTypingLevel > 0L && regularCustomOrMilestone.isNotBlank() -> regularCustomOrMilestone
      hasExternalCustomMilestone && safeSvip <= 0 -> regularCustomOrMilestone
      safeSvip > 0 -> builtinSvipTypingBannerUrl(safeSvip)
      safeCp > 0 && equippedCpTypingLevel != 0L -> {
        val cpCustom = unlockedCpTiersForLevel(safeCp).asReversed().firstNotNullOfOrNull { tier ->
          cpLevelConfigs[tier.cpLevel]?.typingBannerUrl?.trim()?.takeIf { it.isNotBlank() }
        }
        when {
          cpCustom != null -> cpCustom
          safeCp * 6 >= safeLevel -> builtinCpTypingBannerUrl(safeCp)
          else -> builtinLevelTypingBannerUrl(safeLevel)
        }
      }
      else -> builtinLevelTypingBannerUrl(safeLevel)
    }

    return ResolvedTypingAppearance(
      bannerUrl = chosenBanner,
      senderLevel = safeLevel,
      svipLevel = safeSvip,
      cpLevel = safeCp,
      rankTitle = typingBoxThemeTitle(chosenBanner),
    )
  }

  /**
   * Resolves the built-in luxury Entry Patti appearance across all 3 distinct categories:
   * - SVIP 1..5 ("VIP शाही एंट्री पट्टी"): Imperial Platinum/Diamond Shield & Seraphim Wings
   * - CP ("क") Lv.1..20 ("कपल प्रेम एंट्री पट्टी"): Celestial Twin-Heart & Rose-Gold Swan Wings
   * - Level 1..120 ("शाही स्तर एंट्री पट्टी"): Heroic Royal Sunburst & Dragon-Feather Wings
   */
  fun resolvedUniversalEntryAppearance(
    senderLevel: Int,
    svipLevel: Int = 0,
    cpLevel: Int = 0,
    partnerName: String = "",
    equippedEntryVideoLevel: Long = -1L,
    equippedCpEntryVideoLevel: Long = -1L,
    hasCustomCpVideo: Boolean = false,
  ): ResolvedEntryAppearance {
    val safeLevel = senderLevel.coerceIn(1, 120)
    val safeSvip = svipLevel.coerceIn(0, SvipSystem.MAX_SVIP_LEVEL)
    val safeCp = cpLevel.coerceIn(0, MAX_CP_LEVEL)

    val explicitSvip = decodeSvipBagChoice(equippedEntryVideoLevel)?.takeIf { it <= safeSvip }
    val explicitCp = if (safeCp > 0 && equippedCpEntryVideoLevel in 1L..safeCp.toLong()) {
      equippedCpEntryVideoLevel.toInt()
    } else null
    val explicitLevelTier = if (equippedEntryVideoLevel > 0L && decodeSvipBagChoice(equippedEntryVideoLevel) == null) {
      levelTiers.firstOrNull { it.badgeLevel == equippedEntryVideoLevel.toInt() && safeLevel >= it.minLevel }
    } else null

    val chosenCategory: EntryPattiCategory = when {
      explicitCp != null -> EntryPattiCategory.CP
      explicitSvip != null -> EntryPattiCategory.SVIP
      explicitLevelTier != null -> EntryPattiCategory.LEVEL
      safeCp > 0 && equippedCpEntryVideoLevel != 0L && (hasCustomCpVideo || (safeSvip <= 0 && safeCp * 6 >= safeLevel)) ->
        EntryPattiCategory.CP
      safeSvip > 0 -> EntryPattiCategory.SVIP
      else -> EntryPattiCategory.LEVEL
    }

    return when (chosenCategory) {
      EntryPattiCategory.CP -> {
        val chosenCp = explicitCp ?: safeCp.coerceAtLeast(1)
        val cpSpec = cpTierForLevel(chosenCp)
        val cleanPartner = partnerName.trim()
        ResolvedEntryAppearance(
          category = EntryPattiCategory.CP,
          displayLevel = chosenCp,
          userBaseLevel = safeLevel,
          svipLevel = safeSvip,
          cpLevel = chosenCp,
          partnerName = cleanPartner,
          titleHindi = "क • ${cpSpec.titleHindi}",
          subtitleHindi = if (cleanPartner.isNotBlank()) {
            "💞 $cleanPartner संग दिव्य कपल एंट्री 💞"
          } else {
            "💞 स्वर्णिम जोड़ी (क) का शाही प्रवेश 💞"
          },
          badgeLabel = "क • CP Lv.$chosenCp",
        )
      }
      EntryPattiCategory.SVIP -> {
        val chosenSvip = explicitSvip ?: safeSvip.coerceAtLeast(1)
        val svipSpec = SvipSystem.tierForLevel(chosenSvip)
        ResolvedEntryAppearance(
          category = EntryPattiCategory.SVIP,
          displayLevel = chosenSvip,
          userBaseLevel = safeLevel,
          svipLevel = chosenSvip,
          cpLevel = safeCp,
          partnerName = partnerName.trim(),
          titleHindi = "SVIP $chosenSvip • ${svipSpec.titleHindi}",
          subtitleHindi = "👑 सर्वोच्च SVIP $chosenSvip शाही आगमन — स्वागत हो! 👑",
          badgeLabel = "SVIP $chosenSvip",
        )
      }
      EntryPattiCategory.LEVEL -> {
        val chosenLvl = explicitLevelTier?.badgeLevel ?: safeLevel
        val tier = tierForLevel(chosenLvl)
        ResolvedEntryAppearance(
          category = EntryPattiCategory.LEVEL,
          displayLevel = chosenLvl,
          userBaseLevel = safeLevel,
          svipLevel = 0,
          cpLevel = safeCp,
          partnerName = partnerName.trim(),
          titleHindi = tier.titleHindi,
          subtitleHindi = "✨ ${tier.titleHindi} का शानदार रूम प्रवेश ✨",
          badgeLabel = "LV.$chosenLvl",
        )
      }
    }
  }

  fun entryGiftIdFor(appearance: ResolvedEntryAppearance): String {
    return when (appearance.category) {
      EntryPattiCategory.SVIP -> "entry_svip_${appearance.displayLevel.coerceIn(1, SvipSystem.MAX_SVIP_LEVEL)}"
      EntryPattiCategory.CP -> "entry_cp_${appearance.displayLevel.coerceIn(1, MAX_CP_LEVEL)}"
      EntryPattiCategory.LEVEL -> "entry_lv_${appearance.displayLevel.coerceIn(1, 120)}"
    }
  }

  fun isEntryGiftId(giftId: String): Boolean {
    return giftId.startsWith("entry_lv_") ||
      giftId.startsWith("entry_cp_") ||
      giftId.startsWith("entry_svip_")
  }

  fun parseEntryFromGiftId(giftId: String): Pair<EntryPattiCategory, Int>? {
    return when {
      giftId.startsWith("entry_svip_") -> {
        val lvl = giftId.removePrefix("entry_svip_").toIntOrNull()?.coerceIn(1, SvipSystem.MAX_SVIP_LEVEL) ?: 1
        EntryPattiCategory.SVIP to lvl
      }
      giftId.startsWith("entry_cp_") -> {
        val lvl = giftId.removePrefix("entry_cp_").toIntOrNull()?.coerceIn(1, MAX_CP_LEVEL) ?: 1
        EntryPattiCategory.CP to lvl
      }
      giftId.startsWith("entry_lv_") -> {
        val lvl = giftId.removePrefix("entry_lv_").toIntOrNull()?.coerceIn(1, 120) ?: 1
        EntryPattiCategory.LEVEL to lvl
      }
      else -> null
    }
  }

  fun resolvedCpEntryVideo(
    cpLevel: Int,
    configs: Map<Int, CpLevelTierConfig>,
    equippedLevel: Long = -1L,
  ): Pair<CpLevelTierSpec, String>? {
    if (equippedLevel == 0L || cpLevel <= 0) return null
    val capped = cpLevel.coerceIn(1, MAX_CP_LEVEL)
    if (equippedLevel in 1L..capped.toLong()) {
      val spec = cpTierForLevel(equippedLevel.toInt())
      val url = configs[spec.cpLevel]?.entryVideoUrl?.trim().orEmpty()
      if (url.isNotBlank()) return spec to url
    }
    for (tier in unlockedCpTiersForLevel(capped).asReversed()) {
      val url = configs[tier.cpLevel]?.entryVideoUrl?.trim().orEmpty()
      if (url.isNotBlank()) return tier to url
    }
    return null
  }

  /**
   * Computes CP Level (1..20) from mutual Gift XP and Animation Aura Tier from both Gift Level & Bond Age (days).
   */
  fun cpLevelInfoFor(
    cpXp: Long,
    acceptedAtMs: Long,
    nowMs: Long = System.currentTimeMillis(),
  ): CpLevelInfo {
    val safeXp = cpXp.coerceAtLeast(0L)
    var level = 1
    while (level < MAX_CP_LEVEL && safeXp >= cpLevelThresholds[level + 1]) {
      level++
    }
    val thresholdStart = cpLevelThresholds[level]
    val thresholdNext = if (level >= MAX_CP_LEVEL) thresholdStart else cpLevelThresholds[level + 1]
    val stepCost = if (level >= MAX_CP_LEVEL) 1L else (thresholdNext - thresholdStart).coerceAtLeast(1L)
    val xpIntoLevel = (safeXp - thresholdStart).coerceAtLeast(0L)
    val progress = if (level >= MAX_CP_LEVEL) 1f else (xpIntoLevel.toFloat() / stepCost.toFloat()).coerceIn(0f, 1f)
    val remainingXp = if (level >= MAX_CP_LEVEL) 0L else (thresholdNext - safeXp).coerceAtLeast(0L)

    val ageDays = if (acceptedAtMs > 0L && nowMs >= acceptedAtMs) {
      ((nowMs - acceptedAtMs) / 86_400_000L).coerceAtLeast(0L)
    } else {
      0L
    }
    val ageLabel = when {
      ageDays <= 0L -> "आज जुड़े (1 दिन)"
      ageDays == 1L -> "1 दिन साथ"
      ageDays < 30L -> "$ageDays दिन साथ"
      ageDays < 365L -> "${ageDays / 30L} माह ${ageDays % 30L} दिन"
      else -> "${ageDays / 365L} वर्ष ${(ageDays % 365L) / 30L} माह"
    }

    val tierSpec = cpTierForLevel(level)
    val title = tierSpec.titleHindi

    // Both CP Gift Level (1..20) AND bond longevity (older bond = richer seat aura!) boost the visual aura tier (1..5)
    val maturityScore = level + (ageDays / 3L).toInt()
    val (auraTier, auraLabel, primaryColor, secondaryColor) = when {
      level >= 17 || maturityScore >= 24 || ageDays >= 90L -> QuadAura(
        5,
        "दिव्य नक्षत्र बंधन",
        Color(0xFFFFD54F),
        Color(0xFF00E5FF),
      )
      level >= 13 || maturityScore >= 16 || ageDays >= 30L -> QuadAura(
        4,
        "शाही धूमकेतु आभा",
        Color(0xFFFF4D94),
        Color(0xFFFFC107),
      )
      level >= 9 || maturityScore >= 10 || ageDays >= 14L -> QuadAura(
        3,
        "ऑरोरा ऊर्जा धारा",
        Color(0xFF00E5FF),
        Color(0xFFB388FF),
      )
      level >= 5 || maturityScore >= 5 || ageDays >= 3L -> QuadAura(
        2,
        "सुनहरी चिंगारी रिबन",
        Color(0xFFFF6EC7),
        Color(0xFFFFD54F),
      )
      else -> QuadAura(
        1,
        "रेशमी गुलाबी तरंग",
        Color(0xFFFF7EB6),
        Color(0xFFFF9E80),
      )
    }

    return CpLevelInfo(
      level = level,
      title = title,
      progress = progress,
      xpIntoLevel = xpIntoLevel,
      xpForNextLevel = stepCost,
      remainingXp = remainingXp,
      ageDays = ageDays,
      ageLabel = ageLabel,
      auraTier = auraTier,
      auraLabel = auraLabel,
      primaryColor = primaryColor,
      secondaryColor = secondaryColor,
    )
  }

  /**
   * Computes CP XP and Sender ID HP increments for a gift transaction:
   * - Other/non-CP gifts: advance neither CP XP nor ID HP (`cpXpDelta = 0, senderIdHpDelta = 0`).
   * - CP gifts (`LUCKY_CP_CATEGORY`) sent to an accepted CP partner: advance ONLY CP XP (`cpXpDelta = gain, senderIdHpDelta = 0`).
   * - Sender ID HP (`users/{uid}.hp`) advances strictly from Rocket Blast HP rewards (`rewardHp`), so ID level
   *   never jumps automatically on gift send and advances only after accumulating required Rocket HP.
   */
  fun computeGiftProgressionDelta(
    giftCategory: String,
    totalCost: Long,
    hasAcceptedCpPair: Boolean,
  ): GiftProgressionDelta {
    if (totalCost <= 0L) {
      return GiftProgressionDelta(cpXpDelta = 0L, senderIdHpDelta = 0L)
    }
    val gain = totalCost.coerceAtLeast(10L)
    val isCpGift = SwarCatalogDefaults.isCpLuckyGiftCategory(giftCategory)
    return if (isCpGift && hasAcceptedCpPair) {
      GiftProgressionDelta(cpXpDelta = gain, senderIdHpDelta = 0L)
    } else {
      GiftProgressionDelta(cpXpDelta = 0L, senderIdHpDelta = 0L)
    }
  }

  const val GIFT_DIAMOND_USER_PERCENT: Long = 30L
  const val GIFT_SYSTEM_CUT_PERCENT: Long = 70L

  /**
   * Computes the 30% Recipient Diamond / 70% System Cut split when a user sends a gift to another user.
   * Self-gifts and "all" room broadcasts do not mint diamonds so users cannot farm coins on themselves.
   */
  fun computeGiftDiamondSplit(
    totalCost: Long,
    hasDistinctRecipient: Boolean,
  ): GiftDiamondSplit {
    val safeCost = totalCost.coerceAtLeast(0L)
    if (!hasDistinctRecipient || safeCost <= 0L) {
      return GiftDiamondSplit(
        totalGiftCoins = safeCost,
        recipientDiamonds = 0L,
        systemCutCoins = safeCost,
      )
    }
    val userDiamonds = ((safeCost * GIFT_DIAMOND_USER_PERCENT) / 100L).coerceAtLeast(0L)
    val systemCut = (safeCost - userDiamonds).coerceAtLeast(0L)
    return GiftDiamondSplit(
      totalGiftCoins = safeCost,
      recipientDiamonds = userDiamonds,
      systemCutCoins = systemCut,
    )
  }

  /**
   * Converts user-owned Diamonds into Coins at 1 💎 = 1 🪙 in the Store.
   */
  fun computeDiamondToCoinExchange(
    currentDiamonds: Long,
    currentCoins: Long,
    requestedDiamonds: Long,
  ): DiamondExchangeResult {
    val safeDiamonds = currentDiamonds.coerceAtLeast(0L)
    val safeCoins = currentCoins.coerceAtLeast(0L)
    val safeRequested = requestedDiamonds.coerceAtLeast(0L).coerceAtMost(safeDiamonds)
    val nextDiamonds = (safeDiamonds - safeRequested).coerceAtLeast(0L)
    val nextCoins = (safeCoins + safeRequested).coerceAtMost(999_999_999_999L)
    val creditedCoins = (nextCoins - safeCoins).coerceAtLeast(0L)
    return DiamondExchangeResult(
      exchangedDiamonds = safeRequested,
      addedCoins = creditedCoins,
      remainingDiamonds = nextDiamonds,
      nextCoins = nextCoins,
    )
  }

  private val emailLikePattern = Regex(
    """(?i)([a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,})|(gmail\.com|googlemail\.com|yahoo\.com|outlook\.com|hotmail\.com)""",
  )

  /**
   * Ensures raw email or Gmail addresses never leak into public UI labels, room cards, or profiles.
   */
  fun sanitizePublicDisplayName(raw: String, fallback: String = "Swar User"): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return fallback
    if (trimmed.contains("@") || emailLikePattern.containsMatchIn(trimmed)) return fallback
    return trimmed
  }

  /**
   * Builds a clean non-PII room identifier label for Lobby room cards.
   */
  fun publicRoomIdLabel(roomCode: String, roomId: String): String {
    val cleanCode = roomCode.trim()
    if (cleanCode.isNotBlank()) return "ID: $cleanCode"
    val digits = roomId.filter { it.isDigit() }.takeLast(6)
    return if (digits.isNotBlank()) "ID: $digits" else "ID: ${roomId.take(6).ifBlank { "—" }}"
  }

  private data class QuadAura(
    val tier: Int,
    val label: String,
    val primary: Color,
    val secondary: Color,
  )
}
