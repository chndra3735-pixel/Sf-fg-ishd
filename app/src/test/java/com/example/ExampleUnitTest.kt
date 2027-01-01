package com.example

import com.example.data.model.GiftEvent
import com.example.data.model.RoomMessage
import com.example.data.model.SwarCatalogDefaults
import com.example.data.model.SwarUserIdentity
import com.example.data.repository.AuditDateLocationHelper
import com.example.data.repository.GitHubUpdateChecker
import com.example.data.repository.VideoLinkResolution
import com.example.data.repository.VideoLinkResolver
import com.example.ui.viewmodel.SwarRoomViewModel
import com.google.firebase.Timestamp
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.Date

/**
 * Unit tests for core SwarRoom utilities.
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun numericIdForUid_isAlwaysTenDigitsAndUniquePerUser() {
    val ids = (1..200).map { i -> SwarUserIdentity.numericIdForUid("uid_user_$i") }
    assertTrue(ids.all { it.length == 10 && it.all(Char::isDigit) && it.first() != '0' })
    assertEquals(ids.size, ids.toSet().size)
    assertEquals(
      SwarUserIdentity.numericIdForUid("uid_alpha"),
      SwarUserIdentity.numericIdForUid("uid_alpha"),
    )
  }

  @Test
  fun levelForCoins_calculatesLevelAndProgress() {
    val lvl1 = SwarUserIdentity.levelForCoins(500L)
    assertEquals(1, lvl1.level)
    assertEquals(500f / 829f, lvl1.progress, 0.01f)
    assertEquals(329L, lvl1.nextLevelRemainingCoins)

    val lvl26 = SwarUserIdentity.levelForCoins(247_545L)
    assertEquals(26, lvl26.level)
    assertEquals("गोल्डन वॉइस", lvl26.title)

    assertEquals(10, SwarUserIdentity.levelForCoins(31_149L).level)
    assertEquals(20, SwarUserIdentity.levelForCoins(131_559L).level)
    assertEquals(30, SwarUserIdentity.levelForCoins(321_273L).level)
    assertEquals(40, SwarUserIdentity.levelForCoins(553_283L).level)
    assertEquals(50, SwarUserIdentity.levelForCoins(851_093L).level)
    assertEquals(60, SwarUserIdentity.levelForCoins(1_214_703L).level)
    assertEquals(70, SwarUserIdentity.levelForCoins(1_644_113L).level)
    assertEquals(80, SwarUserIdentity.levelForCoins(2_139_323L).level)
    assertEquals(84, SwarUserIdentity.levelForCoins(2_389_082L).level)
    assertEquals(90, SwarUserIdentity.levelForCoins(2_700_333L).level)
    assertEquals(100, SwarUserIdentity.levelForCoins(3_327_143L).level)
    assertEquals(110, SwarUserIdentity.levelForCoins(4_019_753L).level)
    assertEquals(120, SwarUserIdentity.levelForCoins(4_778_163L).level)

    assertEquals("31,149", SwarUserIdentity.formatIndianNumber(31_149L))
    assertEquals("15,574.5", SwarUserIdentity.formatHalfHp(31_149L))
    assertEquals("2,47,545", SwarUserIdentity.formatIndianNumber(247_545L))
    assertEquals("47,78,163", SwarUserIdentity.formatIndianNumber(4_778_163L))
    assertEquals("23,89,081.5", SwarUserIdentity.formatHalfHp(4_778_163L))
  }

  @Test
  fun builtInGifts_isCompletelyEmptyForFreshLinkSetup() {
    assertTrue(SwarCatalogDefaults.builtInGifts.isEmpty())
  }

  @Test
  fun videoLinkResolver_extractsPinterestMp4AndThumbnailFromEscapedHtml() {
    val sampleHtml = """
      <html>
        <head>
          <meta property="og:image" content="https://i.pinimg.com/736x/ab/cd/ef/thumb.jpg" />
        </head>
        <body>
          <script>
            {"video_list":{"V_360P":{"url":"https:\/\/v1.pinimg.com\/videos\/mc\/360p\/sample.mp4"},"V_720P":{"url":"https:\/\/v1.pinimg.com\/videos\/mc\/720p\/sample.mp4"}}}
          </script>
        </body>
      </html>
    """.trimIndent()

    val res = VideoLinkResolver.extractMediaFromHtml(sampleHtml, "https://www.pinterest.com/pin/12345/")
    assertTrue(res is VideoLinkResolution.Success)
    val ok = res as VideoLinkResolution.Success
    assertEquals("https://v1.pinimg.com/videos/mc/720p/sample.mp4", ok.playableUrl)
    assertEquals("https://i.pinimg.com/736x/ab/cd/ef/thumb.jpg", ok.thumbnailUrl)
    assertFalse(ok.isHlsStream)
  }

  @Test
  fun videoLinkResolver_handlesHlsFallbackAndImageOnlyFailure() {
    val hlsHtml = """
      <html><script>{"hls":{"url":"https://v1.pinimg.com/videos/iht/hls/sample.m3u8"}}</script></html>
    """.trimIndent()
    val hlsRes = VideoLinkResolver.extractMediaFromHtml(hlsHtml, "https://www.pinterest.com/pin/999/")
    assertTrue(hlsRes is VideoLinkResolution.Success)
    assertTrue((hlsRes as VideoLinkResolution.Success).isHlsStream)

    val imageOnlyHtml = """
      <html><head><meta property="og:image" content="https://i.pinimg.com/originals/img.jpg" /></head></html>
    """.trimIndent()
    val failRes = VideoLinkResolver.extractMediaFromHtml(imageOnlyHtml, "https://www.pinterest.com/pin/888/")
    assertTrue(failRes is VideoLinkResolution.Failure)
    assertEquals("https://i.pinimg.com/originals/img.jpg", (failRes as VideoLinkResolution.Failure).fallbackImageUrl)
  }

  @Test
  fun videoLinkResolver_extractsDpImageUrlFromHtml() {
    val html = """
      <html><head><meta content="https:\/\/i.pinimg.com\/736x\/12\/34\/56\/dp.jpg" property="og:image" /></head></html>
    """.trimIndent()
    val dpUrl = VideoLinkResolver.extractImageFromHtml(html)
    assertEquals("https://i.pinimg.com/736x/12/34/56/dp.jpg", dpUrl)
  }

  @Test
  fun videoLinkResolver_buildsInstagramEmbedUrlForReels() {
    assertEquals(
      "https://www.instagram.com/reel/Dfqs1NiPAe3/embed/",
      VideoLinkResolver.instagramEmbedUrl("https://www.instagram.com/reel/Dfqs1NiPAe3/?rpxt=MWE0dmtxcHdlaWNubg=="),
    )
  }

  @Test
  fun videoLinkResolver_extractsInstagramVideoUrlWithEscapedAmpersand() {
    val igHtml = """
      <html><script>{"video_url":"https:\/\/scontent-bom1-2.cdninstagram.com\/v\/reel.mp4?efg=abc\u0026_nc_ht=scontent","display_url":"https:\/\/scontent-bom1-2.cdninstagram.com\/v\/thumb.jpg?stp=dst\u0026ccb=7-5"}</script></html>
    """.trimIndent()
    val res = VideoLinkResolver.extractMediaFromHtml(igHtml, "https://www.instagram.com/reel/Dfqs1NiPAe3/embed/captioned/")
    assertTrue(res is VideoLinkResolution.Success)
    val ok = res as VideoLinkResolution.Success
    assertEquals("https://scontent-bom1-2.cdninstagram.com/v/reel.mp4?efg=abc&_nc_ht=scontent", ok.playableUrl)
    assertEquals("https://scontent-bom1-2.cdninstagram.com/v/thumb.jpg?stp=dst&ccb=7-5", ok.thumbnailUrl)
  }

  @Test
  fun videoLinkResolver_extractsPlayableQualityHdAndFbcdnMp4() {
    val html = """
      <html><script>{"playable_url_quality_hd":"https:\/\/video-bom1-2.xx.fbcdn.net\/v\/t42.1790-2\/clip.mp4?efg=123&#x26;oe=456"}</script></html>
    """.trimIndent()
    val res = VideoLinkResolver.extractMediaFromHtml(html, "https://www.instagram.com/reel/Dfqs1NiPAe3/embed/")
    assertTrue(res is VideoLinkResolution.Success)
    val ok = res as VideoLinkResolution.Success
    assertEquals("https://video-bom1-2.xx.fbcdn.net/v/t42.1790-2/clip.mp4?efg=123&oe=456", ok.playableUrl)
  }

  @Test
  fun videoLinkResolver_handlesShareTextProfileReelsAndSocialPageDetection() {
    val pastedShareText = "ये मज़ेदार रील देखो 👉 https://www.instagram.com/creator_name/reel/Dfqs1NiPAe3/?igsh=abc123!"
    val extracted = VideoLinkResolver.extractFirstHttpUrl(pastedShareText)
    assertEquals("https://www.instagram.com/creator_name/reel/Dfqs1NiPAe3/?igsh=abc123!", extracted)
    assertEquals(
      "https://www.instagram.com/reel/Dfqs1NiPAe3/embed/",
      VideoLinkResolver.instagramEmbedUrl(pastedShareText),
    )
    assertEquals(
      "https://www.instagram.com/reel/Dfqs1NiPAe3/",
      VideoLinkResolver.instagramCanonicalReelUrl(pastedShareText),
    )
    // /share/reel/<token> must not mistake "share" for a username
    assertNull(VideoLinkResolver.instagramEmbedUrl("https://www.instagram.com/share/reel/BAcDef123/"))
    assertTrue(VideoLinkResolver.isSocialOrPageVideoUrl(extracted))
    assertFalse(VideoLinkResolver.isSocialOrPageVideoUrl("https://cdn.example.com/gifts/dragon.mp4?token=1"))
  }

  @Test
  fun levelTiers_coversAllThirteenTiersFromLv1ToLv120() {
    val tiers = SwarUserIdentity.levelTiers
    assertEquals(13, tiers.size)
    assertEquals("LV.1~LV.9", tiers.first().rangeLabel)
    assertEquals("LV.120", tiers.last().rangeLabel)
    assertEquals("LV.50", SwarUserIdentity.tierForLevel(54).badgeLabel)
    assertEquals("LV.110~LV.119", SwarUserIdentity.tierForLevel(115).rangeLabel)
    assertEquals(26, SwarUserIdentity.levelForCoins(247_545L).level)
    assertEquals(120, SwarUserIdentity.levelForCoins(4_778_163L).level)
  }

  @Test
  fun unlockedTiersAndHighestConfiguredEffects_resolveHighestUnlockedReward() {
    val unlockedLv25 = SwarUserIdentity.unlockedTiersForLevel(25)
    assertEquals(listOf(1, 10, 20), unlockedLv25.map { it.badgeLevel })

    val configs = mapOf(
      1 to com.example.data.model.LevelTierConfig(
        badgeLevel = 1L,
        avatarFrameUrl = "https://cdn.example.com/frame_lv1.gif",
        entryVideoUrl = "https://cdn.example.com/entry_lv1.mp4",
        typingBannerUrl = "https://cdn.example.com/patti_lv1.png",
      ),
      20 to com.example.data.model.LevelTierConfig(
        badgeLevel = 20L,
        avatarFrameUrl = "https://cdn.example.com/frame_lv20.webp",
        typingBannerUrl = "https://cdn.example.com/patti_lv20.gif",
      ),
      50 to com.example.data.model.LevelTierConfig(
        badgeLevel = 50L,
        avatarFrameUrl = "https://cdn.example.com/frame_lv50.gif",
        entryVideoUrl = "https://cdn.example.com/entry_lv50.mp4",
        typingBannerUrl = "https://cdn.example.com/patti_lv50.gif",
      ),
    )

    assertEquals(
      "https://cdn.example.com/frame_lv20.webp",
      SwarUserIdentity.highestUnlockedFrameUrl(25, configs),
    )
    // Typing box is exclusively on 30/60/90/120: LV.25 has none even if old config has lv1/lv20
    assertEquals(
      "",
      SwarUserIdentity.highestUnlockedTypingBannerUrl(25, configs),
    )
    // Even with empty configs, built-in Golden Premium Typing Box activates at 30, 60, 90, 120
    assertEquals("builtin://golden_typing_30", SwarUserIdentity.highestUnlockedTypingBannerUrl(30, emptyMap()))
    assertEquals("builtin://golden_typing_60", SwarUserIdentity.highestUnlockedTypingBannerUrl(60, emptyMap()))
    assertEquals("builtin://golden_typing_90", SwarUserIdentity.highestUnlockedTypingBannerUrl(90, emptyMap()))
    assertEquals("builtin://golden_typing_120", SwarUserIdentity.highestUnlockedTypingBannerUrl(120, emptyMap()))
    val entry = SwarUserIdentity.highestUnlockedEntryVideo(25, configs)
    assertNotNull(entry)
    assertEquals(1, entry?.first?.badgeLevel)
    assertEquals("https://cdn.example.com/entry_lv1.mp4", entry?.second)
  }

  @Test
  fun filterLiveRoomMessages_hidesExitedUsersAndOldJoinHistoryOnReentry() {
    val rejoinedAt = 100_000L
    val oldJoinBeforeReentry = RoomMessage(
      id = "m_old",
      senderUid = "u_old",
      senderName = "Old Visitor",
      text = "Old Visitor का कमरे में स्वागत है",
      messageType = "join",
      createdAt = Timestamp(Date(rejoinedAt - 20_000L)),
    )
    val leftUserJoin = RoomMessage(
      id = "m_left",
      senderUid = "u_left",
      senderName = "Gone User",
      text = "Gone User का कमरे में स्वागत है",
      messageType = "join",
      createdAt = Timestamp(Date(rejoinedAt + 2_000L)),
    )
    val liveUserJoin = RoomMessage(
      id = "m_live",
      senderUid = "u_live",
      senderName = "Active Member",
      text = "Active Member का कमरे में स्वागत है",
      messageType = "join",
      createdAt = Timestamp(Date(rejoinedAt + 4_000L)),
    )
    val normalChat = RoomMessage(
      id = "m_chat",
      senderUid = "u_live",
      senderName = "Active Member",
      text = "Hello room!",
      messageType = "text",
      createdAt = Timestamp(Date(rejoinedAt + 5_000L)),
    )

    val filtered = SwarRoomViewModel.filterLiveRoomMessages(
      messages = listOf(oldJoinBeforeReentry, leftUserJoin, liveUserJoin, normalChat),
      blockedUids = emptySet(),
      liveMemberUids = setOf("u_live"),
      roomJoinedAtMs = rejoinedAt,
    )
    assertEquals(listOf("m_live", "m_chat"), filtered.map { it.id })
  }

  @Test
  fun filterLiveRoomMessages_hidesAllPreEntryAndWhileAwayTypingAfterRoomReentry() {
    val firstJoinAt = 100_000L
    val rejoinedAt = 200_000L
    val myUid = "u_me"
    val partnerUid = "u_partner"

    val visit1PartnerText = RoomMessage(
      id = "m_v1_partner_text",
      senderUid = partnerUid,
      senderName = "Seated Partner",
      text = "Visit 1 typing before leave",
      messageType = "text",
      createdAt = Timestamp(Date(firstJoinAt + 5_000L)),
    )
    val visit1OwnText = RoomMessage(
      id = "m_v1_own_text",
      senderUid = myUid,
      senderName = "Me",
      text = "My own message from before leaving",
      messageType = "text",
      createdAt = Timestamp(Date(firstJoinAt + 8_000L)),
    )
    val whileAwayPartnerEmoji = RoomMessage(
      id = "m_away_emoji",
      senderUid = partnerUid,
      senderName = "Seated Partner",
      text = "❤️ दिल",
      messageType = "emoji",
      createdAt = Timestamp(Date(rejoinedAt - 10_000L)),
    )
    val whileAwayPartnerGift = RoomMessage(
      id = "m_away_gift",
      senderUid = partnerUid,
      senderName = "Seated Partner",
      text = "Sent Rose",
      messageType = "gift",
      createdAt = Timestamp(Date(rejoinedAt - 5_000L)),
    )
    val oneMsBeforeReentryText = RoomMessage(
      id = "m_away_1ms",
      senderUid = partnerUid,
      senderName = "Seated Partner",
      text = "Typed 1ms before reentry",
      messageType = "text",
      createdAt = Timestamp(Date(rejoinedAt - 1L)),
    )
    val unconfirmedTimestampText = RoomMessage(
      id = "m_null_ts",
      senderUid = partnerUid,
      senderName = "Seated Partner",
      text = "Server timestamp pending from old message",
      messageType = "text",
      createdAt = null,
    )
    val freshLiveTextAfterReentry = RoomMessage(
      id = "m_v2_live_text",
      senderUid = partnerUid,
      senderName = "Seated Partner",
      text = "Fresh live typing after reentry",
      messageType = "text",
      createdAt = Timestamp(Date(rejoinedAt + 2_000L)),
    )
    val ownPendingLocalWrite = RoomMessage(
      id = "m_v2_pending_local",
      senderUid = myUid,
      senderName = "Me",
      text = "Instant own typing",
      messageType = "text",
      createdAt = null,
    )

    val allMessages = listOf(
      visit1PartnerText,
      visit1OwnText,
      whileAwayPartnerEmoji,
      whileAwayPartnerGift,
      oneMsBeforeReentryText,
      unconfirmedTimestampText,
      freshLiveTextAfterReentry,
      ownPendingLocalWrite,
    )

    // Before calibration finishes: stale cache must NOT flash, only current-session pending write is shown
    val beforeCalibration = SwarRoomViewModel.filterLiveRoomMessages(
      messages = allMessages,
      blockedUids = emptySet(),
      liveMemberUids = setOf(myUid, partnerUid),
      roomJoinedAtMs = rejoinedAt,
      pendingWriteIds = setOf("m_v2_pending_local"),
      localJoinedAtMs = rejoinedAt,
      isInitialCacheUnverified = true,
    )
    assertEquals(listOf("m_v2_pending_local"), beforeCalibration.map { it.id })

    // After calibration: all pre-entry & away messages stay hidden; only live post-reentry typing shows
    val afterReentry = SwarRoomViewModel.filterLiveRoomMessages(
      messages = allMessages,
      blockedUids = emptySet(),
      liveMemberUids = setOf(myUid, partnerUid),
      roomJoinedAtMs = rejoinedAt,
      pendingWriteIds = setOf("m_v2_pending_local"),
      localJoinedAtMs = rejoinedAt,
      isInitialCacheUnverified = false,
    )
    assertEquals(
      listOf("m_v2_live_text", "m_v2_pending_local"),
      afterReentry.map { it.id },
    )

    // Meanwhile a partner who NEVER left (joinedAt = firstJoinAt) still sees everything sent since firstJoinAt
    val seatedPartnerView = SwarRoomViewModel.filterLiveRoomMessages(
      messages = allMessages,
      blockedUids = emptySet(),
      liveMemberUids = setOf(myUid, partnerUid),
      roomJoinedAtMs = firstJoinAt,
      pendingWriteIds = emptySet(),
      localJoinedAtMs = firstJoinAt,
      isInitialCacheUnverified = false,
    )
    assertEquals(
      listOf(
        "m_v1_partner_text",
        "m_v1_own_text",
        "m_away_emoji",
        "m_away_gift",
        "m_away_1ms",
        "m_v2_live_text",
      ),
      seatedPartnerView.map { it.id },
    )
  }

  @Test
  fun isTimestampFresh_marksStaleHeartbeatsOfflineAfterThreshold() {
    val now = 1_000_000L
    assertTrue(SwarRoomViewModel.isTimestampFresh(now - 7_000L, now, 25_000L))
    assertFalse(SwarRoomViewModel.isTimestampFresh(now - 30_000L, now, 25_000L))
    assertTrue(SwarRoomViewModel.isTimestampFresh(null, now, 25_000L))
  }

  @Test
  fun githubUpdateChecker_extractsOwnerAndRepoFromAnyLinkOrSlug() {
    assertEquals(
      "chndra/SwarRoom",
      GitHubUpdateChecker.extractRepoSlug("https://github.com/chndra/SwarRoom"),
    )
    assertEquals(
      "chndra/SwarRoom",
      GitHubUpdateChecker.extractRepoSlug("https://github.com/chndra/SwarRoom.git"),
    )
    assertEquals(
      "chndra/SwarRoom",
      GitHubUpdateChecker.extractRepoSlug("Check repo: https://github.com/chndra/SwarRoom/releases/latest"),
    )
    assertEquals(
      "chndra/SwarRoom",
      GitHubUpdateChecker.extractRepoSlug("chndra/SwarRoom"),
    )
    assertNull(GitHubUpdateChecker.extractRepoSlug("https://github.com/owner/repo"))
    assertNull(GitHubUpdateChecker.extractRepoSlug("not-a-repo"))
  }

  @Test
  fun githubUpdateChecker_comparesReleaseVersionsNumerically() {
    assertTrue(GitHubUpdateChecker.isNewerVersion("v1.0.10", "1.0.2", 2))
    assertTrue(GitHubUpdateChecker.isNewerVersion("v1.0.6", "1.0", 5))
    assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0.5", "1.0.5", 5))
    assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0.5", "1.0", 5))
    assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0.3", "1.0.8", 8))
  }

  @Test
  fun shouldPlayRoomGiftEvent_deliversInRoomRegardlessOfServerDelayOrClockSkewAndBlocksAfterExit() {
    val deviceClockJoinedAtMs = 2_000_000L
    // Simulate receiver device clock running 45 seconds ahead of Firestore server clock
    val serverClockOffsetMs = -45_000L
    val serverJoinApproxMs = deviceClockJoinedAtMs + serverClockOffsetMs

    val liveGiftInRoom = GiftEvent(
      id = "evt_live_1",
      roomId = "room_alpha",
      createdAt = Timestamp(Date(serverJoinApproxMs + 1_000L)),
    )
    val delayedGiftInRoom = GiftEvent(
      id = "evt_delayed_2",
      roomId = "room_alpha",
      createdAt = Timestamp(Date(deviceClockJoinedAtMs - 180_000L)),
    )
    val ancientGiftFromBeforeJoin = GiftEvent(
      id = "evt_old_history",
      roomId = "room_alpha",
      createdAt = Timestamp(Date(serverJoinApproxMs - 120_000L)),
    )
    val otherRoomGift = GiftEvent(
      id = "evt_other_room",
      roomId = "room_beta",
      createdAt = Timestamp(Date(serverJoinApproxMs + 2_000L)),
    )

    // Calibrated clock allows gift on initial snapshot even when receiver phone clock is 45s ahead
    assertTrue(
      SwarRoomViewModel.shouldPlayRoomGiftEvent(
        event = liveGiftInRoom,
        activeRoomId = "room_alpha",
        joinedAtLocalMs = deviceClockJoinedAtMs,
        serverClockOffsetMs = serverClockOffsetMs,
        hasServerClockCalibration = true,
        isPostInitialRoomSnapshot = false,
      )
    )

    // Once user is inside the room (post-initial snapshot), NO gift in active room is dropped regardless of delay/skew
    assertTrue(
      SwarRoomViewModel.shouldPlayRoomGiftEvent(
        event = delayedGiftInRoom,
        activeRoomId = "room_alpha",
        joinedAtLocalMs = deviceClockJoinedAtMs,
        serverClockOffsetMs = serverClockOffsetMs,
        hasServerClockCalibration = true,
        isPostInitialRoomSnapshot = true,
      )
    )

    // Pre-existing historical gift from 2 minutes before join does NOT replay on initial room load
    assertFalse(
      SwarRoomViewModel.shouldPlayRoomGiftEvent(
        event = ancientGiftFromBeforeJoin,
        activeRoomId = "room_alpha",
        joinedAtLocalMs = deviceClockJoinedAtMs,
        serverClockOffsetMs = serverClockOffsetMs,
        hasServerClockCalibration = true,
        isPostInitialRoomSnapshot = false,
      )
    )

    // Other room or exited room (activeRoomId = null) never plays
    assertFalse(
      SwarRoomViewModel.shouldPlayRoomGiftEvent(
        event = otherRoomGift,
        activeRoomId = "room_alpha",
        joinedAtLocalMs = deviceClockJoinedAtMs,
        serverClockOffsetMs = serverClockOffsetMs,
        hasServerClockCalibration = true,
        isPostInitialRoomSnapshot = true,
      )
    )
    assertFalse(
      SwarRoomViewModel.shouldPlayRoomGiftEvent(
        event = liveGiftInRoom,
        activeRoomId = null,
        joinedAtLocalMs = 0L,
        serverClockOffsetMs = serverClockOffsetMs,
        hasServerClockCalibration = true,
        isPostInitialRoomSnapshot = true,
      )
    )
  }

  @Test
  fun auditDateLocationHelper_calculatesAgeAndFormatsDob() {
    val refCal = Calendar.getInstance().apply {
      clear()
      set(2026, Calendar.NOVEMBER, 21, 12, 0, 0)
    }
    val nowMs = refCal.timeInMillis
    assertEquals(26, AuditDateLocationHelper.calculateAgeYears("2000-05-10", nowMs))
    assertEquals(25, AuditDateLocationHelper.calculateAgeYears("2000-12-25", nowMs))
    assertEquals(0, AuditDateLocationHelper.calculateAgeYears("2030-01-01", nowMs))
    assertEquals("10/05/2000", AuditDateLocationHelper.formatDobDisplay("2000-05-10"))
  }

  @Test
  fun auditDateLocationHelper_sevenMonthRetentionAndDurationFormatting() {
    val nowMs = 1_760_000_000_000L
    val sevenMonthsOut = AuditDateLocationHelper.sevenMonthsExpiryTimestamp(nowMs)
    assertTrue(AuditDateLocationHelper.isWithinSevenMonths(sevenMonthsOut, Timestamp(Date(nowMs)), nowMs))

    val expiredTimestamp = Timestamp(Date(nowMs - 1_000L))
    assertFalse(AuditDateLocationHelper.isWithinSevenMonths(expiredTimestamp, null, nowMs))

    val oldCreated = Calendar.getInstance().apply {
      timeInMillis = nowMs
      add(Calendar.MONTH, -8)
    }.time
    assertFalse(AuditDateLocationHelper.isWithinSevenMonths(null, Timestamp(oldCreated), nowMs))

    assertEquals("2 घंटा 15 मिनट", AuditDateLocationHelper.formatDurationHindi(2 * 3600L + 15 * 60L))
    assertEquals("45 सेकंड", AuditDateLocationHelper.formatDurationHindi(45L))
    assertTrue(AuditDateLocationHelper.dateKeyFromMillis(nowMs).matches(Regex("""^\d{4}-\d{2}-\d{2}$""")))
  }

  @Test
  fun auditDateLocationHelper_derivesDobFromAgeYears() {
    val refCal = Calendar.getInstance().apply {
      clear()
      set(2026, Calendar.NOVEMBER, 21, 12, 0, 0)
    }
    val nowMs = refCal.timeInMillis
    val derivedDob = AuditDateLocationHelper.dobIsoFromAgeYears(25, nowMs)
    assertEquals("2001-01-01", derivedDob)
    assertEquals(25, AuditDateLocationHelper.calculateAgeYears(derivedDob, nowMs))
  }

  @Test
  fun auditDateLocationHelper_parsesSpaceSlashDashAndCompactDobInputs() {
    val refCal = Calendar.getInstance().apply {
      clear()
      set(2026, Calendar.DECEMBER, 2, 12, 0, 0)
    }
    val nowMs = refCal.timeInMillis

    assertEquals("1996-01-01", AuditDateLocationHelper.parseFlexibleDobToIso("1 1 1996", nowMs))
    assertEquals("1996-01-01", AuditDateLocationHelper.parseFlexibleDobToIso("01/01/1996", nowMs))
    assertEquals("1996-01-01", AuditDateLocationHelper.parseFlexibleDobToIso("1-1-1996", nowMs))
    assertEquals("1996-01-01", AuditDateLocationHelper.parseFlexibleDobToIso("1.1.1996", nowMs))
    assertEquals("1996-01-01", AuditDateLocationHelper.parseFlexibleDobToIso("01011996", nowMs))
    assertEquals("1 1 1996", AuditDateLocationHelper.formatDobSpaceDisplay("1996-01-01"))

    // Reject impossible calendar dates, incomplete years, and future dates
    assertNull(AuditDateLocationHelper.parseFlexibleDobToIso("31 2 1996", nowMs))
    assertNull(AuditDateLocationHelper.parseFlexibleDobToIso("1 13 1996", nowMs))
    assertNull(AuditDateLocationHelper.parseFlexibleDobToIso("1 1 96", nowMs))
    assertNull(AuditDateLocationHelper.parseFlexibleDobToIso("1 1 2030", nowMs))
  }

  @Test
  fun cpPairId_isDeterministicRegardlessOfUidOrder() {
    val ab = SwarUserIdentity.cpPairId("uid_alpha", "uid_zeta")
    val ba = SwarUserIdentity.cpPairId("uid_zeta", "uid_alpha")
    assertEquals(ab, ba)
    assertEquals("cp_uid_alpha_uid_zeta", ab)
  }

  @Test
  fun cpPartnersLookup_matchesAcceptedLinksOnlyAndResolvesPartnerDetails() {
    val numA = SwarUserIdentity.numericIdForUid("u_a")
    val numB = SwarUserIdentity.numericIdForUid("u_b")
    val acceptedPair = com.example.data.model.CpRelationship(
      id = SwarUserIdentity.cpPairId("u_a", "u_b"),
      memberUids = listOf("u_a", "u_b"),
      memberNames = mapOf("u_a" to "रोहित", "u_b" to "प्रिया"),
      memberNumericIds = mapOf("u_a" to numA, "u_b" to numB),
      requesterUid = "u_a",
      recipientUid = "u_b",
      status = "accepted",
      cpXp = 350L,
      totalGiftsCount = 5L,
      acceptedAtMs = 1_700_000_000_000L,
    )
    val pendingOther = com.example.data.model.CpRelationship(
      id = SwarUserIdentity.cpPairId("u_a", "u_c"),
      memberUids = listOf("u_a", "u_c"),
      requesterUid = "u_a",
      recipientUid = "u_c",
      status = "pending",
    )

    val links = listOf(pendingOther, acceptedPair)
    val matchAB = SwarUserIdentity.areAcceptedCpPartners("u_b", "u_a", links)
    assertNotNull(matchAB)
    assertEquals(acceptedPair.id, matchAB?.id)
    assertNull(SwarUserIdentity.areAcceptedCpPartners("u_a", "u_c", links))

    val foundForB = SwarUserIdentity.findAcceptedCpForUser("u_b", links)
    assertNotNull(foundForB)
    assertEquals("u_a", foundForB?.partnerUidFor("u_b"))
    assertEquals("रोहित", foundForB?.partnerNameFor("u_b"))
    assertEquals(numA, foundForB?.partnerNumericIdFor("u_b"))
  }

  @Test
  fun cpLevelInfoFor_scalesLevelWithGiftsAndAuraTierWithBondAge() {
    val now = 2_000_000_000_000L
    val freshDayOne = SwarUserIdentity.cpLevelInfoFor(
      cpXp = 0L,
      acceptedAtMs = now - 3_600_000L,
      nowMs = now,
    )
    assertEquals(1, freshDayOne.level)
    assertEquals(0L, freshDayOne.ageDays)
    assertEquals(1, freshDayOne.auraTier)

    // Main LV.30 HP opens CP Lv.3; +500 XP past Lv.3 threshold stays in Lv.3 toward LV.40 (CP Lv.4)
    val cpLv3Start = SwarUserIdentity.requiredHpForLevel(30)
    val giftedLv3 = SwarUserIdentity.cpLevelInfoFor(
      cpXp = cpLv3Start + 500L,
      acceptedAtMs = now - 3_600_000L,
      nowMs = now,
    )
    assertEquals(3, giftedLv3.level)
    assertEquals(500L, giftedLv3.xpIntoLevel)
    assertEquals(
      SwarUserIdentity.requiredHpForLevel(40) - SwarUserIdentity.requiredHpForLevel(30),
      giftedLv3.xpForNextLevel,
    )

    // Older bond (95 days) upgrades seat animation aura to Tier 5 even at starter XP
    val oldBond = SwarUserIdentity.cpLevelInfoFor(
      cpXp = 50L,
      acceptedAtMs = now - 95L * 86_400_000L,
      nowMs = now,
    )
    assertEquals(95L, oldBond.ageDays)
    assertEquals(5, oldBond.auraTier)
  }

  @Test
  fun isCpLuckyGiftCategory_recognizesLuckyCategoryOnly() {
    assertTrue(SwarCatalogDefaults.isCpLuckyGiftCategory(SwarCatalogDefaults.LUCKY_CP_CATEGORY))
    assertTrue(SwarCatalogDefaults.isCpLuckyGiftCategory("लकी गिफ्ट"))
    assertTrue(SwarCatalogDefaults.isCpLuckyGiftCategory("Lucky"))
    assertFalse(SwarCatalogDefaults.isCpLuckyGiftCategory("हॉट"))
    assertFalse(SwarCatalogDefaults.isCpLuckyGiftCategory("लग्ज़री"))
    assertFalse(SwarCatalogDefaults.isCpLuckyGiftCategory("वीडियो VIP"))
  }

  @Test
  fun deviceMusicScanner_formatDurationClockFormatsZeroMinutesAndHours() {
    assertEquals("--:--", com.example.audio.DeviceMusicScanner.formatDurationClock(0L))
    assertEquals("--:--", com.example.audio.DeviceMusicScanner.formatDurationClock(-500L))
    assertEquals("01:05", com.example.audio.DeviceMusicScanner.formatDurationClock(65_000L))
    assertEquals("1:01:01", com.example.audio.DeviceMusicScanner.formatDurationClock(3_661_000L))
  }

  @Test
  fun rocketTierSpecs_matchExactFiveTierEconomyAndProgression() {
    val t1 = SwarUserIdentity.rocketTierSpec(1)
    assertEquals(1_063_040L, t1.targetCoins)
    assertEquals(2_000L, t1.rewardHp)
    assertEquals(28_000L, t1.rewardCoins)

    val t2 = SwarUserIdentity.rocketTierSpec(2)
    assertEquals(1_900_040L, t2.targetCoins)
    assertEquals(6_000L, t2.rewardHp)
    assertEquals(52_500L, t2.rewardCoins)

    val t3 = SwarUserIdentity.rocketTierSpec(3)
    assertEquals(5_725_640L, t3.targetCoins)
    assertEquals(9_000L, t3.rewardHp)
    assertEquals(175_000L, t3.rewardCoins)

    val t4 = SwarUserIdentity.rocketTierSpec(4)
    assertEquals(13_168_972L, t4.targetCoins)
    assertEquals(15_000L, t4.rewardHp)
    assertEquals(700_000L, t4.rewardCoins)

    val t5 = SwarUserIdentity.rocketTierSpec(5)
    assertEquals(30_288_636L, t5.targetCoins)
    assertEquals(24_000L, t5.rewardHp)
    assertEquals(2_450_000L, t5.rewardCoins)

    assertEquals(2, SwarUserIdentity.nextRocketLevel(1))
    assertEquals(5, SwarUserIdentity.nextRocketLevel(4))
    assertEquals(1, SwarUserIdentity.nextRocketLevel(5))
  }

  @Test
  fun computeRocketTop3Distribution_rewardsTopThreeOnlyAndSplitsFairly() {
    // 5 contributors: only top 3 receive rewards; #4 & #5 excluded
    val contributors5 = mapOf(
      "u4" to 90_000L,
      "u1" to 500_000L,
      "u5" to 20_000L,
      "u3" to 200_000L,
      "u2" to 350_000L,
    )
    val names = mapOf("u1" to "पहला", "u2" to "दूसरा", "u3" to "तीसरा", "u4" to "चौथा", "u5" to "पाँचवाँ")
    val winners3 = SwarUserIdentity.computeRocketTop3Distribution(
      contributors = contributors5,
      names = names,
      avatars = emptyMap(),
      rocketLevel = 1,
    )
    assertEquals(listOf("u1", "u2", "u3"), winners3.map { it.uid })
    assertEquals(listOf(1, 2, 3), winners3.map { it.rank })
    assertEquals(28_000L, winners3.sumOf { it.rewardCoins })
    assertEquals(2_000L, winners3.sumOf { it.rewardHp })

    // 2 partners on LV.1 -> exact 50-50 split (14,000 coins & 1,000 HP each)
    val winners2 = SwarUserIdentity.computeRocketTop3Distribution(
      contributors = mapOf("a" to 700_000L, "b" to 363_040L),
      names = mapOf("a" to "ए", "b" to "बी"),
      avatars = emptyMap(),
      rocketLevel = 1,
    )
    assertEquals(2, winners2.size)
    assertEquals(14_000L, winners2[0].rewardCoins)
    assertEquals(14_000L, winners2[1].rewardCoins)
    assertEquals(1_000L, winners2[0].rewardHp)
    assertEquals(1_000L, winners2[1].rewardHp)
  }

  @Test
  fun effectiveHpForProfile_preservesHigherEarnedHpOverLowerWalletCoins() {
    val spentCoinsHighHp = com.example.data.model.UserProfile(
      userId = "u_hp",
      coins = 500L,
      hp = 31_149L,
    )
    assertEquals(31_149L, SwarUserIdentity.effectiveHpForProfile(spentCoinsHighHp))
    val info = SwarUserIdentity.levelForProfile(spentCoinsHighHp)
    assertEquals(10, info.level)
    assertEquals(31_149L, info.currentHp)
    assertEquals(31_149L, info.currentLevelFloorHp)
    assertEquals(38_229L, info.nextLevelTargetHp)
    assertEquals(0L, info.intoLevelHp)
    assertEquals(7_080L, info.levelSpanHp)
    assertEquals(7_080L, info.nextLevelRemainingCoins)
  }

  @Test
  fun audioPublishPolicy_keepsMusicBroadcastingWhenMicIsMutedAndSilencesWhenNoMusic() {
    val unmutedNoMusic = com.example.audio.VoiceAudioEngine.resolveAudioPublishPolicy(
      isSeated = true,
      isMuted = false,
      musicMixingActive = false,
    )
    assertTrue(unmutedNoMusic.clientRoleBroadcaster)
    assertTrue(unmutedNoMusic.publishMicrophoneTrack)
    assertFalse(unmutedNoMusic.muteLocalAudioStream)
    assertEquals(100, unmutedNoMusic.recordingSignalVolume)
    assertTrue(unmutedNoMusic.isMicCapturing)

    val mutedWithMusic = com.example.audio.VoiceAudioEngine.resolveAudioPublishPolicy(
      isSeated = true,
      isMuted = true,
      musicMixingActive = true,
    )
    assertTrue(mutedWithMusic.clientRoleBroadcaster)
    assertTrue(mutedWithMusic.publishMicrophoneTrack)
    assertTrue(mutedWithMusic.enableLocalAudio)
    assertFalse(mutedWithMusic.muteLocalAudioStream)
    assertEquals(0, mutedWithMusic.recordingSignalVolume)
    assertFalse(mutedWithMusic.isMicCapturing)

    val mutedNoMusic = com.example.audio.VoiceAudioEngine.resolveAudioPublishPolicy(
      isSeated = true,
      isMuted = true,
      musicMixingActive = false,
    )
    assertTrue(mutedNoMusic.clientRoleBroadcaster)
    assertFalse(mutedNoMusic.publishMicrophoneTrack)
    assertFalse(mutedNoMusic.enableLocalAudio)
    assertTrue(mutedNoMusic.muteLocalAudioStream)
    assertEquals(0, mutedNoMusic.recordingSignalVolume)
    assertFalse(mutedNoMusic.isMicCapturing)

    val audienceWithMusic = com.example.audio.VoiceAudioEngine.resolveAudioPublishPolicy(
      isSeated = false,
      isMuted = true,
      musicMixingActive = true,
    )
    assertFalse(audienceWithMusic.clientRoleBroadcaster)
    assertTrue(audienceWithMusic.muteLocalAudioStream)
  }

  @Test
  fun isCpLoveEmojiCategory_recognizesLoveCategoryOnly() {
    assertTrue(SwarCatalogDefaults.isCpLoveEmojiCategory(SwarCatalogDefaults.LOVE_CP_EMOJI_CATEGORY))
    assertTrue(SwarCatalogDefaults.isCpLoveEmojiCategory("प्यार"))
    assertTrue(SwarCatalogDefaults.isCpLoveEmojiCategory("Love"))
    assertFalse(SwarCatalogDefaults.isCpLoveEmojiCategory("ट्रेंडिंग"))
    assertFalse(SwarCatalogDefaults.isCpLoveEmojiCategory("मस्ती"))
    assertFalse(SwarCatalogDefaults.isCpLoveEmojiCategory("प्रतिक्रिया"))
  }

  @Test
  fun effectiveHpForProfile_ignoresRechargedWalletCoinsAndGrowsStrictlyFromEarnedHp() {
    assertEquals(0L, SwarUserIdentity.effectiveHpForProfile(null))

    val rechargedZeroHp = com.example.data.model.UserProfile(
      userId = "u_recharged",
      coins = 50_000_000L,
      hp = 0L,
    )
    assertEquals(0L, SwarUserIdentity.effectiveHpForProfile(rechargedZeroHp))
    assertEquals(1, SwarUserIdentity.levelForProfile(rechargedZeroHp).level)

    val rocketLv1EarnedHp = rechargedZeroHp.copy(hp = 2_000L)
    assertEquals(2_000L, SwarUserIdentity.effectiveHpForProfile(rocketLv1EarnedHp))
    assertEquals(
      SwarUserIdentity.levelForCoins(2_000L).level,
      SwarUserIdentity.levelForProfile(rocketLv1EarnedHp).level,
    )
    assertTrue(SwarUserIdentity.levelForProfile(rocketLv1EarnedHp).level < 10)
  }

  @Test
  fun resolvedCosmetics_supportSpecificUnlockedTierPlainAndFallbackOnLevelDecrease() {
    val configs = mapOf(
      1 to com.example.data.model.LevelTierConfig(
        badgeLevel = 1,
        avatarFrameUrl = "https://cdn.example.com/frame_lv1.png",
        typingBannerUrl = "https://cdn.example.com/typing_lv1.png",
        entryVideoUrl = "https://cdn.example.com/entry_lv1.mp4",
      ),
      10 to com.example.data.model.LevelTierConfig(
        badgeLevel = 10,
        avatarFrameUrl = "https://cdn.example.com/frame_lv10.png",
        typingBannerUrl = "https://cdn.example.com/typing_lv10.png",
        entryVideoUrl = "https://cdn.example.com/entry_lv10.mp4",
      ),
      30 to com.example.data.model.LevelTierConfig(
        badgeLevel = 30,
        avatarFrameUrl = "https://cdn.example.com/frame_lv30.png",
        entryVideoUrl = "https://cdn.example.com/entry_lv30.mp4",
      ),
      120 to com.example.data.model.LevelTierConfig(
        badgeLevel = 120,
        avatarFrameUrl = "https://cdn.example.com/frame_lv120.png",
        typingBannerUrl = "https://cdn.example.com/typing_lv120.png",
        entryVideoUrl = "https://cdn.example.com/entry_lv120.mp4",
      ),
    )

    // Auto (-1L) picks highest unlocked (LV.120)
    assertEquals("https://cdn.example.com/frame_lv120.png", SwarUserIdentity.resolvedFrameUrl(120, configs, -1L))
    assertEquals("https://cdn.example.com/typing_lv120.png", SwarUserIdentity.resolvedTypingBannerUrl(120, configs, -1L))
    assertEquals(120, SwarUserIdentity.resolvedEntryVideo(120, configs, -1L)?.first?.badgeLevel)

    // Explicit lower unlocked tier: frame/entry support LV.10, typing box supports LV.30/60/90/120 built-in golden
    assertEquals("https://cdn.example.com/frame_lv10.png", SwarUserIdentity.resolvedFrameUrl(120, configs, 10L))
    assertEquals("builtin://golden_typing_30", SwarUserIdentity.resolvedTypingBannerUrl(120, configs, 30L))
    assertEquals("builtin://golden_typing_60", SwarUserIdentity.resolvedTypingBannerUrl(120, configs, 60L))
    assertEquals("builtin://golden_typing_90", SwarUserIdentity.resolvedTypingBannerUrl(120, configs, 90L))
    // Non-milestone LV.10 typing box request falls back to auto (120) rather than equipping LV.10
    assertEquals("https://cdn.example.com/typing_lv120.png", SwarUserIdentity.resolvedTypingBannerUrl(120, configs, 10L))
    assertEquals("https://cdn.example.com/entry_lv10.mp4", SwarUserIdentity.resolvedEntryVideo(120, configs, 10L)?.second)

    // Plain / unequipped (0L) returns blank/null
    assertEquals("", SwarUserIdentity.resolvedFrameUrl(120, configs, 0L))
    assertEquals("", SwarUserIdentity.resolvedTypingBannerUrl(120, configs, 0L))
    assertNull(SwarUserIdentity.resolvedEntryVideo(120, configs, 0L))

    // If admin lowers user's level from 120 down to 35 while LV.120 was equipped, typing falls back to LV.30 golden
    val downgradedProfile = com.example.data.model.UserProfile(
      userId = "u_cos",
      hp = SwarUserIdentity.requiredHpForLevel(35),
      equippedFrameLevel = 120L,
      equippedTypingLevel = 120L,
      equippedEntryVideoLevel = 120L,
    )
    assertEquals("https://cdn.example.com/frame_lv30.png", SwarUserIdentity.resolvedFrameUrl(downgradedProfile, configs))
    assertEquals("builtin://golden_typing_30", SwarUserIdentity.resolvedTypingBannerUrl(downgradedProfile, configs))
    assertEquals(30, SwarUserIdentity.resolvedEntryVideo(downgradedProfile, configs)?.first?.badgeLevel)
  }

  @Test
  fun localCacheStatsAndLruEviction_boundsDirectoryBytesSafely() {
    assertEquals("512 B", com.example.data.repository.LocalCacheStats.formatBytesReadable(512L))
    assertEquals("2.0 KB", com.example.data.repository.LocalCacheStats.formatBytesReadable(2048L))
    assertEquals("1.5 MB", com.example.data.repository.LocalCacheStats.formatBytesReadable(1_572_864L))

    val tmpDir = kotlin.io.path.createTempDirectory("swar_lru_test").toFile()
    try {
      val f1 = java.io.File(tmpDir, "old.mp4").apply {
        writeBytes(ByteArray(120))
        setLastModified(1_000L)
      }
      val f2 = java.io.File(tmpDir, "mid.mp4").apply {
        writeBytes(ByteArray(120))
        setLastModified(2_000L)
      }
      val f3 = java.io.File(tmpDir, "new.mp4").apply {
        writeBytes(ByteArray(120))
        setLastModified(3_000L)
      }
      com.example.data.repository.LocalMediaCacheManager.enforceLruLimit(tmpDir, maxBytes = 250L)
      assertFalse(f1.exists())
      assertTrue(f2.exists())
      assertTrue(f3.exists())
    } finally {
      tmpDir.deleteRecursively()
    }
  }

  @Test
  fun cpLevelProgression_capsAt20LevelsAndResolvesCosmeticsAndCollision() {
    assertEquals(20, SwarUserIdentity.MAX_CP_LEVEL)
    assertEquals(20, SwarUserIdentity.cpLevelTiers.size)
    assertEquals((1..20).toList(), SwarUserIdentity.cpLevelTiers.map { it.cpLevel })
    assertEquals("CP Lv.1", SwarUserIdentity.cpLevelTiers.first().badgeLabel)
    assertEquals("CP Lv.20", SwarUserIdentity.cpLevelTiers.last().badgeLabel)

    // Verify exact CP XP thresholds aligned with ID 10, 20, 30, ..., 100 milestones:
    // CP Lv.1 = 0, CP Lv.2 = ID LV.20 (1,31,559), ..., CP Lv.10 = ID LV.100 (33,27,143), CP Lv.12 = ID LV.120
    assertEquals(0L, SwarUserIdentity.requiredXpForCpLevel(1))
    assertEquals(SwarUserIdentity.requiredHpForLevel(20), SwarUserIdentity.requiredXpForCpLevel(2))
    assertEquals(SwarUserIdentity.requiredHpForLevel(30), SwarUserIdentity.requiredXpForCpLevel(3))
    assertEquals(SwarUserIdentity.requiredHpForLevel(40), SwarUserIdentity.requiredXpForCpLevel(4))
    assertEquals(SwarUserIdentity.requiredHpForLevel(70), SwarUserIdentity.requiredXpForCpLevel(7))
    assertEquals(SwarUserIdentity.requiredHpForLevel(100), SwarUserIdentity.requiredXpForCpLevel(10))
    assertEquals(SwarUserIdentity.requiredHpForLevel(120), SwarUserIdentity.requiredXpForCpLevel(12))
    assertEquals(SwarUserIdentity.extendedMainHpForLevel(200), SwarUserIdentity.requiredXpForCpLevel(20))

    val lv1 = SwarUserIdentity.cpLevelInfoFor(0L, System.currentTimeMillis())
    assertEquals(1, lv1.level)
    val lv2 = SwarUserIdentity.cpLevelInfoFor(SwarUserIdentity.requiredHpForLevel(20), System.currentTimeMillis())
    assertEquals(2, lv2.level)
    val lv3 = SwarUserIdentity.cpLevelInfoFor(SwarUserIdentity.requiredHpForLevel(30), System.currentTimeMillis())
    assertEquals(3, lv3.level)
    val lv10 = SwarUserIdentity.cpLevelInfoFor(SwarUserIdentity.requiredHpForLevel(100), System.currentTimeMillis())
    assertEquals(10, lv10.level)
    // Massive XP caps strictly at CP Lv.20
    val lvMax = SwarUserIdentity.cpLevelInfoFor(99_999_999L, System.currentTimeMillis())
    assertEquals(20, lvMax.level)
    assertEquals(1f, lvMax.progress, 0.0001f)
    assertEquals(0L, lvMax.remainingXp)

    val cpConfigs = mapOf(
      2 to com.example.data.model.CpLevelTierConfig(
        cpLevel = 2L,
        avatarFrameUrl = "https://cdn.example.com/cp_frame_2.png",
        seatCollisionUrl = "https://cdn.example.com/cp_clash_2.gif",
        collisionStyle = "royal_hearts",
      ),
      15 to com.example.data.model.CpLevelTierConfig(
        cpLevel = 15L,
        avatarFrameUrl = "https://cdn.example.com/cp_frame_15.png",
        entryVideoUrl = "https://cdn.example.com/cp_entry_15.mp4",
        typingBannerUrl = "https://cdn.example.com/cp_typing_15.png",
        seatCollisionUrl = "https://cdn.example.com/cp_clash_15.gif",
        collisionStyle = "flame_hearts",
      ),
    )

    // Unlocked up to CP Lv.10: resolves Lv.2 highest unlocked, keeps Lv.15 locked
    assertEquals("https://cdn.example.com/cp_frame_2.png", SwarUserIdentity.resolvedCpFrameUrl(10, cpConfigs, -1L))
    assertEquals("https://cdn.example.com/cp_clash_2.gif", SwarUserIdentity.resolvedCpCollisionConfig(10, cpConfigs, -1L)?.seatCollisionUrl)
    assertNull(SwarUserIdentity.resolvedCpEntryVideo(10, cpConfigs, -1L))

    // Unlocked up to CP Lv.16: auto resolves Lv.15, explicit 2L picks Lv.2, 0L sets plain
    assertEquals("https://cdn.example.com/cp_frame_15.png", SwarUserIdentity.resolvedCpFrameUrl(16, cpConfigs, -1L))
    assertEquals("https://cdn.example.com/cp_clash_2.gif", SwarUserIdentity.resolvedCpCollisionConfig(16, cpConfigs, 2L)?.seatCollisionUrl)
    assertEquals("flame_hearts", SwarUserIdentity.resolvedCpCollisionConfig(16, cpConfigs, -1L)?.collisionStyle)
    assertEquals("https://cdn.example.com/cp_typing_15.png", SwarUserIdentity.resolvedCpTypingBannerUrl(16, cpConfigs, -1L))
    assertEquals(15, SwarUserIdentity.resolvedCpEntryVideo(16, cpConfigs, -1L)?.first?.cpLevel)
    assertEquals("", SwarUserIdentity.resolvedCpFrameUrl(16, cpConfigs, 0L))
    assertNull(SwarUserIdentity.resolvedCpCollisionConfig(16, cpConfigs, 0L))
  }

  @Test
  fun computeGiftProgressionDelta_neverAutoJumpsIdHpAndAdvancesStrictlyViaRocketRewards() {
    // Neither non-CP nor CP gifts must auto-jump Sender ID HP (`senderIdHpDelta = 0L`),
    // and non-CP gifts must never advance CP XP (`cpXpDelta = 0L`)
    val otherCategories = listOf("हॉट", "लग्ज़री", "वीडियो VIP", "अन्य", "")
    otherCategories.forEach { cat ->
      val unpaired = SwarUserIdentity.computeGiftProgressionDelta(cat, 5_000L, hasAcceptedCpPair = false)
      assertEquals("Category $cat unpaired cpXp must stay 0", 0L, unpaired.cpXpDelta)
      assertEquals("Category $cat unpaired must not auto-add ID HP", 0L, unpaired.senderIdHpDelta)

      val paired = SwarUserIdentity.computeGiftProgressionDelta(cat, 5_000L, hasAcceptedCpPair = true)
      assertEquals("Category $cat paired cpXp must stay 0", 0L, paired.cpXpDelta)
      assertEquals("Category $cat paired must not auto-add ID HP", 0L, paired.senderIdHpDelta)
    }

    // CP gift without an accepted CP partner yields 0 progression
    val cpUnpaired = SwarUserIdentity.computeGiftProgressionDelta(
      SwarCatalogDefaults.LUCKY_CP_CATEGORY,
      totalCost = 5_000L,
      hasAcceptedCpPair = false,
    )
    assertEquals(0L, cpUnpaired.cpXpDelta)
    assertEquals(0L, cpUnpaired.senderIdHpDelta)

    // Zero/negative cost CP gift yields 0 progression
    val cpZeroCost = SwarUserIdentity.computeGiftProgressionDelta(
      SwarCatalogDefaults.LUCKY_CP_CATEGORY,
      totalCost = 0L,
      hasAcceptedCpPair = true,
    )
    assertEquals(0L, cpZeroCost.cpXpDelta)
    assertEquals(0L, cpZeroCost.senderIdHpDelta)

    // CP gifts sent to an accepted CP partner advance CP XP only; ID HP remains 0 until Rocket blasts
    val cpAccepted = SwarUserIdentity.computeGiftProgressionDelta(
      SwarCatalogDefaults.LUCKY_CP_CATEGORY,
      totalCost = 131_559L,
      hasAcceptedCpPair = true,
    )
    assertEquals(131_559L, cpAccepted.cpXpDelta)
    assertEquals(0L, cpAccepted.senderIdHpDelta)
    assertEquals(2, SwarUserIdentity.cpLevelInfoFor(cpAccepted.cpXpDelta, System.currentTimeMillis()).level)

    val cpAcceptedLv10 = SwarUserIdentity.computeGiftProgressionDelta(
      SwarCatalogDefaults.LUCKY_CP_CATEGORY,
      totalCost = 3_327_143L,
      hasAcceptedCpPair = true,
    )
    assertEquals(10, SwarUserIdentity.cpLevelInfoFor(cpAcceptedLv10.cpXpDelta, System.currentTimeMillis()).level)
    assertEquals(0L, cpAcceptedLv10.senderIdHpDelta)

    // Alias CP category strings advance CP XP only
    val cpAlias = SwarUserIdentity.computeGiftProgressionDelta(
      "लकी गिफ्ट",
      totalCost = 5L,
      hasAcceptedCpPair = true,
    )
    assertEquals(10L, cpAlias.cpXpDelta)
    assertEquals(0L, cpAlias.senderIdHpDelta)

    // ID level advances ONLY when accumulated Rocket blast HP reaches the next level's threshold (829 HP for LV.2)
    val afterOneRocketRank1 = SwarUserIdentity.podiumShareForRank(rocketLevel = 1, rank = 1).rewardHp // 668 HP
    val levelBeforeThreshold = SwarUserIdentity.levelForCoins(afterOneRocketRank1)
    assertEquals(1, levelBeforeThreshold.level)
    assertEquals(668L, levelBeforeThreshold.intoLevelHp)
    assertEquals(829L - 668L, levelBeforeThreshold.nextLevelRemainingCoins)

    val afterSecondRocketRank1 = afterOneRocketRank1 + SwarUserIdentity.podiumShareForRank(rocketLevel = 1, rank = 1).rewardHp // 1336 HP
    val levelAfterThreshold = SwarUserIdentity.levelForCoins(afterSecondRocketRank1)
    assertEquals(2, levelAfterThreshold.level)
  }

  @Test
  fun podiumShareForRank_returnsExactTop3SharesForAllFiveRocketTiers() {
    // LV.1 -> Total 2,000 HP & 28,000 coins -> TOP1: 668 HP / 9,334; TOP2&3: 666 HP / 9,333
    val lv1Top1 = SwarUserIdentity.podiumShareForRank(1, 1)
    val lv1Top2 = SwarUserIdentity.podiumShareForRank(1, 2)
    val lv1Top3 = SwarUserIdentity.podiumShareForRank(1, 3)
    assertEquals(668L, lv1Top1.rewardHp)
    assertEquals(9_334L, lv1Top1.rewardCoins)
    assertEquals(666L, lv1Top2.rewardHp)
    assertEquals(9_333L, lv1Top2.rewardCoins)
    assertEquals(2_000L, lv1Top1.rewardHp + lv1Top2.rewardHp + lv1Top3.rewardHp)
    assertEquals(28_000L, lv1Top1.rewardCoins + lv1Top2.rewardCoins + lv1Top3.rewardCoins)

    // LV.2 -> 6,000 HP & 52,500 coins -> 2,000 HP & 17,500 coins each
    val lv2Top1 = SwarUserIdentity.podiumShareForRank(2, 1)
    assertEquals(2_000L, lv2Top1.rewardHp)
    assertEquals(17_500L, lv2Top1.rewardCoins)

    // LV.3 -> 9,000 HP & 175,000 coins -> 3,000 HP each; TOP1: 58,334; TOP2/3: 58,333
    val lv3Top1 = SwarUserIdentity.podiumShareForRank(3, 1)
    val lv3Top2 = SwarUserIdentity.podiumShareForRank(3, 2)
    assertEquals(3_000L, lv3Top1.rewardHp)
    assertEquals(58_334L, lv3Top1.rewardCoins)
    assertEquals(58_333L, lv3Top2.rewardCoins)

    // LV.4 -> 15,000 HP & 700,000 coins -> 5,000 HP each; TOP1: 233,334; TOP2/3: 233,333
    val lv4Top1 = SwarUserIdentity.podiumShareForRank(4, 1)
    val lv4Top3 = SwarUserIdentity.podiumShareForRank(4, 3)
    assertEquals(5_000L, lv4Top1.rewardHp)
    assertEquals(233_334L, lv4Top1.rewardCoins)
    assertEquals(233_333L, lv4Top3.rewardCoins)

    // LV.5 -> 24,000 HP & 2,450,000 coins -> 8,000 HP each; TOP1: 816,668; TOP2/3: 816,666
    val lv5Top1 = SwarUserIdentity.podiumShareForRank(5, 1)
    val lv5Top2 = SwarUserIdentity.podiumShareForRank(5, 2)
    assertEquals(8_000L, lv5Top1.rewardHp)
    assertEquals(816_668L, lv5Top1.rewardCoins)
    assertEquals(816_666L, lv5Top2.rewardCoins)
  }

  @Test
  fun resolvedRocketFrameAndCombinedFrame_prioritizeEquippedRocketFrameAndClearPlain() {
    val levelConfigs = mapOf(
      20 to com.example.data.model.LevelTierConfig(
        badgeLevel = 20,
        avatarFrameUrl = "https://cdn.example.com/regular_lv20.png",
      )
    )
    val cpConfigs = mapOf(
      2 to com.example.data.model.CpLevelTierConfig(
        cpLevel = 2,
        avatarFrameUrl = "https://cdn.example.com/cp_lv2.png",
      )
    )
    val rocketFrames = mapOf(
      "2" to "https://cdn.example.com/rocket_lv2.png",
      "5" to "https://cdn.example.com/rocket_lv5.png",
    )

    assertEquals("", SwarUserIdentity.resolvedRocketFrameUrl(rocketFrames, 0L))
    assertEquals("", SwarUserIdentity.resolvedRocketFrameUrl(rocketFrames, 3L))
    assertEquals("https://cdn.example.com/rocket_lv5.png", SwarUserIdentity.resolvedRocketFrameUrl(rocketFrames, 5L))

    // Equipped rocket frame overrides regular/CP frames even when regular frame is set
    assertEquals(
      "https://cdn.example.com/rocket_lv2.png",
      SwarUserIdentity.resolvedCombinedFrameUrl(
        baseLevel = 20,
        levelConfigs = levelConfigs,
        equippedFrameLevel = 20L,
        cpLevel = 2,
        cpLevelConfigs = cpConfigs,
        equippedCpFrameLevel = 2L,
        awardedRocketFrames = rocketFrames,
        equippedRocketFrameLevel = 2L,
      ),
    )

    // Clearing rocket frame to 0L cleanly falls back to regular/CP/plain
    assertEquals(
      "https://cdn.example.com/regular_lv20.png",
      SwarUserIdentity.resolvedCombinedFrameUrl(
        baseLevel = 20,
        levelConfigs = levelConfigs,
        equippedFrameLevel = 20L,
        cpLevel = 2,
        cpLevelConfigs = cpConfigs,
        equippedCpFrameLevel = -1L,
        awardedRocketFrames = rocketFrames,
        equippedRocketFrameLevel = 0L,
      ),
    )
    assertEquals(
      "",
      SwarUserIdentity.resolvedCombinedFrameUrl(
        baseLevel = 20,
        levelConfigs = levelConfigs,
        equippedFrameLevel = 0L,
        cpLevel = 2,
        cpLevelConfigs = cpConfigs,
        equippedCpFrameLevel = 0L,
        awardedRocketFrames = rocketFrames,
        equippedRocketFrameLevel = 0L,
      ),
    )
  }

  @Test
  fun svipCosmeticsResolution_supportsExplicitSvipBagSelectionAndBadgeFallback() {
    val svipConfigs = mapOf(
      1 to com.example.data.model.SvipTierConfig(
        svipLevel = 1,
        avatarFrameUrl = "https://cdn.example.com/svip1_frame.png",
        badgeUrl = "https://cdn.example.com/svip1_badge.png",
      ),
      3 to com.example.data.model.SvipTierConfig(
        svipLevel = 3,
        avatarFrameUrl = "https://cdn.example.com/svip3_frame.gif",
        badgeUrl = "",
      ),
    )
    assertEquals(2L, SwarUserIdentity.encodeSvipBagChoice(1))
    assertEquals(6L, SwarUserIdentity.encodeSvipBagChoice(5))
    assertEquals(3, SwarUserIdentity.decodeSvipBagChoice(SwarUserIdentity.encodeSvipBagChoice(3)))
    assertEquals(null, SwarUserIdentity.decodeSvipBagChoice(10L))

    // Auto (-1L) picks highest unlocked SVIP frame (tier 3)
    assertEquals(
      "https://cdn.example.com/svip3_frame.gif",
      SwarUserIdentity.resolvedCombinedFrameUrl(
        baseLevel = 5,
        levelConfigs = emptyMap(),
        equippedFrameLevel = -1L,
        svipLevel = 3,
        svipConfigs = svipConfigs,
      ),
    )

    // Bag selection of SVIP 1 picks SVIP 1 frame explicitly
    assertEquals(
      "https://cdn.example.com/svip1_frame.png",
      SwarUserIdentity.resolvedCombinedFrameUrl(
        baseLevel = 5,
        levelConfigs = emptyMap(),
        equippedFrameLevel = SwarUserIdentity.encodeSvipBagChoice(1),
        svipLevel = 3,
        svipConfigs = svipConfigs,
      ),
    )

    // Badge falls back to lower unlocked SVIP tier badge if tier 3 badge is blank
    assertEquals(
      "https://cdn.example.com/svip1_badge.png",
      SwarUserIdentity.resolvedSvipBadgeUrl(3, svipConfigs),
    )
    assertEquals(
      "",
      SwarUserIdentity.resolvedSvipBadgeUrl(0, svipConfigs),
    )
  }

  @Test
  fun freshStartResetWhitelist_wipesOnlyUsersAndRoomsAndPreservesAllUploadedCatalogs() {
    val resetCollections = com.example.data.repository.SwarRoomRepository.RESETTABLE_TOP_LEVEL_COLLECTIONS.toSet()
    val preservedCatalogs = com.example.data.repository.SwarRoomRepository.PRESERVED_CATALOG_COLLECTIONS.toSet()
    val roomSubs = com.example.data.repository.SwarRoomRepository.RESETTABLE_ROOM_SUBCOLLECTIONS.toSet()

    // Every test user/biodata/room/chat collection must be targeted
    assertTrue(
      resetCollections.containsAll(
        listOf(
          "users",
          "user_audit_profiles",
          "email_accounts",
          "numeric_id_lookup",
          "rooms",
          "conversations",
          "room_rockets",
          "rocket_launches",
          "cp_links",
          "moments",
          "gift_events",
          "level_claims",
          "user_activity_logs",
        )
      )
    )
    assertEquals(setOf("seats", "messages", "presence", "kick_logs"), roomSubs)

    // Zero overlap with admin-uploaded frames, gifts, emojis, videos, and app configs
    assertTrue(
      preservedCatalogs.containsAll(
        listOf(
          "emoji_catalog",
          "gift_catalog",
          "level_configs",
          "svip_configs",
          "cp_level_configs",
          "rocket_tier_configs",
          "app_config",
          "admins",
        )
      )
    )
    assertTrue(resetCollections.intersect(preservedCatalogs).isEmpty())
  }

  @Test
  fun canonicalEmailNumericId_producesSinglePermanentIdAcrossUidsAndCase() {
    val email = "chndra3735@gmail.com"
    val id1 = SwarUserIdentity.numericIdForAccount("uid_alpha_1", email)
    val id2 = SwarUserIdentity.numericIdForAccount("uid_beta_2", "  CHNDRA3735@GMAIL.COM ")
    val id3 = SwarUserIdentity.numericIdForAccount("uid_gamma_3", "Chndra3735@gmail.com")
    val otherId = SwarUserIdentity.numericIdForAccount("uid_alpha_1", "friend@gmail.com")

    assertEquals(10, id1.length)
    assertTrue(id1.all { it.isDigit() })
    assertEquals(id1, id2)
    assertEquals(id1, id3)
    assertNotEquals(id1, otherId)

    // Blank/invalid email falls back deterministically to UID-based ID
    val uidFallback = SwarUserIdentity.numericIdForAccount("uid_only_user", "")
    assertEquals(SwarUserIdentity.numericIdForUid("uid_only_user"), uidFallback)
  }

  @Test
  fun consolidateAuditUserSummaries_mergesDuplicateSameGmailAccountsIntoOne() {
    val gmail = "chndra3735@gmail.com"
    val profiles = listOf(
      com.example.data.model.UserAuditProfile(
        userId = "uid_old_1",
        numericId = "3703929795",
        userEmail = gmail,
        displayName = "CHNDRA PRAKASH",
        dobIso = "1996-01-01",
        ageYears = 30L,
        locationLabel = "इटवा, उत्तर प्रदेश, भारत",
        locationStatus = "captured",
        termsAccepted = true,
        onboardingCompleted = true,
        isBlockedByAdmin = false,
      ),
      com.example.data.model.UserAuditProfile(
        userId = "uid_old_2",
        numericId = "3352169413",
        userEmail = "Chndra3735@Gmail.com",
        displayName = "CHNDRA PRAKASH",
        dobIso = "1996-01-01",
        ageYears = 30L,
        locationLabel = "",
        locationStatus = "pending",
        onboardingCompleted = false,
        isBlockedByAdmin = true,
      ),
      com.example.data.model.UserAuditProfile(
        userId = "uid_old_3",
        numericId = "6916847684",
        userEmail = gmail,
        displayName = "CHNDRA PRAKASH",
        onboardingCompleted = false,
      ),
      com.example.data.model.UserAuditProfile(
        userId = "uid_other_1",
        numericId = "1234567890",
        userEmail = "other@gmail.com",
        displayName = "अन्य यूज़र",
        onboardingCompleted = true,
      ),
    )

    val logs = listOf(
      com.example.data.model.UserActivityLog(
        id = "log_visit",
        userId = "uid_old_1",
        userEmail = gmail,
        activityType = "room_visit",
        durationSeconds = 45L,
        enteredAtMs = 1_000L,
      ),
      com.example.data.model.UserActivityLog(
        id = "log_chat",
        userId = "uid_old_2",
        userEmail = gmail,
        activityType = "room_chat",
        textContent = "नमस्ते",
        enteredAtMs = 2_000L,
      ),
      com.example.data.model.UserActivityLog(
        id = "log_media",
        userId = "uid_old_3",
        userEmail = gmail,
        activityType = "inbox_media",
        mediaUrl = "https://example.com/photo.jpg",
        enteredAtMs = 3_000L,
      ),
    )

    val summaries = com.example.ui.components.consolidateAuditUserSummaries(
      auditProfiles = profiles,
      allActivityLogs = logs,
      dateFilteredLogs = logs,
    )

    assertEquals(2, summaries.size)
    val merged = summaries.first { it.userEmail == gmail }
    assertEquals(SwarUserIdentity.numericIdForAccount("uid_old_1", gmail), merged.numericId)
    assertEquals(45L, merged.totalRoomSeconds)
    assertEquals(1, merged.roomVisits.size)
    assertEquals(1, merged.roomChats.size)
    assertEquals(1, merged.inboxLogs.size)
    assertEquals(1, merged.inboxMediaCount)
    assertTrue(merged.isBlockedByAdmin)
    assertEquals("इटवा, उत्तर प्रदेश, भारत", merged.locationLabel)
  }

  @Test
  fun resolveSeatEmojiReaction_resolvesExactUploadedEmojiEvenWhenMultipleEmojisShareSameLabel() {
    val firstUploaded = com.example.data.model.EmojiCatalogItem(
      id = "emo_link_1",
      createdByUid = "admin_1",
      label = "लिंक इमोजी",
      category = "ट्रेंडिंग",
      symbol = "",
      imageUrl = "https://cdn.example.com/emojis/dance_1.gif",
    )
    val secondUploaded = com.example.data.model.EmojiCatalogItem(
      id = "emo_link_2",
      createdByUid = "admin_1",
      label = "लिंक इमोजी",
      category = "ट्रेंडिंग",
      symbol = "",
      imageUrl = "https://cdn.example.com/emojis/love_2.gif",
    )
    val catalog = listOf(firstUploaded, secondUploaded) + com.example.data.model.SwarCatalogDefaults.builtInEmojis

    val secondEmojiMsg = RoomMessage(
      id = "msg_emo_2",
      roomId = "room_1",
      senderUid = "user_1",
      senderName = "राहुल",
      text = "लिंक इमोजी",
      messageType = "emoji",
      emojiId = "emo_link_2",
      emojiImageUrl = "https://cdn.example.com/emojis/love_2.gif",
      emojiSymbol = "",
    )
    val resolvedSecond = com.example.ui.screens.resolveSeatEmojiReaction(
      msg = secondEmojiMsg,
      emojiCatalog = catalog,
      fallbackKeyId = secondEmojiMsg.id,
    )
    assertEquals("emo_link_2", resolvedSecond.emojiId)
    assertEquals("https://cdn.example.com/emojis/love_2.gif", resolvedSecond.imageUrl)

    val directUrlWithoutCatalogMsg = RoomMessage(
      id = "msg_emo_remote",
      roomId = "room_1",
      senderUid = "user_2",
      senderName = "अमित",
      text = "लिंक इमोजी",
      messageType = "emoji",
      emojiId = "emo_remote_99",
      emojiImageUrl = "https://cdn.example.com/emojis/fire_99.gif",
    )
    val resolvedRemote = com.example.ui.screens.resolveSeatEmojiReaction(
      msg = directUrlWithoutCatalogMsg,
      emojiCatalog = listOf(firstUploaded),
    )
    assertEquals("emo_remote_99", resolvedRemote.emojiId)
    assertEquals("https://cdn.example.com/emojis/fire_99.gif", resolvedRemote.imageUrl)

    // Legacy message without emojiId/emojiImageUrl still resolves via text fallback
    val legacyBuiltInMsg = RoomMessage(
      id = "msg_legacy_1",
      roomId = "room_1",
      senderUid = "user_1",
      senderName = "राहुल",
      text = "🥳 पार्टी",
      messageType = "emoji",
    )
    val resolvedLegacy = com.example.ui.screens.resolveSeatEmojiReaction(
      msg = legacyBuiltInMsg,
      emojiCatalog = catalog,
    )
    assertEquals("🥳", resolvedLegacy.symbol)
    assertEquals("", resolvedLegacy.imageUrl)
  }

  @Test
  fun svipSystem_enforcesMonthlyInrTargetsUpgradesRakhenAndStarNeeche() {
    val t0 = 1_700_000_000_000L
    val thirtyDays = com.example.data.model.SvipSystem.VALIDITY_MS

    // 1. SVIP 1 unlocks on ₹5,000 recharge with 30-day validity & progress reset
    val s1 = com.example.data.model.SvipSystem.applyInrRecharge(
      currentLevel = 0L,
      cycleRechargeInr = 0L,
      cycleStartMs = 0L,
      cycleEndMs = 0L,
      totalRechargeInr = 0L,
      addedInr = 5_000L,
      nowMs = t0,
    )
    assertEquals(1L, s1.svipLevel)
    assertEquals(0L, s1.cycleRechargeInr)
    assertEquals(t0 + thirtyDays, s1.cycleEndMs)
    assertEquals(5_000L, s1.totalRechargeInr)

    // 2. Partial recharge within 30 days tracks progress without premature upgrade
    val partial = com.example.data.model.SvipSystem.applyInrRecharge(
      currentLevel = s1.svipLevel,
      cycleRechargeInr = s1.cycleRechargeInr,
      cycleStartMs = s1.cycleStartMs,
      cycleEndMs = s1.cycleEndMs,
      totalRechargeInr = s1.totalRechargeInr,
      addedInr = 6_000L,
      nowMs = t0 + 5L * com.example.data.model.SvipSystem.DAY_MS,
    )
    assertEquals(1L, partial.svipLevel)
    assertEquals(6_000L, partial.cycleRechargeInr)

    // 3. Completing ₹10,000 within 30 days immediately upgrades to SVIP 2 & resets 30d validity + progress
    val tUpgrade2 = t0 + 10L * com.example.data.model.SvipSystem.DAY_MS
    val s2 = com.example.data.model.SvipSystem.applyInrRecharge(
      currentLevel = partial.svipLevel,
      cycleRechargeInr = partial.cycleRechargeInr,
      cycleStartMs = partial.cycleStartMs,
      cycleEndMs = partial.cycleEndMs,
      totalRechargeInr = partial.totalRechargeInr,
      addedInr = 4_000L,
      nowMs = tUpgrade2,
    )
    assertEquals(2L, s2.svipLevel)
    assertEquals(0L, s2.cycleRechargeInr)
    assertEquals(tUpgrade2 + thirtyDays, s2.cycleEndMs)

    // 4. Subsequent upgrades: ₹20K->SVIP3, ₹50K->SVIP4, ₹1L->SVIP5
    val s3 = com.example.data.model.SvipSystem.applyInrRecharge(s2.svipLevel, 0L, s2.cycleStartMs, s2.cycleEndMs, s2.totalRechargeInr, 20_000L, tUpgrade2 + 1000L)
    assertEquals(3L, s3.svipLevel)
    val s4 = com.example.data.model.SvipSystem.applyInrRecharge(s3.svipLevel, 0L, s3.cycleStartMs, s3.cycleEndMs, s3.totalRechargeInr, 50_000L, tUpgrade2 + 2000L)
    assertEquals(4L, s4.svipLevel)
    val s5 = com.example.data.model.SvipSystem.applyInrRecharge(s4.svipLevel, 0L, s4.cycleStartMs, s4.cycleEndMs, s4.totalRechargeInr, 100_000L, tUpgrade2 + 3000L)
    assertEquals(5L, s5.svipLevel)
    assertEquals(7_000_000L, com.example.data.model.SvipSystem.rewardCoinsForLevel(5))

    // 5. Rakhen: on SVIP 2, cycle recharge ₹12,000 (>= ₹10,000 keep target) renews SVIP 2 & resets progress on expiry
    val rakhen = com.example.data.model.SvipSystem.settleExpiredCycles(
      currentLevel = 2L,
      cycleRechargeInr = 12_000L,
      cycleStartMs = t0,
      cycleEndMs = t0 + thirtyDays,
      totalRechargeInr = 27_000L,
      nowMs = t0 + thirtyDays + 1000L,
    )
    assertTrue(rakhen.wasChanged)
    assertEquals(2L, rakhen.svipLevel)
    assertEquals(0L, rakhen.cycleRechargeInr)
    assertEquals(t0 + thirtyDays * 2L, rakhen.cycleEndMs)

    // 6. Star Neeche: missing target on SVIP 3 drops to SVIP 2
    val demote3to2 = com.example.data.model.SvipSystem.settleExpiredCycles(
      currentLevel = 3L,
      cycleRechargeInr = 9_999L,
      cycleStartMs = t0,
      cycleEndMs = t0 + thirtyDays,
      totalRechargeInr = 45_000L,
      nowMs = t0 + thirtyDays + 1000L,
    )
    assertEquals(2L, demote3to2.svipLevel)
    assertEquals(0L, demote3to2.cycleRechargeInr)

    // 7. Star Neeche: missing ₹5,000 target on SVIP 1 removes SVIP 1 -> level 0
    val removeSvip1 = com.example.data.model.SvipSystem.settleExpiredCycles(
      currentLevel = 1L,
      cycleRechargeInr = 4_500L,
      cycleStartMs = t0,
      cycleEndMs = t0 + thirtyDays,
      totalRechargeInr = 9_500L,
      nowMs = t0 + thirtyDays + 1000L,
    )
    assertTrue(removeSvip1.removedSvip1)
    assertEquals(0L, removeSvip1.svipLevel)
    assertEquals(0L, removeSvip1.cycleEndMs)
  }

  @Test
  fun agoraAudioProfile_usesStandardRtcVoiceLowBitrateWithoutAiAgent() {
    val speechCfg = com.example.audio.VoiceAudioEngine.resolveAudioProfileConfig(
      isMusicMixingActive = false,
    )
    assertEquals(io.agora.rtc2.Constants.AUDIO_PROFILE_SPEECH_STANDARD, speechCfg.audioProfile)
    assertEquals(io.agora.rtc2.Constants.AUDIO_SCENARIO_CHATROOM, speechCfg.audioScenario)
    assertTrue(speechCfg.targetBitrateBps in 16_000..24_000)
    assertEquals(20_000, speechCfg.targetBitrateBps)
    assertTrue(speechCfg.opusDtxEnabled)
    assertFalse(speechCfg.usesAiVoiceAgent)
    assertFalse(com.example.audio.VoiceAudioEngine.USES_AI_VOICE_AGENT)

    val musicCfg = com.example.audio.VoiceAudioEngine.resolveAudioProfileConfig(
      isMusicMixingActive = true,
    )
    assertTrue(musicCfg.targetBitrateBps in 16_000..24_000)
    assertFalse(musicCfg.opusDtxEnabled)
    assertFalse(musicCfg.usesAiVoiceAgent)
  }

  @Test
  fun idleAutoDisconnect_isDisabledSoSilentUsersStayConnectedUntilManualExit() {
    val fifteenMinutesMs = 15L * 60L * 1000L
    assertEquals(fifteenMinutesMs, com.example.ui.viewmodel.SwarRoomViewModel.IDLE_AUTO_DISCONNECT_MS)

    val joinedAt = 1_700_000_000_000L
    assertFalse(
      com.example.ui.viewmodel.SwarRoomViewModel.shouldAutoDisconnectForInactivity(
        lastActivityAtMs = 0L,
        nowMs = joinedAt + fifteenMinutesMs,
      )
    )
    assertFalse(
      com.example.ui.viewmodel.SwarRoomViewModel.shouldAutoDisconnectForInactivity(
        lastActivityAtMs = joinedAt,
        nowMs = joinedAt + fifteenMinutesMs,
      )
    )
    assertFalse(
      com.example.ui.viewmodel.SwarRoomViewModel.shouldAutoDisconnectForInactivity(
        lastActivityAtMs = joinedAt,
        nowMs = joinedAt + (24L * 60L * 60L * 1000L),
      )
    )
  }

  @Test
  fun walletRechargeCatalog_matchesScreenshotPacksAndCreditsExactCoins() {
    val packs = com.example.data.model.WalletRechargeCatalog.packs
    assertEquals(4, packs.size)

    assertEquals(4_000_000L, packs[0].coins)
    assertEquals("4,000,000", packs[0].displayCoins)
    assertEquals(30, packs[0].priceInr)
    assertEquals("30.00 ₹", packs[0].priceLabel)

    assertEquals(20_000_000L, packs[1].coins)
    assertEquals("20,000,000", packs[1].displayCoins)
    assertEquals(60, packs[1].priceInr)
    assertEquals("60.00 ₹", packs[1].priceLabel)

    assertEquals(100_000_000L, packs[2].coins)
    assertEquals("100,000,000", packs[2].displayCoins)
    assertEquals(100, packs[2].priceInr)
    assertEquals("100.00 ₹", packs[2].priceLabel)

    assertEquals(400_000_000L, packs[3].coins)
    assertEquals("400,000,000", packs[3].displayCoins)
    assertEquals(150, packs[3].priceInr)
    assertEquals("150.00 ₹", packs[3].priceLabel)

    val afterPack1 = com.example.data.model.WalletRechargeCatalog.nextCoinsBalance(1_500L, packs[0])
    assertEquals(4_001_500L, afterPack1)
    assertEquals("4,001,500", com.example.data.model.WalletRechargeCatalog.formatCommaCoins(afterPack1))

    val afterPack4 = com.example.data.model.WalletRechargeCatalog.nextCoinsBalance(afterPack1, packs[3])
    assertEquals(404_001_500L, afterPack4)

    val capped = com.example.data.model.WalletRechargeCatalog.nextCoinsBalance(
      com.example.data.model.WalletRechargeCatalog.MAX_WALLET_COINS - 100L,
      packs[3],
    )
    assertEquals(com.example.data.model.WalletRechargeCatalog.MAX_WALLET_COINS, capped)
  }

  @Test
  fun audioRoutingPolicy_prioritizesBluetoothAndWiredHeadsetBeforeSpeakerphone() {
    // No external devices -> main loudspeaker (never earpiece)
    assertEquals(
      com.example.audio.VoiceAudioEngine.AudioOutputRoute.SPEAKERPHONE,
      com.example.audio.VoiceAudioEngine.resolvePreferredAudioRoute(
        outputDeviceTypes = listOf(
          android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
          android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
        ),
        communicationDeviceTypes = listOf(
          android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
          android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
        ),
      ),
    )

    // Bluetooth SCO headset present -> Bluetooth wins over built-in speaker and wired headset
    assertEquals(
      com.example.audio.VoiceAudioEngine.AudioOutputRoute.BLUETOOTH,
      com.example.audio.VoiceAudioEngine.resolvePreferredAudioRoute(
        outputDeviceTypes = listOf(
          android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
          android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,
          android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        ),
      ),
    )

    // BLE Audio headset (type 26) present in communication devices -> Bluetooth
    assertEquals(
      com.example.audio.VoiceAudioEngine.AudioOutputRoute.BLUETOOTH,
      com.example.audio.VoiceAudioEngine.resolvePreferredAudioRoute(
        outputDeviceTypes = emptyList(),
        communicationDeviceTypes = listOf(
          android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
          26, // TYPE_BLE_HEADSET
        ),
      ),
    )

    // Wired headset without Bluetooth -> Wired Headset
    assertEquals(
      com.example.audio.VoiceAudioEngine.AudioOutputRoute.WIRED_HEADSET,
      com.example.audio.VoiceAudioEngine.resolvePreferredAudioRoute(
        outputDeviceTypes = listOf(
          android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
          android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,
        ),
      ),
    )

    // Preferred communication device selection order: BLE Headset -> SCO -> USB/Wired -> Speaker
    assertEquals(
      26,
      com.example.audio.VoiceAudioEngine.selectPreferredCommunicationDeviceType(
        listOf(
          android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
          android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
          26,
        ),
      ),
    )
    assertEquals(
      android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
      com.example.audio.VoiceAudioEngine.selectPreferredCommunicationDeviceType(
        listOf(
          android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
          android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,
          android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        ),
      ),
    )
    assertEquals(
      android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
      com.example.audio.VoiceAudioEngine.selectPreferredCommunicationDeviceType(
        listOf(
          android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
          android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
        ),
      ),
    )
  }

  @Test
  fun universalTypingAppearance_providesBuiltInBoxesForSvip1To5Level1To120AndCp1To20WithoutLinks() {
    // 1. Every level LV.1..LV.120 gets a built-in golden typing box without requiring external links
    for (lvl in listOf(1, 10, 20, 30, 50, 60, 80, 90, 100, 110, 120)) {
      val app = SwarUserIdentity.resolvedUniversalTypingAppearance(
        senderLevel = lvl,
        svipLevel = 0,
        cpLevel = 0,
      )
      assertEquals("builtin://level_typing_$lvl", app.bannerUrl)
      assertEquals(lvl, app.senderLevel)
      assertTrue(app.rankTitle.contains("LV.$lvl"))
    }

    // 2. Every SVIP 1..5 unlocks its SVIP golden box automatically
    for (svip in 1..5) {
      val app = SwarUserIdentity.resolvedUniversalTypingAppearance(
        senderLevel = 5,
        svipLevel = svip,
        cpLevel = 0,
      )
      assertEquals("builtin://svip_typing_$svip", app.bannerUrl)
      assertEquals(svip, app.svipLevel)
      assertTrue(app.rankTitle.contains("SVIP $svip"))
    }

    // 3. Every CP Lv.1..20 unlocks a built-in CP golden box even when cpLevelConfigs is empty
    for (cp in 1..20) {
      val url = SwarUserIdentity.resolvedCpTypingBannerUrl(cp, emptyMap(), -1L)
      assertEquals("builtin://cp_typing_$cp", url)

      val app = SwarUserIdentity.resolvedUniversalTypingAppearance(
        senderLevel = 1,
        svipLevel = 0,
        cpLevel = cp,
      )
      assertEquals("builtin://cp_typing_$cp", app.bannerUrl)
      assertEquals(cp, app.cpLevel)
      assertTrue(app.rankTitle.contains("CP Lv.$cp"))
    }

    // 4. Custom admin-uploaded banner on a milestone still takes priority when present
    val customLevelConfigs = mapOf(
      60 to com.example.data.model.LevelTierConfig(
        badgeLevel = 60,
        typingBannerUrl = "https://cdn.example.com/custom_60.png",
      )
    )
    val customResolved = SwarUserIdentity.resolvedUniversalTypingAppearance(
      senderLevel = 75,
      svipLevel = 0,
      cpLevel = 0,
      levelConfigs = customLevelConfigs,
    )
    assertEquals("https://cdn.example.com/custom_60.png", customResolved.bannerUrl)

    // 5. Explicit plain opt-out (0L) for CP remains blank
    assertEquals("", SwarUserIdentity.resolvedCpTypingBannerUrl(12, emptyMap(), 0L))
  }

  @Test
  fun universalEntryAppearance_resolvesDistinctCategoriesForLevel1To120Cp1To20AndSvip1To5() {
    // 1. Every user level 1..120 resolves LEVEL category with exact LV badge
    for (lvl in listOf(1, 10, 30, 60, 90, 120)) {
      val app = SwarUserIdentity.resolvedUniversalEntryAppearance(senderLevel = lvl)
      assertEquals(com.example.data.model.EntryPattiCategory.LEVEL, app.category)
      assertEquals(lvl, app.displayLevel)
      assertEquals("LV.$lvl", app.badgeLabel)
      val giftId = SwarUserIdentity.entryGiftIdFor(app)
      assertEquals("entry_lv_$lvl", giftId)
      assertTrue(SwarUserIdentity.isEntryGiftId(giftId))
      assertEquals(com.example.data.model.EntryPattiCategory.LEVEL to lvl, SwarUserIdentity.parseEntryFromGiftId(giftId))
    }

    // 2. Every CP level 1..20 resolves CP ("क") category cleanly
    for (cp in 1..20) {
      val app = SwarUserIdentity.resolvedUniversalEntryAppearance(
        senderLevel = 5,
        svipLevel = 0,
        cpLevel = cp,
        partnerName = "मीरा",
      )
      assertEquals(com.example.data.model.EntryPattiCategory.CP, app.category)
      assertEquals(cp, app.displayLevel)
      assertTrue(app.badgeLabel.contains("क • CP Lv.$cp"))
      assertTrue(app.subtitleHindi.contains("मीरा"))
      val giftId = SwarUserIdentity.entryGiftIdFor(app)
      assertEquals("entry_cp_$cp", giftId)
      assertEquals(com.example.data.model.EntryPattiCategory.CP to cp, SwarUserIdentity.parseEntryFromGiftId(giftId))
    }

    // 3. Every SVIP level 1..5 resolves SVIP Shield category cleanly
    for (svip in 1..5) {
      val app = SwarUserIdentity.resolvedUniversalEntryAppearance(
        senderLevel = 45,
        svipLevel = svip,
        cpLevel = 4,
      )
      assertEquals(com.example.data.model.EntryPattiCategory.SVIP, app.category)
      assertEquals(svip, app.displayLevel)
      assertEquals("SVIP $svip", app.badgeLabel)
      val giftId = SwarUserIdentity.entryGiftIdFor(app)
      assertEquals("entry_svip_$svip", giftId)
      assertEquals(com.example.data.model.EntryPattiCategory.SVIP to svip, SwarUserIdentity.parseEntryFromGiftId(giftId))
    }
  }

  @Test
  fun bagCosmeticSwitching_switchesCleanlyBetweenSvipCpLevelAndPlain() {
    // 1. Typing switching: SVIP 2 -> CP Lv.3 -> Level LV.20 -> Level LV.60 -> Plain
    val svip2Encoded = SwarUserIdentity.encodeSvipBagChoice(2)
    assertEquals(2, SwarUserIdentity.decodeSvipBagChoice(svip2Encoded))

    val svipTyping = SwarUserIdentity.resolvedUniversalTypingAppearance(
      senderLevel = 60,
      svipLevel = 3,
      cpLevel = 4,
      equippedTypingLevel = svip2Encoded,
      equippedCpTypingLevel = 0L,
    )
    assertEquals("builtin://svip_typing_2", svipTyping.bannerUrl)

    val cpTyping = SwarUserIdentity.resolvedUniversalTypingAppearance(
      senderLevel = 60,
      svipLevel = 3,
      cpLevel = 4,
      equippedTypingLevel = 0L,
      equippedCpTypingLevel = 3L,
    )
    assertEquals("builtin://cp_typing_3", cpTyping.bannerUrl)

    val lvl20Typing = SwarUserIdentity.resolvedUniversalTypingAppearance(
      senderLevel = 60,
      svipLevel = 3,
      cpLevel = 4,
      equippedTypingLevel = 20L,
      equippedCpTypingLevel = 0L,
    )
    assertEquals("builtin://level_typing_20", lvl20Typing.bannerUrl)

    val plainTyping = SwarUserIdentity.resolvedUniversalTypingAppearance(
      senderLevel = 60,
      svipLevel = 3,
      cpLevel = 4,
      equippedTypingLevel = 0L,
      equippedCpTypingLevel = 0L,
    )
    assertEquals("", plainTyping.bannerUrl)

    // 2. Entry switching: SVIP 2 -> CP Lv.3 -> Level LV.20 -> Plain toggle
    val svipEntry = SwarUserIdentity.resolvedUniversalEntryAppearance(
      senderLevel = 60,
      svipLevel = 3,
      cpLevel = 4,
      equippedEntryVideoLevel = SwarUserIdentity.encodeSvipBagChoice(2),
      equippedCpEntryVideoLevel = 0L,
    )
    assertEquals(com.example.data.model.EntryPattiCategory.SVIP, svipEntry.category)
    assertEquals(2, svipEntry.displayLevel)

    val cpEntry = SwarUserIdentity.resolvedUniversalEntryAppearance(
      senderLevel = 60,
      svipLevel = 3,
      cpLevel = 4,
      partnerName = "अंजलि",
      equippedEntryVideoLevel = 0L,
      equippedCpEntryVideoLevel = 3L,
    )
    assertEquals(com.example.data.model.EntryPattiCategory.CP, cpEntry.category)
    assertEquals(3, cpEntry.displayLevel)

    val lvl20Entry = SwarUserIdentity.resolvedUniversalEntryAppearance(
      senderLevel = 60,
      svipLevel = 3,
      cpLevel = 4,
      equippedEntryVideoLevel = 20L,
      equippedCpEntryVideoLevel = 0L,
    )
    assertEquals(com.example.data.model.EntryPattiCategory.LEVEL, lvl20Entry.category)
    assertEquals(20, lvl20Entry.displayLevel)

    assertFalse(SwarUserIdentity.isUniversalEntryPattiEnabled(0L, cpLevel = 4, equippedCpEntryVideoLevel = 0L))
    assertTrue(SwarUserIdentity.isUniversalEntryPattiEnabled(20L, cpLevel = 4, equippedCpEntryVideoLevel = 0L))
    assertTrue(SwarUserIdentity.isUniversalEntryPattiEnabled(0L, cpLevel = 4, equippedCpEntryVideoLevel = 3L))
  }

  @Test
  fun rocketDailySixAmCycle_resetsPartialRocketFromLv1After6AmIst() {
    val ist = java.util.TimeZone.getTimeZone("Asia/Kolkata")
    fun istMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int): Long {
      return Calendar.getInstance(ist).apply {
        clear()
        set(year, month, day, hour, minute, second)
        set(Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    val day1At0600 = istMillis(2026, Calendar.DECEMBER, 15, 6, 0, 0)
    val day1At0600Plus1s = istMillis(2026, Calendar.DECEMBER, 15, 6, 0, 1)
    val day1At2300 = istMillis(2026, Calendar.DECEMBER, 15, 23, 0, 0)
    val day2At055959 = istMillis(2026, Calendar.DECEMBER, 16, 5, 59, 59)
    val day2At0600 = istMillis(2026, Calendar.DECEMBER, 16, 6, 0, 0)
    val day2At1030 = istMillis(2026, Calendar.DECEMBER, 16, 10, 30, 0)

    // 1. Cycle boundaries stay anchored at 06:00:00 AM IST for a full 24 hours
    assertEquals(day1At0600, SwarUserIdentity.currentRocketCycleStartMs(day1At0600, ist))
    assertEquals(day1At0600, SwarUserIdentity.currentRocketCycleStartMs(day1At2300, ist))
    assertEquals(day1At0600, SwarUserIdentity.currentRocketCycleStartMs(day2At055959, ist))
    assertEquals(day2At0600, SwarUserIdentity.nextRocketResetAtMs(day1At0600, ist))
    assertEquals(day2At0600, SwarUserIdentity.currentRocketCycleStartMs(day2At0600, ist))
    assertEquals(day2At0600, SwarUserIdentity.currentRocketCycleStartMs(day2At1030, ist))
    assertEquals(24L * 3600_000L, SwarUserIdentity.nextRocketResetAtMs(day1At0600, ist) - day1At0600)

    // 2. Live countdown formatting at cycle edges
    assertEquals("23:59:59", SwarUserIdentity.formatRocketResetCountdown(day1At0600Plus1s, ist))
    assertEquals("00:00:01", SwarUserIdentity.formatRocketResetCountdown(day2At055959, ist))

    // 3. Partial LV.3 rocket stamped on Day 1 stays active through Day 2 05:59:59 AM
    val partialLv3 = com.example.data.model.RoomRocketState(
      id = "room_reset_test",
      roomId = "room_reset_test",
      roomOwnerId = "host_1",
      rocketLevel = 3,
      currentCoins = 2_800_000L,
      targetCoins = 5_725_640L,
      contributors = mapOf("u1" to 2_000_000L, "u2" to 800_000L),
      contributorNames = mapOf("u1" to "राजा", "u2" to "प्रिया"),
      contributorAvatars = mapOf("u1" to "https://cdn.example.com/u1.jpg"),
      cycleStartAtMs = day1At0600,
    )
    assertFalse(SwarUserIdentity.isRocketCycleExpired(partialLv3, day1At2300, ist))
    assertFalse(SwarUserIdentity.isRocketCycleExpired(partialLv3, day2At055959, ist))
    assertEquals(3, SwarUserIdentity.effectiveRocketState(partialLv3, day2At055959, ist)?.rocketLevel)
    assertEquals(2_800_000L, SwarUserIdentity.effectiveRocketState(partialLv3, day2At055959, ist)?.currentCoins)

    // 4. At 06:00:00 AM on Day 2, unfinished LV.3 rocket expires and resets to LV.1 from 0
    assertTrue(SwarUserIdentity.isRocketCycleExpired(partialLv3, day2At0600, ist))
    val resetRocket = SwarUserIdentity.effectiveRocketState(partialLv3, day2At1030, ist)
    assertNotNull(resetRocket)
    assertEquals(1, resetRocket?.rocketLevel)
    assertEquals(0L, resetRocket?.currentCoins)
    assertEquals(1_063_040L, resetRocket?.targetCoins)
    assertTrue(resetRocket?.contributors?.isEmpty() == true)
    assertTrue(resetRocket?.contributorNames?.isEmpty() == true)
    assertTrue(resetRocket?.contributorAvatars?.isEmpty() == true)
    assertEquals(day2At0600, resetRocket?.cycleStartAtMs)

    // 5. Legacy doc without cycleStartAtMs still expires via its updatedAt server timestamp
    val legacyDocWithoutCycle = partialLv3.copy(
      cycleStartAtMs = 0L,
      updatedAt = Timestamp(Date(day1At2300)),
    )
    assertFalse(SwarUserIdentity.isRocketCycleExpired(legacyDocWithoutCycle, day2At055959, ist))
    assertTrue(SwarUserIdentity.isRocketCycleExpired(legacyDocWithoutCycle, day2At0600, ist))
    assertEquals(1, SwarUserIdentity.effectiveRocketState(legacyDocWithoutCycle, day2At0600, ist)?.rocketLevel)
  }

  @Test
  fun giftDiamondSplit_awardsExact30PercentUserAnd70PercentSystemCutAndZeroForSelfOrAll() {
    val split1000 = SwarUserIdentity.computeGiftDiamondSplit(totalCost = 1000L, hasDistinctRecipient = true)
    assertEquals(1000L, split1000.totalGiftCoins)
    assertEquals(300L, split1000.recipientDiamonds)
    assertEquals(700L, split1000.systemCutCoins)
    assertEquals(1000L, split1000.recipientDiamonds + split1000.systemCutCoins)

    val split100 = SwarUserIdentity.computeGiftDiamondSplit(totalCost = 100L, hasDistinctRecipient = true)
    assertEquals(30L, split100.recipientDiamonds)
    assertEquals(70L, split100.systemCutCoins)

    val splitOdd = SwarUserIdentity.computeGiftDiamondSplit(totalCost = 99L, hasDistinctRecipient = true)
    assertEquals(29L, splitOdd.recipientDiamonds)
    assertEquals(70L, splitOdd.systemCutCoins)

    val selfOrAll = SwarUserIdentity.computeGiftDiamondSplit(totalCost = 1000L, hasDistinctRecipient = false)
    assertEquals(0L, selfOrAll.recipientDiamonds)
    assertEquals(1000L, selfOrAll.systemCutCoins)

    val zeroCost = SwarUserIdentity.computeGiftDiamondSplit(totalCost = 0L, hasDistinctRecipient = true)
    assertEquals(0L, zeroCost.recipientDiamonds)
    assertEquals(0L, zeroCost.systemCutCoins)
  }

  @Test
  fun diamondToCoinExchange_convertsOneToOneAndCapsAtAvailableBalance() {
    val partial = SwarUserIdentity.computeDiamondToCoinExchange(
      currentDiamonds = 1000L,
      currentCoins = 500L,
      requestedDiamonds = 300L,
    )
    assertEquals(300L, partial.exchangedDiamonds)
    assertEquals(300L, partial.addedCoins)
    assertEquals(700L, partial.remainingDiamonds)
    assertEquals(800L, partial.nextCoins)

    val full = SwarUserIdentity.computeDiamondToCoinExchange(
      currentDiamonds = 450L,
      currentCoins = 1200L,
      requestedDiamonds = 450L,
    )
    assertEquals(450L, full.exchangedDiamonds)
    assertEquals(450L, full.addedCoins)
    assertEquals(0L, full.remainingDiamonds)
    assertEquals(1650L, full.nextCoins)

    val capped = SwarUserIdentity.computeDiamondToCoinExchange(
      currentDiamonds = 200L,
      currentCoins = 100L,
      requestedDiamonds = 999L,
    )
    assertEquals(200L, capped.exchangedDiamonds)
    assertEquals(200L, capped.addedCoins)
    assertEquals(0L, capped.remainingDiamonds)
    assertEquals(300L, capped.nextCoins)

    val zero = SwarUserIdentity.computeDiamondToCoinExchange(
      currentDiamonds = 200L,
      currentCoins = 100L,
      requestedDiamonds = 0L,
    )
    assertEquals(0L, zero.exchangedDiamonds)
    assertEquals(0L, zero.addedCoins)
    assertEquals(200L, zero.remainingDiamonds)
    assertEquals(100L, zero.nextCoins)
  }

  @Test
  fun receivedGiftsMedalHelpers_filterSelfAndAllAndAggregateByGift() {
    val events = listOf(
      GiftEvent(
        id = "g1",
        senderUid = "u_sender_a",
        senderName = "रोहित",
        recipientUid = "u_target",
        giftId = "gift_rose",
        giftName = "गुलाब",
        giftEmoji = "🌹",
        coinCost = 100L,
        quantity = 2L,
        createdAt = Timestamp(Date(1_760_000_001_000L)),
      ),
      GiftEvent(
        id = "g2",
        senderUid = "u_sender_b",
        senderName = "प्रिया",
        recipientUid = "u_target",
        giftId = "gift_rose",
        giftName = "गुलाब",
        giftEmoji = "🌹",
        coinCost = 150L,
        quantity = 3L,
        createdAt = Timestamp(Date(1_760_000_005_000L)),
      ),
      GiftEvent(
        id = "g3",
        senderUid = "u_sender_a",
        senderName = "रोहित",
        recipientUid = "u_target",
        giftId = "gift_crown",
        giftName = "ताज",
        giftEmoji = "👑",
        coinCost = 500L,
        quantity = 1L,
        createdAt = Timestamp(Date(1_760_000_003_000L)),
      ),
      GiftEvent(
        id = "g_self",
        senderUid = "u_target",
        senderName = "खुद",
        recipientUid = "u_target",
        giftId = "gift_rose",
        giftName = "गुलाब",
        giftEmoji = "🌹",
        coinCost = 50L,
        quantity = 1L,
      ),
      GiftEvent(
        id = "g_all",
        senderUid = "u_sender_a",
        senderName = "रोहित",
        recipientUid = "all",
        giftId = "gift_crown",
        giftName = "ताज",
        giftEmoji = "👑",
        coinCost = 500L,
        quantity = 1L,
      ),
      GiftEvent(
        id = "g_other",
        senderUid = "u_sender_a",
        senderName = "रोहित",
        recipientUid = "u_someone_else",
        giftId = "gift_crown",
        giftName = "ताज",
        giftEmoji = "👑",
        coinCost = 500L,
        quantity = 1L,
      ),
    )

    val filtered = SwarCatalogDefaults.filterReceivedGiftsForUser("u_target", events)
    assertEquals(listOf("g1", "g2", "g3"), filtered.map { it.id })

    val summaries = SwarCatalogDefaults.aggregateReceivedGiftMedals(filtered)
    assertEquals(2, summaries.size)
    // Rose has 5 total quantity -> comes first
    assertEquals("gift_rose", summaries[0].giftId)
    assertEquals(5L, summaries[0].totalQuantity)
    assertEquals(250L, summaries[0].totalCoinValue)
    assertEquals(2, summaries[0].senderCount)
    assertEquals("प्रिया", summaries[0].latestSenderName)
    // Crown has 1 total quantity -> comes second
    assertEquals("gift_crown", summaries[1].giftId)
    assertEquals(1L, summaries[1].totalQuantity)
    assertEquals(500L, summaries[1].totalCoinValue)
    assertEquals(1, summaries[1].senderCount)
  }

  @Test
  fun cpCollisionThemeFor_scalesProgressivelyFromLv1ToLv20AndHonorsStyles() {
    val now = System.currentTimeMillis()
    val themes = (1..SwarUserIdentity.MAX_CP_LEVEL).map { lvl ->
      val info = SwarUserIdentity.cpLevelInfoFor(SwarUserIdentity.requiredXpForCpLevel(lvl), now, now)
      com.example.ui.components.cpCollisionThemeFor(info = info, collisionStyle = "heart_clash")
    }

    // Verify all 5 stages map strictly to CP levels 1-4, 5-8, 9-12, 13-16, 17-20
    assertEquals(1, themes[0].stage)
    assertEquals(2, themes[4].stage)
    assertEquals(3, themes[8].stage)
    assertEquals(4, themes[12].stage)
    assertEquals(5, themes[16].stage)
    assertEquals(5, themes[19].stage)

    // Verify monotonic luxury progression across levels 1 -> 20
    for (i in 0 until themes.lastIndex) {
      val prev = themes[i]
      val next = themes[i + 1]
      assertTrue("prestigeRatio must rise", next.prestigeRatio > prev.prestigeRatio)
      assertTrue("waveCount must not decrease", next.waveCount >= prev.waveCount)
      assertTrue("wingFeathers must not decrease", next.wingFeathers >= prev.wingFeathers)
      assertTrue("haloRings must not decrease", next.haloRings >= prev.haloRings)
      assertTrue("orbitParticles must not decrease", next.orbitParticles >= prev.orbitParticles)
      assertTrue("burstParticles must not decrease", next.burstParticles >= prev.burstParticles)
      assertTrue("godRayCount must not decrease", next.godRayCount >= prev.godRayCount)
      assertTrue("shockwaveRings must not decrease", next.shockwaveRings >= prev.shockwaveRings)
      assertTrue("crownMode must not decrease", next.crownMode >= prev.crownMode)
      assertTrue("heartScaleBoost must rise", next.heartScaleBoost > prev.heartScaleBoost)
    }

    // Lv.1 is soft & clean, Lv.20 unlocks full seraphim wings, triple halos, crown & sunburst rays
    assertEquals(0, themes.first().wingFeathers)
    assertEquals(0, themes.first().crownMode)
    assertEquals(0, themes.first().godRayCount)
    assertEquals(4, themes.last().wingFeathers)
    assertEquals(3, themes.last().crownMode)
    assertEquals(3, themes.last().haloRings)
    assertTrue(themes.last().godRayCount >= 18)

    // Custom style keeps structural richness while changing palette
    val lv20Info = SwarUserIdentity.cpLevelInfoFor(SwarUserIdentity.requiredXpForCpLevel(20), now, now)
    val flameTheme = com.example.ui.components.cpCollisionThemeFor(lv20Info, "flame_hearts")
    assertEquals(themes.last().wingFeathers, flameTheme.wingFeathers)
    assertEquals(themes.last().crownMode, flameTheme.crownMode)
    assertEquals(androidx.compose.ui.graphics.Color(0xFFFF3D5E), flameTheme.colorA)
  }

  @Test
  fun svipLuxuryThemeFor_matchesTierColorsAndScalesPrestigeFrom1To5() {
    val themes = (1..com.example.data.model.SvipSystem.MAX_SVIP_LEVEL).map { lvl ->
      com.example.ui.components.svipLuxuryThemeFor(lvl)
    }
    assertEquals(listOf(1, 2, 3, 4, 5), themes.map { it.level })
    assertEquals(listOf(1, 2, 3, 4, 5), themes.map { it.crestStarCount })

    for (i in 0 until themes.lastIndex) {
      assertTrue("SVIP prestige must rise", themes[i + 1].prestigeRatio > themes[i].prestigeRatio)
      assertNotEquals("Each SVIP level should have distinct background", themes[i].deepBgMid, themes[i + 1].deepBgMid)
    }

    themes.forEach { t ->
      val spec = com.example.data.model.SvipSystem.tierForLevel(t.level)
      assertEquals(spec.shieldPrimary, t.jewelPrimary)
      assertEquals(spec.shieldSecondary, t.jewelSecondary)
      assertEquals(spec.rimColor, t.metallicRim)
    }
  }

  @Test
  fun mediaQualityEnhancer_skipsVideosAndNormalizesImageLinksSafely() {
    val enhancer = com.example.ui.util.MediaQualityEnhancer

    // Videos must strictly be excluded
    assertTrue(enhancer.isVideoUrl("https://cdn.example.com/entry.mp4"))
    assertTrue(enhancer.isVideoUrl("https://cdn.example.com/fx.WEBM?alt=media"))
    assertTrue(enhancer.isVideoUrl("https://cdn.example.com/clip.mov#t=2"))
    assertTrue(enhancer.isVideoUrl("https://cdn.example.com/stream.m3u8"))
    assertTrue(enhancer.isVideoUrl("https://www.instagram.com/reel/Cxyz123/"))
    assertTrue(enhancer.isVideoUrl("https://youtu.be/abc123"))

    // Frames, badges & images must NOT be flagged as video
    assertFalse(enhancer.isVideoUrl("https://cdn.example.com/svip5_frame.png"))
    assertFalse(enhancer.isVideoUrl("https://cdn.example.com/animated_badge.gif"))
    assertFalse(enhancer.isVideoUrl("https://cdn.example.com/crown.webp"))

    // Invisible chars/quotes stripped on pasted links
    assertEquals(
      "https://cdn.example.com/badge.gif",
      enhancer.normalizeMediaLink("  \"\u200Bhttps://cdn.example.com/badge.gif\uFEFF\"  "),
    )

    // Unsigned low-res googleusercontent thumbnails upgraded cleanly to high-res
    assertEquals(
      "https://lh3.googleusercontent.com/d/abc123=s1024",
      enhancer.normalizeMediaLink("https://lh3.googleusercontent.com/d/abc123=s128"),
    )
    assertEquals(
      "https://lh3.googleusercontent.com/d/abc123=s1024-c",
      enhancer.normalizeMediaLink("https://lh3.googleusercontent.com/d/abc123=s200-c"),
    )

    // Signed URLs and video links must stay 100% untouched
    val signedUrl = "https://xyz.supabase.co/storage/v1/object/sign/frames/f.png?token=secret123"
    assertEquals(signedUrl, enhancer.normalizeMediaLink(signedUrl))
    val videoUrl = "https://cdn.example.com/entry_animation.mp4?v=1"
    assertEquals(videoUrl, enhancer.normalizeMediaLink(videoUrl))
  }

  @Test
  fun svipEffectiveRewardCoins_usesAdminConfigAndFormatsCompactly() {
    val configs = mapOf(
      1 to com.example.data.model.SvipTierConfig(svipLevel = 1, rewardCoins = 500_000L),
      2 to com.example.data.model.SvipTierConfig(svipLevel = 2, rewardCoins = 1_500_000L),
      3 to com.example.data.model.SvipTierConfig(svipLevel = 3, rewardCoins = 0L),
    )
    assertEquals(500_000L, com.example.data.model.SvipSystem.effectiveRewardCoins(1, configs))
    assertEquals("500K", com.example.data.model.SvipSystem.effectiveRewardLabel(1, configs))
    assertEquals("1.5M", com.example.data.model.SvipSystem.effectiveRewardLabel(2, configs))
    // 0L falls back cleanly to built-in default (1.2M for SVIP 3)
    assertEquals(1_200_000L, com.example.data.model.SvipSystem.effectiveRewardCoins(3, configs))
    assertEquals("1.2M", com.example.data.model.SvipSystem.effectiveRewardLabel(3, configs))

    val profile = com.example.data.model.UserProfile(
      id = "u1",
      svipLevel = 1L,
      svipCycleStartMs = 1_000L,
      svipCycleEndMs = System.currentTimeMillis() + 10L * com.example.data.model.SvipSystem.DAY_MS,
    )
    val status = com.example.data.model.SvipSystem.statusForProfile(profile, svipConfigs = configs)
    assertEquals(500_000L, status.claimableRewardCoins)
    assertEquals("500K", status.claimableRewardLabel)
  }

  @Test
  fun sanitizePublicDisplayName_andPublicRoomIdLabel_hideEmails() {
    assertEquals("Swar User", SwarUserIdentity.sanitizePublicDisplayName("chndra3735@gmail.com"))
    assertEquals("Host", SwarUserIdentity.sanitizePublicDisplayName("user@yahoo.com", fallback = "Host"))
    assertEquals("Swar User", SwarUserIdentity.sanitizePublicDisplayName("john.gmail.com"))
    assertEquals("Swar User", SwarUserIdentity.sanitizePublicDisplayName("   "))
    assertEquals("राहुल", SwarUserIdentity.sanitizePublicDisplayName("राहुल"))

    assertEquals("ID: 482910", SwarUserIdentity.publicRoomIdLabel("482910", "room_abc123456"))
    assertEquals("ID: 123456", SwarUserIdentity.publicRoomIdLabel("", "room_abc123456"))
  }

  @Test
  fun micAudioTuning_clampsBounds_andAppliesProBoostToPublishPolicy() {
    val clamped = com.example.audio.VoiceAudioEngine.MicAudioTuning(
      micBoostPercent = 999,
      bassDb = 40,
      midDb = -30,
      trebleDb = 25,
    ).sanitized()
    assertEquals(400, clamped.micBoostPercent)
    assertEquals(15, clamped.bassDb)
    assertEquals(-15, clamped.midDb)
    assertEquals(15, clamped.trebleDb)

    val pro = com.example.audio.VoiceAudioEngine.MicAudioTuning.PRO_BOOST
    assertTrue(pro.voicePriorityMax)
    assertEquals(350, pro.micBoostPercent)
    assertTrue(pro.bassDb > 0 && pro.trebleDb > 0)

    val policy = com.example.audio.VoiceAudioEngine.resolveAudioPublishPolicy(
      isSeated = true,
      isMuted = false,
      musicMixingActive = false,
      micBoostPercent = pro.micBoostPercent,
    )
    assertEquals(350, policy.recordingSignalVolume)

    val mutedPolicy = com.example.audio.VoiceAudioEngine.resolveAudioPublishPolicy(
      isSeated = true,
      isMuted = true,
      musicMixingActive = true,
      micBoostPercent = pro.micBoostPercent,
    )
    assertEquals(0, mutedPolicy.recordingSignalVolume)
  }

  @Test
  fun isRoomKickTargetAllowed_protectsSuperAdminAndRoomOwnerFromManagers() {
    val admins = setOf("admin_uid_1")
    // Manager cannot kick room owner
    assertFalse(
      SwarRoomViewModel.isRoomKickTargetAllowed(
        isActorModerator = true,
        actorUid = "manager_1",
        roomOwnerId = "owner_1",
        targetUid = "owner_1",
        protectedAdminUids = admins,
      ),
    )
    // Owner cannot kick super admin
    assertFalse(
      SwarRoomViewModel.isRoomKickTargetAllowed(
        isActorModerator = true,
        actorUid = "owner_1",
        roomOwnerId = "owner_1",
        targetUid = "admin_uid_1",
        protectedAdminUids = admins,
      ),
    )
    // Manager cannot kick super admin
    assertFalse(
      SwarRoomViewModel.isRoomKickTargetAllowed(
        isActorModerator = true,
        actorUid = "manager_1",
        roomOwnerId = "owner_1",
        targetUid = "admin_uid_1",
        protectedAdminUids = admins,
      ),
    )
    // Manager CAN kick regular member
    assertTrue(
      SwarRoomViewModel.isRoomKickTargetAllowed(
        isActorModerator = true,
        actorUid = "manager_1",
        roomOwnerId = "owner_1",
        targetUid = "member_9",
        protectedAdminUids = admins,
      ),
    )
    // Regular user cannot kick anyone
    assertFalse(
      SwarRoomViewModel.isRoomKickTargetAllowed(
        isActorModerator = false,
        actorUid = "member_1",
        roomOwnerId = "owner_1",
        targetUid = "member_9",
        protectedAdminUids = admins,
      ),
    )
  }

  @Test
  fun filterAndSortLobbyRooms_pinsAdminHidesEmptyPopularAndFiltersFollowAndRecent() {
    val adminRoom = com.example.data.model.VoiceRoom(
      id = "r_admin",
      ownerId = "admin_1",
      title = "Official Hub",
      roomCode = "100001",
      listenerCount = 0L,
    )
    val popularBusy = com.example.data.model.VoiceRoom(
      id = "r_busy",
      ownerId = "u_busy",
      title = "Busy Stage",
      roomCode = "200002",
      listenerCount = 25L,
    )
    val popularEmpty = com.example.data.model.VoiceRoom(
      id = "r_empty",
      ownerId = "u_empty",
      title = "Empty Stage",
      roomCode = "300003",
      listenerCount = 0L,
    )
    val followedEmpty = com.example.data.model.VoiceRoom(
      id = "r_followed",
      ownerId = "u_friend",
      title = "Friend Room",
      roomCode = "400004",
      listenerCount = 0L,
    )
    val rooms = listOf(popularEmpty, popularBusy, followedEmpty, adminRoom)

    // Popular: admin room pinned #1 even with 0 listeners; busy room #2; empty non-admin rooms hidden
    val popular = SwarRoomViewModel.filterAndSortLobbyRooms(
      rooms = rooms,
      selectedTab = "लोकप्रिय",
      searchQuery = "",
      currentUserId = "viewer_1",
      isAdminUser = false,
      protectedAdminUids = setOf("admin_1"),
      activeRoomId = null,
      followedUserIds = setOf("u_friend"),
      recentRoomIds = listOf("r_empty", "r_busy"),
    )
    assertEquals(listOf("r_admin", "r_busy"), popular.map { it.id })

    // Popular includes user's own active room even if listenerCount is 0
    val popularWithActive = SwarRoomViewModel.filterAndSortLobbyRooms(
      rooms = rooms,
      selectedTab = "लोकप्रिय",
      searchQuery = "",
      currentUserId = "viewer_1",
      isAdminUser = false,
      protectedAdminUids = setOf("admin_1"),
      activeRoomId = "r_empty",
      followedUserIds = emptySet(),
      recentRoomIds = emptyList(),
    )
    assertEquals(listOf("r_admin", "r_busy", "r_empty"), popularWithActive.map { it.id })

    // Following: strictly shows rooms owned by followed users
    val following = SwarRoomViewModel.filterAndSortLobbyRooms(
      rooms = rooms,
      selectedTab = "फॉलोइंग",
      searchQuery = "",
      currentUserId = "viewer_1",
      isAdminUser = false,
      protectedAdminUids = setOf("admin_1"),
      activeRoomId = null,
      followedUserIds = setOf("u_friend"),
      recentRoomIds = emptyList(),
    )
    assertEquals(listOf("r_followed"), following.map { it.id })

    // Recent: strictly shows visited rooms in most-recent-first order
    val recent = SwarRoomViewModel.filterAndSortLobbyRooms(
      rooms = rooms,
      selectedTab = "हाल ही का",
      searchQuery = "",
      currentUserId = "viewer_1",
      isAdminUser = false,
      protectedAdminUids = setOf("admin_1"),
      activeRoomId = null,
      followedUserIds = emptySet(),
      recentRoomIds = listOf("r_followed", "r_empty"),
    )
    assertEquals(listOf("r_followed", "r_empty"), recent.map { it.id })
  }

  @Test
  fun luckyJackpotEngine_calculatesPayoutsLuckyBonusAndFormatting() {
    val bets = mapOf(
      com.example.ui.components.LuckyFruit.ORANGE to 1_000L,
      com.example.ui.components.LuckyFruit.STRAWBERRY to 2_000L,
    )

    // Standard 5x win on orange
    val orangeWin = com.example.ui.components.LuckySpinOutcome(
      winningFruit = com.example.ui.components.LuckyFruit.ORANGE,
      isLuckyBonus = false,
      bonusMultiplier = 1,
      landedRingIndex = com.example.ui.components.LuckyJackpotEngine.ringIndexForFruit(
        com.example.ui.components.LuckyFruit.ORANGE
      ),
    )
    assertEquals(5_000L, com.example.ui.components.LuckyJackpotEngine.calculatePayout(bets, orangeWin))

    // 45x strawberry with 2x Lucky bonus -> 2000 * 45 * 2 = 180,000
    val luckyStrawberry = com.example.ui.components.LuckySpinOutcome(
      winningFruit = com.example.ui.components.LuckyFruit.STRAWBERRY,
      isLuckyBonus = true,
      bonusMultiplier = 2,
      landedRingIndex = 4,
    )
    assertEquals(180_000L, com.example.ui.components.LuckyJackpotEngine.calculatePayout(bets, luckyStrawberry))

    // Losing fruit returns 0
    val mangoMiss = com.example.ui.components.LuckySpinOutcome(
      winningFruit = com.example.ui.components.LuckyFruit.MANGO,
      isLuckyBonus = false,
      bonusMultiplier = 1,
      landedRingIndex = 6,
    )
    assertEquals(0L, com.example.ui.components.LuckyJackpotEngine.calculatePayout(bets, mangoMiss))

    // Formatting helpers
    assertEquals("38,120,484", com.example.ui.components.LuckyJackpotEngine.formatCoinsComma(38_120_484L))
    assertEquals("1K", com.example.ui.components.LuckyJackpotEngine.formatChipShort(1_000L))
    assertEquals("1.5K", com.example.ui.components.LuckyJackpotEngine.formatChipShort(1_500L))
    assertEquals("1M", com.example.ui.components.LuckyJackpotEngine.formatChipShort(1_000_000L))

    // Weighted selection always returns a valid LuckyFruit
    val rng = kotlin.random.Random(42)
    repeat(50) {
      val picked = com.example.ui.components.LuckyJackpotEngine.pickWeightedFruit(rng)
      assertTrue(picked in com.example.ui.components.LuckyFruit.entries)
    }
  }

  @Test
  fun luckyJackpotEngine_rotatesLiveRoundsWithVariedFruitsAndSyncedSnapshots() {
    val epochMs = 1_704_067_200_000L
    val roundMs = com.example.ui.components.LuckyJackpotEngine.TOTAL_ROUND_DURATION_MS

    // BETTING -> SPINNING -> RESULT -> Next Round transitions match exact schedule
    val betting = com.example.ui.components.LuckyJackpotEngine.liveSnapshotForTime(epochMs + 1_000L)
    assertEquals(com.example.ui.components.LuckyGamePhase.BETTING, betting.phase)
    assertEquals(8, betting.secondsLeftInBetting)

    val spinning = com.example.ui.components.LuckyJackpotEngine.liveSnapshotForTime(epochMs + 10_200L)
    assertEquals(com.example.ui.components.LuckyGamePhase.SPINNING, spinning.phase)
    assertEquals(betting.roundId, spinning.roundId)
    assertTrue(spinning.spinHighlightIndex in 0 until com.example.ui.components.LuckyJackpotEngine.ringFruits.size)

    val result = com.example.ui.components.LuckyJackpotEngine.liveSnapshotForTime(epochMs + 12_500L)
    assertEquals(com.example.ui.components.LuckyGamePhase.RESULT, result.phase)
    assertEquals(betting.roundId, result.roundId)
    assertEquals(result.outcome.landedRingIndex, result.spinHighlightIndex)

    val nextRound = com.example.ui.components.LuckyJackpotEngine.liveSnapshotForTime(epochMs + roundMs + 500L)
    assertEquals(betting.roundId + 1L, nextRound.roundId)
    assertEquals(betting.dailyRoundNumber + 1, nextRound.dailyRoundNumber)
    assertEquals(com.example.ui.components.LuckyGamePhase.BETTING, nextRound.phase)
    assertTrue(nextRound.poolAmount > betting.poolAmount)

    // Deterministic sync across clients for the same roundId
    assertEquals(betting.outcome, spinning.outcome)
    assertEquals(spinning.outcome, result.outcome)

    // Across 60 consecutive rounds, multiple distinct fruits win naturally ("कभी यह कभी वह")
    val distinctWinners = (100L until 160L)
      .map { com.example.ui.components.LuckyJackpotEngine.outcomeForRound(it).winningFruit }
      .toSet()
    assertTrue("Expected at least 5 distinct winning fruits, got $distinctWinners", distinctWinners.size >= 5)

    // Recent history pulls real past round outcomes & attaches player's won coins
    val history = com.example.ui.components.LuckyJackpotEngine.recentHistoryRecords(
      beforeRoundId = 120L,
      count = 8,
      playerWinsByRoundId = mapOf(119L to 15_000L),
    )
    assertEquals(8, history.size)
    assertEquals(119L, history.first().roundId)
    assertEquals(15_000L, history.first().wonCoins)
    assertEquals(
      com.example.ui.components.LuckyJackpotEngine.outcomeForRound(119L).winningFruit,
      history.first().fruit,
    )
  }
}
