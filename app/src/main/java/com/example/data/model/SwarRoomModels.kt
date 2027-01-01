package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val handle: String = "",
  val avatarUrl: String = "",
  val bio: String = "",
  val gender: String = "male",
  val clubTag: String = "SWAR",
  val coins: Long = 1000L,
  val diamonds: Long = 0L,
  val lastDiamondGiftEventId: String = "",
  val hp: Long = 0L,
  val equippedFrameLevel: Long = -1L,
  val equippedTypingLevel: Long = -1L,
  val equippedEntryVideoLevel: Long = -1L,
  val equippedCpFrameLevel: Long = -1L,
  val equippedCpTypingLevel: Long = -1L,
  val equippedCpEntryVideoLevel: Long = -1L,
  val equippedCpCollisionLevel: Long = -1L,
  val awardedRocketFrames: Map<String, String> = emptyMap(),
  val equippedRocketFrameLevel: Long = 0L,
  val svipLevel: Long = 0L,
  val svipCycleRechargeInr: Long = 0L,
  val svipCycleStartMs: Long = 0L,
  val svipCycleEndMs: Long = 0L,
  val svipTotalRechargeInr: Long = 0L,
  val svipClaimedRewardLevel: Long = 0L,
  val svipClaimedRewardCycleMs: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class VoiceRoom(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val ownerName: String = "",
  val ownerAvatarUrl: String = "",
  val title: String = "",
  val roomCode: String = "",
  val category: String = "लोकप्रिय",
  val coverUrl: String = "",
  val backgroundTheme: String = "stadium",
  val themeBackgroundUrl: String = "",
  val clubTag: String = "SWAR",
  val welcomeNotice: String = "SwarRoom में आपका स्वागत है। कृपया एक दूसरे का सम्मान करें और सभ्य तरीके से चैट करें।",
  val seatCount: Long = 20L,
  val managerUids: List<String> = emptyList(),
  @get:PropertyName("isPinLocked") @field:PropertyName("isPinLocked") val isPinLocked: Boolean = false,
  val roomPin: String = "",
  val listenerCount: Long = 1L,
  @get:PropertyName("isLive") @field:PropertyName("isLive") val isLive: Boolean = true,
  @get:PropertyName("isPublic") @field:PropertyName("isPublic") val isPublic: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class RoomSeat(
  @DocumentId val id: String = "",
  val roomId: String = "",
  val roomOwnerId: String = "",
  @get:PropertyName("isRoomPublic") @field:PropertyName("isRoomPublic") val isRoomPublic: Boolean = true,
  val seatIndex: Long = 0L,
  val occupantUid: String = "",
  val occupantName: String = "",
  val occupantAvatarUrl: String = "",
  @get:PropertyName("isLocked") @field:PropertyName("isLocked") val isLocked: Boolean = false,
  @get:PropertyName("isMuted") @field:PropertyName("isMuted") val isMuted: Boolean = false,
  @get:PropertyName("isSpeaking") @field:PropertyName("isSpeaking") val isSpeaking: Boolean = false,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class RoomMessage(
  @DocumentId val id: String = "",
  val roomId: String = "",
  val roomOwnerId: String = "",
  @get:PropertyName("isRoomPublic") @field:PropertyName("isRoomPublic") val isRoomPublic: Boolean = true,
  val senderUid: String = "",
  val senderName: String = "",
  val senderAvatarUrl: String = "",
  val text: String = "",
  val messageType: String = "text",
  val badgeTag: String = "",
  val emojiId: String = "",
  val emojiImageUrl: String = "",
  val emojiSymbol: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class Conversation(
  @DocumentId val id: String = "",
  val participantUids: List<String> = emptyList(),
  val participantNames: Map<String, String> = emptyMap(),
  val participantAvatars: Map<String, String> = emptyMap(),
  val lastMessage: String = "",
  val lastSenderUid: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class DirectMessage(
  @DocumentId val id: String = "",
  val conversationId: String = "",
  val participantUids: List<String> = emptyList(),
  val senderUid: String = "",
  val senderName: String = "",
  val text: String = "",
  val mediaUrl: String = "",
  val mediaType: String = "text",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class MomentPost(
  @DocumentId val id: String = "",
  val authorUid: String = "",
  val authorName: String = "",
  val authorAvatarUrl: String = "",
  val caption: String = "",
  val mediaUrl: String = "",
  val mediaType: String = "image",
  @get:PropertyName("isPublic") @field:PropertyName("isPublic") val isPublic: Boolean = true,
  val likesCount: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class EmojiCatalogItem(
  @DocumentId val id: String = "",
  val createdByUid: String = "",
  val label: String = "",
  val category: String = "ट्रेंडिंग",
  val symbol: String = "",
  val imageUrl: String = "",
  @get:PropertyName("isActive") @field:PropertyName("isActive") val isActive: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class GiftCatalogItem(
  @DocumentId val id: String = "",
  val createdByUid: String = "",
  val name: String = "",
  val category: String = "हॉट",
  val emoji: String = "🎁",
  val thumbnailUrl: String = "",
  val mediaUrl: String = "",
  val mediaType: String = "emoji",
  val coinCost: Long = 10L,
  @get:PropertyName("isActive") @field:PropertyName("isActive") val isActive: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class GiftEvent(
  @DocumentId val id: String = "",
  val roomId: String = "",
  val roomTitle: String = "",
  val senderUid: String = "",
  val senderName: String = "",
  val senderAvatarUrl: String = "",
  val recipientUid: String = "",
  val recipientName: String = "",
  val giftId: String = "",
  val giftName: String = "",
  val giftEmoji: String = "🎁",
  val giftMediaUrl: String = "",
  val giftMediaType: String = "emoji",
  val coinCost: Long = 0L,
  val quantity: Long = 1L,
  val diamondsAwarded: Long = 0L,
  val systemCutCoins: Long = 0L,
  @get:PropertyName("isPublic") @field:PropertyName("isPublic") val isPublic: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@androidx.annotation.Keep
data class GiftDiamondSplit(
  val totalGiftCoins: Long = 0L,
  val recipientDiamonds: Long = 0L,
  val systemCutCoins: Long = 0L,
)

@androidx.annotation.Keep
data class DiamondExchangeResult(
  val exchangedDiamonds: Long = 0L,
  val addedCoins: Long = 0L,
  val remainingDiamonds: Long = 0L,
  val nextCoins: Long = 0L,
)

@androidx.annotation.Keep
data class ReceivedGiftMedalSummary(
  val key: String = "",
  val giftId: String = "",
  val giftName: String = "",
  val giftEmoji: String = "🎁",
  val giftMediaUrl: String = "",
  val giftMediaType: String = "emoji",
  val unitCoinCost: Long = 0L,
  val totalQuantity: Long = 0L,
  val totalCoinValue: Long = 0L,
  val senderCount: Int = 0,
  val latestSenderName: String = "",
  val latestReceivedAtMs: Long = 0L,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class LevelTierConfig(
  @DocumentId val id: String = "",
  val badgeLevel: Long = 1L,
  val entryVideoUrl: String = "",
  val avatarFrameUrl: String = "",
  val rewardCoins: Long = 0L,
  val profileBadgeUrl: String = "",
  val typingBannerUrl: String = "",
  val updatedByUid: String = "",
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class LevelRewardClaim(
  @DocumentId val id: String = "",
  val userId: String = "",
  val badgeLevel: Long = 1L,
  val coinsGranted: Long = 0L,
  @ServerTimestamp val claimedAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class CpLevelTierConfig(
  @DocumentId val id: String = "",
  val cpLevel: Long = 1L,
  val entryVideoUrl: String = "",
  val avatarFrameUrl: String = "",
  val typingBannerUrl: String = "",
  val badgeUrl: String = "",
  val seatCollisionUrl: String = "",
  val collisionStyle: String = "heart_clash",
  val rewardCoins: Long = 0L,
  val updatedByUid: String = "",
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class SvipTierConfig(
  @DocumentId val id: String = "",
  val svipLevel: Long = 1L,
  val avatarFrameUrl: String = "",
  val badgeUrl: String = "",
  val rewardCoins: Long = 0L,
  val updatedByUid: String = "",
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class RoomPresenceMember(
  @DocumentId val id: String = "",
  val userId: String = "",
  val roomId: String = "",
  val roomOwnerId: String = "",
  @get:PropertyName("isRoomPublic") @field:PropertyName("isRoomPublic") val isRoomPublic: Boolean = true,
  val displayName: String = "",
  val avatarUrl: String = "",
  val clubTag: String = "",
  @ServerTimestamp val joinedAt: Timestamp? = null,
  @ServerTimestamp val lastSeenAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class AppUpdateConfig(
  @DocumentId val id: String = "",
  val githubRepoUrl: String = "",
  val updatedByUid: String = "",
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class UserAuditProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val numericId: String = "",
  val userEmail: String = "",
  val displayName: String = "",
  val avatarUrl: String = "",
  val dobIso: String = "",
  val ageYears: Long = 0L,
  val locationLabel: String = "",
  val locationLat: Double = 0.0,
  val locationLng: Double = 0.0,
  val locationStatus: String = "pending",
  @get:PropertyName("termsAccepted") @field:PropertyName("termsAccepted") val termsAccepted: Boolean = false,
  @get:PropertyName("onboardingCompleted") @field:PropertyName("onboardingCompleted") val onboardingCompleted: Boolean = false,
  @get:PropertyName("isBlockedByAdmin") @field:PropertyName("isBlockedByAdmin") val isBlockedByAdmin: Boolean = false,
  @ServerTimestamp val firstLoginAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class UserActivityLog(
  @DocumentId val id: String = "",
  val userId: String = "",
  val numericId: String = "",
  val userEmail: String = "",
  val userName: String = "",
  val userAvatarUrl: String = "",
  val activityType: String = "room_visit",
  val roomId: String = "",
  val roomTitle: String = "",
  val roomCode: String = "",
  val conversationId: String = "",
  val targetUid: String = "",
  val targetNumericId: String = "",
  val targetName: String = "",
  val textContent: String = "",
  val mediaUrl: String = "",
  val dateKey: String = "",
  val enteredAtMs: Long = 0L,
  val exitedAtMs: Long = 0L,
  val durationSeconds: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  val expiresAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class RoomKickLog(
  @DocumentId val id: String = "",
  val roomId: String = "",
  val roomOwnerId: String = "",
  @get:PropertyName("isRoomPublic") @field:PropertyName("isRoomPublic") val isRoomPublic: Boolean = true,
  val actorUid: String = "",
  val actorNumericId: String = "",
  val actorName: String = "",
  val actorAvatarUrl: String = "",
  val actorRole: String = "owner",
  val targetUid: String = "",
  val targetNumericId: String = "",
  val targetName: String = "",
  val targetAvatarUrl: String = "",
  val reason: String = "",
  val kickedAtMs: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class NumericIdLookup(
  @DocumentId val id: String = "",
  val userId: String = "",
  val numericId: String = "",
  val displayName: String = "",
  val avatarUrl: String = "",
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class EmailAccountLock(
  @DocumentId val id: String = "",
  val normalizedEmail: String = "",
  val primaryUid: String = "",
  val activeUid: String = "",
  val knownUids: List<String> = emptyList(),
  val numericId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class BlockedUserRecord(
  @DocumentId val id: String = "",
  val blockerUid: String = "",
  val blockedUid: String = "",
  val blockedName: String = "",
  val blockedAvatarUrl: String = "",
  val blockedNumericId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@androidx.annotation.Keep
data class AdminCoinGrantSummary(
  val targetUid: String = "",
  val numericId: String = "",
  val displayName: String = "",
  val avatarUrl: String = "",
  val previousCoins: Long = 0L,
  val addedCoins: Long = 0L,
  val newBalance: Long = 0L,
  val currentHp: Long = 0L,
  val currentLevel: Int = 1,
  val svipLevel: Int = 0,
  val svipCycleRechargeInr: Long = 0L,
  val addedInr: Long = 0L,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class SvipRechargeRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val numericId: String = "",
  val displayName: String = "",
  val amountInr: Long = 0L,
  val bonusCoinsGranted: Long = 0L,
  val previousSvipLevel: Long = 0L,
  val newSvipLevel: Long = 0L,
  val cycleStartMs: Long = 0L,
  val cycleEndMs: Long = 0L,
  val actorUid: String = "",
  val note: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@androidx.annotation.Keep
data class AdminLevelUpdateSummary(
  val targetUid: String = "",
  val numericId: String = "",
  val displayName: String = "",
  val avatarUrl: String = "",
  val previousHp: Long = 0L,
  val previousLevel: Int = 1,
  val newHp: Long = 0L,
  val newLevel: Int = 1,
)

@androidx.annotation.Keep
data class AdminTestResetSummary(
  val deletedUsersCount: Int = 0,
  val deletedAuditProfilesCount: Int = 0,
  val deletedRoomsCount: Int = 0,
  val deletedSubDocsAndChatsCount: Int = 0,
  val preservedCatalogsIntact: Boolean = true,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class CpRelationship(
  @DocumentId val id: String = "",
  val memberUids: List<String> = emptyList(),
  val memberNumericIds: Map<String, String> = emptyMap(),
  val memberNames: Map<String, String> = emptyMap(),
  val memberAvatars: Map<String, String> = emptyMap(),
  val requesterUid: String = "",
  val recipientUid: String = "",
  val status: String = "pending",
  val cpXp: Long = 0L,
  val totalGiftsCount: Long = 0L,
  val bondTitle: String = "बेस्ट फ्रेंड",
  val acceptedAtMs: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun partnerUidFor(myUid: String): String {
    return memberUids.firstOrNull { it != myUid }.orEmpty()
  }

  fun partnerNameFor(myUid: String): String {
    val pUid = partnerUidFor(myUid)
    return memberNames[pUid].orEmpty().ifBlank { "पार्टनर" }
  }

  fun partnerAvatarFor(myUid: String): String {
    val pUid = partnerUidFor(myUid)
    return memberAvatars[pUid].orEmpty()
  }

  fun partnerNumericIdFor(myUid: String): String {
    val pUid = partnerUidFor(myUid)
    return memberNumericIds[pUid].orEmpty().ifBlank {
      if (pUid.isNotBlank()) SwarUserIdentity.numericIdForUid(pUid) else ""
    }
  }

  fun numericIdForMember(uid: String): String {
    return memberNumericIds[uid].orEmpty().ifBlank {
      if (uid.isNotBlank()) SwarUserIdentity.numericIdForUid(uid) else ""
    }
  }
}

@androidx.annotation.Keep
@IgnoreExtraProperties
data class RoomRocketState(
  @DocumentId val id: String = "",
  val roomId: String = "",
  val roomOwnerId: String = "",
  @get:PropertyName("isRoomPublic") @field:PropertyName("isRoomPublic") val isRoomPublic: Boolean = true,
  val rocketLevel: Int = 1,
  val currentCoins: Long = 0L,
  val targetCoins: Long = 1_063_040L,
  val contributors: Map<String, Long> = emptyMap(),
  val contributorNames: Map<String, String> = emptyMap(),
  val contributorAvatars: Map<String, String> = emptyMap(),
  val lastLaunchId: String = "",
  val cycleStartAtMs: Long = 0L,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class RocketLaunchEvent(
  @DocumentId val id: String = "",
  val roomId: String = "",
  val roomTitle: String = "",
  val launcherUid: String = "",
  val rocketLevel: Int = 1,
  val targetCoins: Long = 1_063_040L,
  val totalRewardCoins: Long = 28_000L,
  val totalRewardHp: Long = 2_000L,
  val winnerUids: List<String> = emptyList(),
  val winnerNames: Map<String, String> = emptyMap(),
  val winnerAvatars: Map<String, String> = emptyMap(),
  val winnerContributions: Map<String, Long> = emptyMap(),
  val winnerRewardCoins: Map<String, Long> = emptyMap(),
  val winnerRewardHp: Map<String, Long> = emptyMap(),
  val claimedUids: List<String> = emptyList(),
  val rewardFrameUrl: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class RocketTierConfig(
  @DocumentId val id: String = "",
  val rocketLevel: Long = 1L,
  val avatarFrameUrl: String = "",
  val updatedByUid: String = "",
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class RechargeScreenshotReceipt(
  @DocumentId val id: String = "",
  val userId: String = "",
  val numericId: String = "",
  val displayName: String = "",
  val userEmail: String = "",
  val avatarUrl: String = "",
  val screenshotUrl: String = "",
  val packId: String = "",
  val packLabel: String = "",
  val note: String = "",
  val status: String = "pending",
  val creditedByUid: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

object SwarCatalogDefaults {
  const val LUCKY_CP_CATEGORY = "लकी"
  const val LOVE_CP_EMOJI_CATEGORY = "प्यार"
  val emojiCategories = listOf("ट्रेंडिंग", "मस्ती", LOVE_CP_EMOJI_CATEGORY, "प्रतिक्रिया")
  val giftCategories = listOf("हॉट", "लग्ज़री", "वीडियो VIP", LUCKY_CP_CATEGORY)

  fun isCpLuckyGiftCategory(category: String): Boolean {
    val clean = category.trim()
    return clean == LUCKY_CP_CATEGORY ||
      clean.equals("lucky", ignoreCase = true) ||
      clean == "लकी गिफ्ट"
  }

  fun isCpLoveEmojiCategory(category: String): Boolean {
    val clean = category.trim()
    return clean == LOVE_CP_EMOJI_CATEGORY ||
      clean.equals("love", ignoreCase = true) ||
      clean == "प्यार इमोजी"
  }

  val builtInEmojis = listOf(
    EmojiCatalogItem(id = "def_e1", label = "फायर", category = "ट्रेंडिंग", symbol = "🔥"),
    EmojiCatalogItem(id = "def_e2", label = "शानदार", category = "ट्रेंडिंग", symbol = "🤩"),
    EmojiCatalogItem(id = "def_e3", label = "रॉकस्टार", category = "ट्रेंडिंग", symbol = "🤘"),
    EmojiCatalogItem(id = "def_e4", label = "VIP", category = "ट्रेंडिंग", symbol = "💎"),
    EmojiCatalogItem(id = "def_e5", label = "हंसी", category = "मस्ती", symbol = "😂"),
    EmojiCatalogItem(id = "def_e6", label = "डांस", category = "मस्ती", symbol = "💃"),
    EmojiCatalogItem(id = "def_e7", label = "पार्टी", category = "मस्ती", symbol = "🥳"),
    EmojiCatalogItem(id = "def_e8", label = "गाना", category = "मस्ती", symbol = "🎵"),
    EmojiCatalogItem(id = "def_e9", label = "दिल से", category = "प्यार", symbol = "❤️"),
    EmojiCatalogItem(id = "def_e10", label = "गुलाब", category = "प्यार", symbol = "🌹"),
    EmojiCatalogItem(id = "def_e11", label = "प्यारा", category = "प्यार", symbol = "🥰"),
    EmojiCatalogItem(id = "def_e12", label = "चमक", category = "प्यार", symbol = "💖"),
    EmojiCatalogItem(id = "def_e13", label = "तालियां", category = "प्रतिक्रिया", symbol = "👏"),
    EmojiCatalogItem(id = "def_e14", label = "नमस्ते", category = "प्रतिक्रिया", symbol = "🙏"),
    EmojiCatalogItem(id = "def_e15", label = "सलाम", category = "प्रतिक्रिया", symbol = "🫡"),
    EmojiCatalogItem(id = "def_e16", label = "वाह", category = "प्रतिक्रिया", symbol = "😮"),
  )

  val builtInGifts: List<GiftCatalogItem> = emptyList()

  /**
   * Keeps gift events genuinely received by [targetUid] from another user (excludes self-gifts and "all" broadcasts).
   */
  fun filterReceivedGiftsForUser(
    targetUid: String,
    events: List<GiftEvent>,
  ): List<GiftEvent> {
    val cleanTarget = targetUid.trim()
    if (cleanTarget.isBlank() || cleanTarget.equals("all", ignoreCase = true)) {
      return emptyList()
    }
    return events.filter { ev ->
      ev.recipientUid.trim() == cleanTarget &&
        ev.senderUid.isNotBlank() &&
        ev.senderUid.trim() != cleanTarget
    }
  }

  /**
   * Groups received [GiftEvent] records into per-gift Medal summaries sorted by quantity and value.
   */
  fun aggregateReceivedGiftMedals(
    events: List<GiftEvent>,
    giftCatalog: List<GiftCatalogItem> = emptyList(),
  ): List<ReceivedGiftMedalSummary> {
    if (events.isEmpty()) return emptyList()
    val catalogById = giftCatalog.filter { it.id.isNotBlank() }.associateBy { it.id }
    return events
      .groupBy { ev ->
        ev.giftId.trim().takeIf { it.isNotBlank() && it != "builtin_gift" }
          ?: "${ev.giftName.trim().ifBlank { "गिफ्ट" }}::${ev.giftEmoji.trim()}"
      }
      .map { (key, group) ->
        val sortedByTime = group.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        val latest = sortedByTime.first()
        val totalQty = group.sumOf { it.quantity.coerceAtLeast(1L) }
        val totalValue = group.sumOf { it.coinCost.coerceAtLeast(0L) }
        val unitCost = if (totalQty > 0L && totalValue > 0L) {
          (totalValue / totalQty).coerceAtLeast(1L)
        } else {
          catalogById[latest.giftId]?.coinCost?.coerceAtLeast(0L) ?: 0L
        }
        val catalogItem = catalogById[latest.giftId]
        val resolvedVisualUrl = catalogItem?.thumbnailUrl?.trim()?.takeIf { it.isNotBlank() }
          ?: catalogItem?.takeIf { it.mediaType == "image" && it.mediaUrl.isNotBlank() }?.mediaUrl?.trim()
          ?: group.firstOrNull { it.giftMediaType == "image" && it.giftMediaUrl.isNotBlank() }?.giftMediaUrl?.trim()
          ?: ""
        val senders = group.mapNotNull { ev ->
          ev.senderUid.trim().ifBlank { ev.senderName.trim() }.ifBlank { null }
        }.distinct()
        ReceivedGiftMedalSummary(
          key = key,
          giftId = latest.giftId,
          giftName = latest.giftName.ifBlank { catalogItem?.name.orEmpty().ifBlank { "गिफ्ट" } },
          giftEmoji = latest.giftEmoji.ifBlank { catalogItem?.emoji.orEmpty().ifBlank { "🎁" } },
          giftMediaUrl = resolvedVisualUrl,
          giftMediaType = if (resolvedVisualUrl.isNotBlank()) "image" else latest.giftMediaType.ifBlank { "emoji" },
          unitCoinCost = unitCost,
          totalQuantity = totalQty,
          totalCoinValue = totalValue,
          senderCount = senders.size,
          latestSenderName = latest.senderName.ifBlank { "Swar User" },
          latestReceivedAtMs = latest.createdAt?.toDate()?.time ?: 0L,
        )
      }
      .sortedWith(
        compareByDescending<ReceivedGiftMedalSummary> { it.totalQuantity }
          .thenByDescending { it.totalCoinValue }
          .thenByDescending { it.latestReceivedAtMs }
      )
  }
}

@androidx.annotation.Keep
@IgnoreExtraProperties
data class RechargeAgentRecord(
  val agentUid: String = "",
  val numericId: String = "",
  val displayName: String = "",
  val avatarUrl: String = "",
  val grantedByUid: String = "",
  val role: String = "recharge_agent",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@androidx.annotation.Keep
@IgnoreExtraProperties
data class UserFollowRecord(
  val followerUid: String = "",
  val followedUid: String = "",
  val followedName: String = "",
  val followedAvatarUrl: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)



