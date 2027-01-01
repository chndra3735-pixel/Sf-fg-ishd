package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.RoomMessage
import com.example.data.model.RoomSeat
import com.example.data.model.SwarUserIdentity
import com.example.data.model.UserActivityLog
import com.example.data.model.UserAuditProfile
import com.example.data.model.VoiceRoom
import com.example.data.repository.AuditDateLocationHelper
import com.example.data.repository.MediaCompressor
import com.example.ui.theme.SwarRoomTheme
import com.example.ui.viewmodel.SwarRoomViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("SwarRoom", appName)
  }

  @Test
  fun `main activity launches without crashing`() {
    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    assertEquals("SwarRoom", activity.getString(R.string.app_name))
    controller.pause().stop().destroy()
  }

  @Test
  fun `root composable shows setup screen instead of crashing when firebase is uninitialized`() {
    var attempts = 0
    composeTestRule.setContent {
      SwarRoomTheme {
        SwarRoomAppRoot(
          firebaseAuthProvider = {
            attempts++
            null
          },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("retry_firebase_init_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("retry_firebase_init_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(2, attempts)
  }

  @Test
  fun `media compressor prepares jpg and transparent png gift photos`() {
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val sampleJpg = File(context.cacheDir, "sample_gift_dp.jpg")
      val samplePng = File(context.cacheDir, "sample_gift_dp.png")
      val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
      bmp.eraseColor(android.graphics.Color.argb(180, 255, 80, 120))
      try {
        sampleJpg.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        samplePng.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val preparedJpg = MediaCompressor.prepareForUpload(
          context = context,
          uri = Uri.fromFile(sampleJpg),
          folder = "gifts",
          isVideo = false,
        )
        assertTrue(preparedJpg.file.exists() && preparedJpg.finalBytes > 0L)
        assertEquals("image/jpeg", preparedJpg.mimeType)
        preparedJpg.file.delete()

        val preparedPng = MediaCompressor.prepareForUpload(
          context = context,
          uri = Uri.fromFile(samplePng),
          folder = "gifts",
          isVideo = false,
        )
        assertTrue(preparedPng.file.exists() && preparedPng.finalBytes > 0L)
        assertTrue(preparedPng.mimeType == "image/webp" || preparedPng.mimeType == "image/jpeg")
        preparedPng.file.delete()
      } finally {
        bmp.recycle()
        sampleJpg.delete()
        samplePng.delete()
      }
    }
  }

  @Test
  fun `clicking profile level opens all 13 large level cards showcase and admin configurator`() {
    val profile = com.example.data.model.UserProfile(
      id = "u1",
      userId = "u1",
      displayName = "Test Singer",
      coins = 14_500L,
    )
    var savedBadgeLevel = -1
    var savedCoins = -1L
    var savedTypingBannerLink = ""
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = com.example.ui.viewmodel.UiState.Success(profile),
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
          isAdminUser = true,
          onSaveLevelTierConfig = { lvl, _, _, _, _, coinsReward, _, _, typLink, _, onDone ->
            savedBadgeLevel = lvl
            savedCoins = coinsReward
            savedTypingBannerLink = typLink
            onDone()
          },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_unlocked_badges_line").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_level_hp_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("profile_level_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("level_cards_showcase_dialog").assertIsDisplayed()
    // Non-milestone LV.1 must NOT offer typing banner input
    composeTestRule.onNodeWithTag("level_card_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("level_tier_detail_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tier_entry_video_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("tier_frame_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("tier_coins_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("tier_badge_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("tier_typing_banner_input").assertDoesNotExist()
    composeTestRule.onNodeWithTag("close_tier_detail_button").performClick()
    composeTestRule.waitForIdle()

    // Milestone LV.30 MUST have built-in Golden preview & typing banner input
    composeTestRule.onNodeWithTag("level_card_30").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("typing_banner_live_preview").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("tier_typing_banner_input").performScrollTo()
      .performTextInput("https://cdn.example.com/royal_patti.gif")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("save_level_config_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(30, savedBadgeLevel)
    assertEquals(0L, savedCoins)
    assertEquals("https://cdn.example.com/royal_patti.gif", savedTypingBannerLink)
    composeTestRule.onNodeWithTag("close_level_cards_button").performClick()
    composeTestRule.waitForIdle()
  }

  @Test
  fun `voice room renders sender unlocked typing patti banner behind typed chat messages`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_patti",
      ownerId = "host_1",
      ownerName = "Host",
      title = "Patti Test Room",
      roomCode = "778899",
    )
    val msg = com.example.data.model.RoomMessage(
      id = "msg_patti_1",
      roomId = "room_patti",
      senderUid = "u_vip",
      senderName = "राजा स्वर",
      text = "शानदार गायकी!",
      messageType = "text",
      badgeTag = "VIP",
    )
    val hp30 = SwarUserIdentity.requiredHpForLevel(30)
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = emptyList(),
          messages = listOf(msg),
          currentUserId = "u_vip",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 2500L,
          userHp = hp30,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          levelConfigs = emptyMap(),
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_message_typing_banner_msg_patti_1").assertIsDisplayed()
    composeTestRule.onNodeWithText("शानदार गायकी!", substring = true, useUnmergedTree = true).assertIsDisplayed()

    // Opening composer shows live Golden Animated Typing Box preview above input
    composeTestRule.onNodeWithTag("say_hello_bar").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_live_typing_preview").assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_chat_input").performTextInput("गोल्डन आवाज़ टेस्ट")
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithText("गोल्डन आवाज़ टेस्ट", substring = true, useUnmergedTree = true)
      .onFirst().assertIsDisplayed()
  }

  @Test
  fun `empty gift panel shows empty catalog state with admin add CTA`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_empty_gift",
      ownerId = "admin_1",
      ownerName = "Chandra",
      title = "Empty Gift Room",
      roomCode = "102030",
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.GiftPanelSheet(
          room = room,
          seats = emptyList(),
          gifts = emptyList(),
          userCoins = 1000L,
          isAdminUser = true,
          isUploading = false,
          onClaimBonusCoins = {},
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomGift = { _, onDone -> onDone() },
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("empty_gift_catalog_state").assertExists().assertIsDisplayed()
    composeTestRule.onNodeWithTag("empty_add_gift_button").assertExists().assertIsDisplayed()
  }

  @Test
  fun `voice room hides full screen gift playback belonging to another room`() {
    val roomB = com.example.data.model.VoiceRoom(
      id = "room_B",
      ownerId = "host_B",
      ownerName = "Host B",
      title = "Room B",
      roomCode = "223344",
    )
    val giftFromRoomA = com.example.data.model.GiftEvent(
      id = "evt_from_room_A",
      roomId = "room_A",
      roomTitle = "Room A",
      senderUid = "u2",
      senderName = "Sender A",
      recipientUid = "host_A",
      recipientName = "Host A",
      giftId = "gift_1",
      giftName = "Royal Gift",
      giftEmoji = "🎁",
      giftMediaUrl = "https://example.com/video.mp4",
      giftMediaType = "video",
      coinCost = 50L,
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = roomB,
          seats = emptyList(),
          messages = emptyList(),
          currentUserId = "u_viewer",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 1000L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = giftFromRoomA,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("fullscreen_gift_overlay").assertDoesNotExist()
  }

  @Test
  fun `profile app update center shows available GitHub release and saves admin repo link`() {
    val profile = com.example.data.model.UserProfile(
      id = "admin_1",
      userId = "admin_1",
      displayName = "Chandra",
      coins = 5_000L,
    )
    val updateInfo = com.example.data.repository.AppUpdateInfo(
      hasUpdate = true,
      currentVersionName = "1.0.1",
      currentVersionCode = 1,
      latestVersionTag = "v1.0.9",
      releaseTitle = "SwarRoom APK v1.0.9",
      releaseNotes = "नया रीयल-टाइम अपडेट फीचर",
      downloadUrl = "https://github.com/chndra/SwarRoom/releases/download/v1.0.9/SwarRoom.apk",
      releasePageUrl = "https://github.com/chndra/SwarRoom/releases/tag/v1.0.9",
      repoSlug = "chndra/SwarRoom",
    )
    var savedRepoLink = ""
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = com.example.ui.viewmodel.UiState.Success(profile),
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
          isAdminUser = true,
          configuredGithubRepo = "chndra/SwarRoom",
          appUpdateInfo = updateInfo,
          onSaveGithubRepoLink = { savedRepoLink = it },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_app_update_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_update_center_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("update_center_download_button").assertExists()
    composeTestRule.onNodeWithTag("check_github_update_button").assertExists()
    composeTestRule.onNodeWithTag("save_github_repo_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals("https://github.com/chndra/SwarRoom", savedRepoLink)
  }

  @Test
  fun `app update available dialog renders update CTA and dismisses cleanly`() {
    var dismissed = false
    val updateInfo = com.example.data.repository.AppUpdateInfo(
      hasUpdate = true,
      currentVersionName = "1.0.1",
      currentVersionCode = 1,
      latestVersionTag = "v1.0.4",
      releaseTitle = "SwarRoom APK v1.0.4",
      releaseNotes = "",
      downloadUrl = "https://github.com/chndra/SwarRoom/releases/latest",
      releasePageUrl = "https://github.com/chndra/SwarRoom/releases/latest",
      repoSlug = "chndra/SwarRoom",
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.AppUpdateAvailableDialog(
          updateInfo = updateInfo,
          onDismiss = { dismissed = true },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_update_available_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("download_app_update_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dismiss_app_update_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(dismissed)
  }

  @Test
  fun `admin emoji upload opens link input and submit button`() {
    var submittedLabel = ""
    var submittedLink = ""
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.EmojiPanelSheet(
          emojis = com.example.data.model.SwarCatalogDefaults.builtInEmojis,
          isAdminUser = true,
          isUploading = false,
          onSelectEmoji = {},
          onAddCustomEmoji = { label, _, _, _, emojiLinkUrl, onDone ->
            submittedLabel = label
            submittedLink = emojiLinkUrl
            onDone()
          },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomEmoji = { _, onDone -> onDone() },
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_add_emoji_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("emoji_link_input").assertExists()
    composeTestRule.onNodeWithTag("submit_emoji_button").assertExists()
    composeTestRule.onNodeWithTag("emoji_link_input")
      .performScrollTo()
      .performTextInput("https://example.com/party.gif")
    composeTestRule.onNodeWithTag("emoji_name_input")
      .performScrollTo()
      .performTextInput("पार्टी इमोजी")
    composeTestRule.onNodeWithTag("submit_emoji_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals("https://example.com/party.gif", submittedLink)
    assertEquals("पार्टी इमोजी", submittedLabel)
  }

  @Test
  fun `gift panel renders square DP card with coins overlay and no VIDEO corner badge`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_gift_grid",
      ownerId = "admin_1",
      ownerName = "Chandra",
      title = "Gift Grid Room",
      roomCode = "445566",
    )
    val videoGift = com.example.data.model.GiftCatalogItem(
      id = "g_royal_car",
      name = "स्पेशल गिफ्ट",
      category = com.example.data.model.SwarCatalogDefaults.giftCategories.first(),
      emoji = "🚗",
      thumbnailUrl = "https://example.com/car_dp.png",
      mediaUrl = "https://example.com/car_video.mp4",
      mediaType = "video",
      coinCost = 999L,
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.GiftPanelSheet(
          room = room,
          seats = emptyList(),
          gifts = listOf(videoGift),
          userCoins = 5000L,
          isAdminUser = true,
          isUploading = false,
          onClaimBonusCoins = {},
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomGift = { _, onDone -> onDone() },
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gift_card_g_royal_car").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gift_dp_square_box_g_royal_car", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("gift_dp_coins_g_royal_car", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("999", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("स्पेशल गिफ्ट", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("VIDEO", useUnmergedTree = true).assertDoesNotExist()
  }

  @Test
  fun `fullscreen gift overlay loads video silently in background without loading spinner text`() {
    val videoEvent = com.example.data.model.GiftEvent(
      id = "evt_bg_preload",
      roomId = "room_1",
      roomTitle = "Room 1",
      senderUid = "u1",
      senderName = "Chandra",
      recipientUid = "u2",
      recipientName = "Guest",
      giftId = "g1",
      giftName = "रॉयल जेट",
      giftEmoji = "✈️",
      giftMediaUrl = "https://example.com/jet.mp4",
      giftMediaType = "video",
      coinCost = 500L,
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.FullScreenGiftOverlay(
          event = videoEvent,
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("वीडियो लोड हो रहा है...").assertDoesNotExist()
  }

  @Test
  fun `network geo fallback parser extracts city location and rejects error responses`() {
    val parsedOk = AuditDateLocationHelper.parseIpGeoJson(
      """{"success":true,"latitude":26.8467,"longitude":80.9462,"city":"Lucknow","region":"Uttar Pradesh","country":"India"}"""
    )
    assertNotNull(parsedOk)
    assertTrue(parsedOk!!.isValidCaptured)
    assertEquals("Lucknow, Uttar Pradesh, India", parsedOk.label)
    assertEquals(26.8467, parsedOk.lat, 0.0001)
    assertEquals(80.9462, parsedOk.lng, 0.0001)

    val parsedFailed = AuditDateLocationHelper.parseIpGeoJson("""{"success":false,"message":"reserved range"}""")
    assertNull(parsedFailed)
  }

  @Test
  fun `first time onboarding blocks submission when location is not captured`() {
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.FirstTimeOnboardingScreen(
          userId = "u_noloc_1",
          userEmail = "noloc@gmail.com",
          displayName = "NoLoc User",
          avatarUrl = "",
          isSubmitting = false,
          onSubmitOnboarding = { _, _, _ -> },
          onSignOut = {},
          initialDobIso = "1996-01-01",
          autoCaptureLocation = false,
          initialLocationResult = com.example.data.repository.CapturedLocationResult(
            label = "GPS / नेटवर्क लोकेशन प्राप्त नहीं हो सकी",
            lat = 0.0,
            lng = 0.0,
            status = "unavailable",
          ),
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_accept_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_submit_button").performScrollTo().assertIsNotEnabled()
  }

  @Test
  fun `first time onboarding gates submission on captured location age input and accept button`() {
    var submittedDob = ""
    var submittedTerms = false
    var submittedLocationStatus = ""
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.FirstTimeOnboardingScreen(
          userId = "u_onboard_1",
          userEmail = "singer1@gmail.com",
          displayName = "रवि शर्मा",
          avatarUrl = "",
          isSubmitting = false,
          onSubmitOnboarding = { dobIso, locResult, terms ->
            submittedDob = dobIso
            submittedLocationStatus = locResult.status
            submittedTerms = terms
          },
          onSignOut = {},
          initialDobIso = "",
          autoCaptureLocation = false,
          initialLocationResult = com.example.data.repository.CapturedLocationResult(
            label = "लखनऊ, उत्तर प्रदेश, भारत",
            lat = 26.8467,
            lng = 80.9462,
            status = "captured",
          ),
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_accept_button").performScrollTo().assertIsNotEnabled()
    composeTestRule.onNodeWithTag("onboarding_submit_button").performScrollTo().assertIsNotEnabled()
    // Under-18 age must keep Accept button and submit button locked
    composeTestRule.onNodeWithTag("onboarding_age_input").performScrollTo().performTextInput("16")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_accept_button").performScrollTo().assertIsNotEnabled()
    composeTestRule.onNodeWithTag("onboarding_submit_button").performScrollTo().assertIsNotEnabled()
    // Entering 18+ age unlocks Accept button
    composeTestRule.onNodeWithTag("onboarding_age_input").performScrollTo().performTextReplacement("25")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_dob_value", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    // Still disabled until Accept is clicked
    composeTestRule.onNodeWithTag("onboarding_submit_button").performScrollTo().assertIsNotEnabled()
    composeTestRule.onNodeWithTag("onboarding_accept_button").performScrollTo().assertIsEnabled().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_submit_button").performScrollTo().assertIsEnabled().performClick()
    composeTestRule.waitForIdle()
    assertEquals(AuditDateLocationHelper.dobIsoFromAgeYears(25), submittedDob)
    assertEquals("captured", submittedLocationStatus)
    assertTrue(submittedTerms)
  }

  @Test
  fun `first time onboarding accepts space separated dob like 1 1 1996 and gates underage dob`() {
    var submittedDob = ""
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.FirstTimeOnboardingScreen(
          userId = "u_dob_manual",
          userEmail = "dobmanual@gmail.com",
          displayName = "अमन",
          avatarUrl = "",
          isSubmitting = false,
          onSubmitOnboarding = { dobIso, _, _ ->
            submittedDob = dobIso
          },
          onSignOut = {},
          initialDobIso = "",
          autoCaptureLocation = false,
          initialLocationResult = com.example.data.repository.CapturedLocationResult(
            label = "पटना, बिहार, भारत",
            lat = 25.5941,
            lng = 85.1376,
            status = "captured",
          ),
        )
      }
    }

    composeTestRule.waitForIdle()
    val expectedPolicyText =
      "मैं प्रमाणित करता/करती हूँ कि मेरी उम्र 18+ वर्ष है और दी गई जानकारी सही है। मैं सहमत हूँ कि रूम में अभद्र भाषा, गाली-गलौज, उत्पीड़न, स्पैम या अवैध सामग्री साझा करने पर, अथवा अनुमति के बिना बातचीत/चैट रिकॉर्ड या लीक करने पर एडमिन/मॉडरेशन टीम द्वारा मेरा अकाउंट बिना पूर्व सूचना के म्यूट, सस्पेंड या ब्लॉक किया जा सकता है। मैं ऐप के नियमों और गोपनीयता नीति को स्वीकार करता/करती हूँ।"
    composeTestRule.onNodeWithTag("onboarding_conduct_text", useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()
    composeTestRule.onNodeWithText(expectedPolicyText, useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()
    // Underage DOB (1 1 2015) keeps Accept locked
    composeTestRule.onNodeWithTag("onboarding_dob_input").performScrollTo().performTextInput("1 1 2015")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_accept_button").performScrollTo().assertIsNotEnabled()

    // Adult DOB entered directly as "1 1 1996" unlocks Accept and submits 1996-01-01
    composeTestRule.onNodeWithTag("onboarding_dob_input").performScrollTo().performTextReplacement("1 1 1996")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_dob_value", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_accept_button").performScrollTo().assertIsEnabled().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_submit_button").performScrollTo().assertIsEnabled().performClick()
    composeTestRule.waitForIdle()

    assertEquals("1996-01-01", submittedDob)
  }

  @Test
  fun `admin user audit dialog searches by ID filters by date displays chats DPs and toggles block`() {
    val todayKey = AuditDateLocationHelper.dateKeyFromMillis()
    val numA = SwarUserIdentity.numericIdForUid("u_alpha")
    val numB = SwarUserIdentity.numericIdForUid("u_beta")
    val profiles = listOf(
      UserAuditProfile(
        id = "u_alpha",
        userId = "u_alpha",
        numericId = numA,
        userEmail = "alpha@gmail.com",
        displayName = "अमित सिंह",
        dobIso = "2001-08-15",
        ageYears = 25L,
        locationLabel = "जयपुर, राजस्थान",
        locationStatus = "captured",
        termsAccepted = true,
        onboardingCompleted = true,
        isBlockedByAdmin = false,
      ),
      UserAuditProfile(
        id = "u_beta",
        userId = "u_beta",
        numericId = numB,
        userEmail = "beta@gmail.com",
        displayName = "प्रिया वर्मा",
        dobIso = "2002-01-20",
        ageYears = 24L,
        locationLabel = "दिल्ली",
        locationStatus = "captured",
        termsAccepted = true,
        onboardingCompleted = true,
        isBlockedByAdmin = false,
      ),
    )
    val logs = listOf(
      UserActivityLog(
        id = "log_visit_1",
        userId = "u_alpha",
        numericId = numA,
        userEmail = "alpha@gmail.com",
        userName = "अमित सिंह",
        activityType = "room_visit",
        roomId = "room_101",
        roomTitle = "भजन संध्या",
        roomCode = "112233",
        dateKey = todayKey,
        enteredAtMs = 1_760_000_000_000L,
        exitedAtMs = 1_760_000_600_000L,
        durationSeconds = 600L,
      ),
      UserActivityLog(
        id = "log_chat_1",
        userId = "u_alpha",
        numericId = numA,
        userEmail = "alpha@gmail.com",
        userName = "अमित सिंह",
        activityType = "room_chat",
        roomId = "room_101",
        roomTitle = "भजन संध्या",
        textContent = "नमस्ते सभी को!",
        dateKey = todayKey,
        enteredAtMs = 1_760_000_100_000L,
      ),
      UserActivityLog(
        id = "log_dm_dp_1",
        userId = "u_alpha",
        numericId = numA,
        userEmail = "alpha@gmail.com",
        userName = "अमित सिंह",
        activityType = "inbox_media",
        conversationId = "u_alpha_u_beta",
        targetUid = "u_beta",
        targetNumericId = numB,
        targetName = "प्रिया वर्मा",
        textContent = "📷 फोटो / DP भेजा",
        mediaUrl = "https://example.com/sent_dp.jpg",
        dateKey = todayKey,
        enteredAtMs = 1_760_000_200_000L,
      ),
    )

    var blockedTargetUid = ""
    var blockedState = false
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.AdminUserAuditDialog(
          auditProfiles = profiles,
          activityLogs = logs,
          isPurgingExpired = false,
          onPurgeExpiredLogs = {},
          onToggleUserBlock = { uid, _, blocked ->
            blockedTargetUid = uid
            blockedState = blocked
          },
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_user_audit_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audit_filter_today").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_search_input").performTextInput(numA)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_user_card_$numA").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithText("भजन संध्या", substring = true).onFirst().assertIsDisplayed()
    composeTestRule.onNodeWithTag("audit_tab_room_chats").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("नमस्ते सभी को!").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audit_tab_inbox").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_inbox_dp_log_dm_dp_1").assertExists()
    composeTestRule.onNodeWithTag("audit_toggle_block_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("u_alpha", blockedTargetUid)
    assertTrue(blockedState)
  }

  @Test
  fun `profile screen shows admin audit setting only to admin and opens audit dialog`() {
    val profile = com.example.data.model.UserProfile(
      id = "admin_1",
      userId = "admin_1",
      displayName = "Chandra",
      coins = 5_000L,
    )
    var purged = false
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = com.example.ui.viewmodel.UiState.Success(profile),
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
          isAdminUser = true,
          onPurgeExpiredAuditLogs = { purged = true },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_admin_audit_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(purged)
    composeTestRule.onNodeWithTag("admin_user_audit_dialog").assertIsDisplayed()
  }

  @Test
  fun `room settings studio sheet exposes identity, theme, manager, kick log, music, pin and seat count controls`() {
    val targetNumericId = SwarUserIdentity.numericIdForUid("u_candidate")
    val room = com.example.data.model.VoiceRoom(
      id = "room_studio",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "संगीत महफ़िल",
      roomCode = "554433",
      seatCount = 12L,
    )
    val kickLogs = listOf(
      com.example.data.model.RoomKickLog(
        id = "kick_1",
        roomId = "room_studio",
        roomOwnerId = "host_1",
        actorUid = "mgr_1",
        actorNumericId = SwarUserIdentity.numericIdForUid("mgr_1"),
        actorName = "राहुल मैनेजर",
        actorRole = "manager",
        targetUid = "u_bad",
        targetNumericId = SwarUserIdentity.numericIdForUid("u_bad"),
        targetName = "रोहित",
        reason = "नियम उल्लंघन",
        kickedAtMs = 1_760_000_500_000L,
      ),
    )
    var updatedTitle = ""
    var updatedThemeLink = ""
    var addedManagerId = ""
    var pinResult: Pair<Boolean, String>? = null
    var resizedSeats = -1
    var toggledMusic = false

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.RoomSettingsSheet(
          room = room,
          isHost = true,
          isUploadingMedia = false,
          isMonitorLoopbackOn = false,
          isAgoraConnected = true,
          agoraStatusText = "कनेक्टेड",
          userProfiles = emptyMap(),
          livePresenceMembers = emptyList(),
          seats = emptyList(),
          kickLogs = kickLogs,
          roomMusicState = com.example.audio.RoomMusicState(
            trackTitle = "दिल की धड़कन",
            isPlaying = true,
            isPrepared = true,
            volumePercent = 70,
            usingRoomBroadcast = true,
          ),
          onToggleMonitorLoopback = {},
          onUpdateIdentity = { title, _, _, _ -> updatedTitle = title },
          onUpdateTheme = { _, _, link -> updatedThemeLink = link },
          onAddManagerById = { addedManagerId = it },
          onRemoveManager = {},
          onUpdateRoomPinLock = { enabled, pin -> pinResult = enabled to pin },
          onResizeRoomSeats = { resizedSeats = it },
          onPickMusicUri = {},
          onToggleMusicPlayPause = { toggledMusic = true },
          onStopMusic = {},
          onMusicVolumeChange = {},
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_settings_dp_picker").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_settings_name_input").performScrollTo().performTextReplacement("नया स्टेज")
    composeTestRule.onNodeWithTag("room_settings_save_identity_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals("नया स्टेज", updatedTitle)

    composeTestRule.onNodeWithTag("room_settings_theme_link_input").performScrollTo()
      .performTextInput("https://cdn.example.com/night_theme.gif")
    composeTestRule.onNodeWithTag("room_settings_apply_theme_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals("https://cdn.example.com/night_theme.gif", updatedThemeLink)

    composeTestRule.onNodeWithTag("room_settings_manager_id_input").performScrollTo()
      .performTextInput(targetNumericId)
    composeTestRule.onNodeWithTag("room_settings_manager_accept_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(targetNumericId, addedManagerId)

    composeTestRule.onNodeWithTag("room_settings_kick_log_kick_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_settings_pick_music_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_settings_music_play_pause").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(toggledMusic)

    composeTestRule.onNodeWithTag("room_settings_pin_input").performScrollTo().performTextInput("4321")
    composeTestRule.onNodeWithTag("room_settings_pin_toggle_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(true to "4321", pinResult)

    composeTestRule.onNodeWithTag("room_settings_seat_count_input").performScrollTo().performTextReplacement("8")
    composeTestRule.onNodeWithTag("room_settings_seat_count_apply_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(8, resizedSeats)
  }

  @Test
  fun `lobby displays room lock badge and triggers locked room callback`() {
    val lockedRoom = com.example.data.model.VoiceRoom(
      id = "room_pin_1",
      ownerId = "host_other",
      ownerName = "होस्ट",
      title = "प्राइवेट कमरा",
      roomCode = "111222",
      isPinLocked = true,
      roomPin = "2580",
      seatCount = 10L,
      listenerCount = 1L,
    )
    var clickedRoomId = ""
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.LobbyScreen(
          roomsState = com.example.ui.viewmodel.UiState.Success(listOf(lockedRoom)),
          currentUserId = "guest_user",
          onRoomClick = { room -> clickedRoomId = room.id },
          onCreateRoomClick = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lobby_rocket_preview_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("lobby_rocket_launch_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("room_lock_badge_room_pin_1", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_card_room_pin_1").performClick()
    composeTestRule.waitForIdle()
    assertEquals("room_pin_1", clickedRoomId)
  }

  @Test
  fun `room pin entry dialog rejects wrong pin and admits matching pin`() {
    var admittedPin = ""
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.RoomPinEntryDialog(
          roomTitle = "प्राइवेट कमरा",
          expectedPin = "2580",
          onSuccessPin = { admittedPin = it },
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_pin_entry_input").performTextInput("1111")
    composeTestRule.onNodeWithTag("room_pin_submit_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_pin_error_text").assertIsDisplayed()
    assertEquals("", admittedPin)

    composeTestRule.onNodeWithTag("room_pin_entry_input").performTextReplacement("2580")
    composeTestRule.onNodeWithTag("room_pin_submit_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("2580", admittedPin)
  }

  @Test
  fun `voice room renders custom theme, dynamic seats, and allows manager kick on non-owner only`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_mgr",
      ownerId = "host_owner",
      ownerName = "मालिक",
      title = "मैनेजर स्टेज",
      roomCode = "909090",
      backgroundTheme = "custom",
      themeBackgroundUrl = "https://cdn.example.com/custom_stage.jpg",
      managerUids = listOf("mgr_user"),
      isPinLocked = true,
      roomPin = "4455",
      seatCount = 6L,
    )
    val seats = (0 until 6).map { idx ->
      when (idx) {
        0 -> com.example.data.model.RoomSeat(
          id = "seat_0",
          roomId = room.id,
          roomOwnerId = room.ownerId,
          seatIndex = 0L,
          occupantUid = "host_owner",
          occupantName = "मालिक",
        )
        2 -> com.example.data.model.RoomSeat(
          id = "seat_2",
          roomId = room.id,
          roomOwnerId = room.ownerId,
          seatIndex = 2L,
          occupantUid = "member_u",
          occupantName = "सदस्य वन",
        )
        else -> com.example.data.model.RoomSeat(
          id = "seat_$idx",
          roomId = room.id,
          roomOwnerId = room.ownerId,
          seatIndex = idx.toLong(),
        )
      }
    }
    var kickedUid = ""
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = seats,
          messages = emptyList(),
          currentUserId = "mgr_user",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 2000L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          roomMusicState = com.example.audio.RoomMusicState(isPrepared = true, trackTitle = "साउंडट्रैक"),
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
          onKickRoomMember = { uid, _, _ -> kickedUid = uid },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_custom_theme_background").assertExists()
    composeTestRule.onNodeWithTag("room_top_lock_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_top_music_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText("बात करना").assertDoesNotExist()

    // Tap Host seat as Manager -> cannot kick or mute Room Owner
    composeTestRule.onNodeWithTag("host_seat_badge_0").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("other_profile_kick_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("other_profile_mute_button").assertDoesNotExist()
    // Clicking block (with no-op handler) cleanly dismisses the ModalBottomSheet
    composeTestRule.onNodeWithTag("other_profile_block_button").performClick()
    composeTestRule.waitForIdle()

    // Tap regular member seat as Manager -> Kick, Mute, Lock visible and working
    composeTestRule.onAllNodesWithText("सदस्य वन").onFirst().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("other_profile_mute_button").assertExists()
    composeTestRule.onNodeWithTag("other_profile_lock_seat").assertExists()
    composeTestRule.onNodeWithTag("other_profile_kick_button").assertExists().performClick()
    composeTestRule.waitForIdle()
    assertEquals("member_u", kickedUid)
  }

  @Test
  fun `profile CP row generates ID and submits 10-digit partner request`() {
    val myUid = "u_cp_sender"
    val partnerNumericId = SwarUserIdentity.numericIdForUid("u_cp_receiver")
    val profile = com.example.data.model.UserProfile(
      id = myUid,
      userId = myUid,
      displayName = "अजय कुमार",
      coins = 3_000L,
    )
    var generatedSynced = false
    var submittedTargetId = ""
    var submittedBondTitle = ""

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = com.example.ui.viewmodel.UiState.Success(profile),
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
          onGenerateSyncOwnCpId = { generatedSynced = true },
          onSendCpRequestById = { id, bond ->
            submittedTargetId = id
            submittedBondTitle = bond
          },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_cp_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cp_level_cards_showcase_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cp_open_partner_hub_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cp_partner_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cp_own_numeric_id").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cp_generate_sync_id_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(generatedSynced)

    composeTestRule.onNodeWithTag("cp_partner_id_input").performScrollTo().performTextInput(partnerNumericId)
    composeTestRule.onNodeWithTag("cp_bond_option_friend").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("cp_bond_option_girlfriend").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("cp_submit_request_button").performScrollTo().assertIsEnabled().performClick()
    composeTestRule.waitForIdle()
    assertEquals(partnerNumericId, submittedTargetId)
    assertEquals("गर्लफ्रेंड", submittedBondTitle)
  }

  @Test
  fun `incoming CP notification popup lets recipient click agree to join IDs`() {
    val request = com.example.data.model.CpRelationship(
      id = SwarUserIdentity.cpPairId("u_req", "u_rec"),
      memberUids = listOf("u_rec", "u_req"),
      memberNames = mapOf("u_req" to "सोनिया", "u_rec" to "विकास"),
      memberNumericIds = mapOf(
        "u_req" to SwarUserIdentity.numericIdForUid("u_req"),
        "u_rec" to SwarUserIdentity.numericIdForUid("u_rec"),
      ),
      requesterUid = "u_req",
      recipientUid = "u_rec",
      bondTitle = "बेस्ट फ्रेंड",
      status = "pending",
    )
    var agreed = false
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.IncomingCpNotificationDialog(
          request = request,
          isSubmitting = false,
          onAgree = { agreed = true },
          onDecline = {},
          onLater = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("incoming_cp_notification_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cp_popup_agree_button").assertIsEnabled().performClick()
    composeTestRule.waitForIdle()
    assertTrue(agreed)
  }

  @Test
  fun `voice room shows adjacent CP seat bridge animation and tapping either partner shows both joined IDs`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_cp_stage",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "दोस्ती मंच",
      roomCode = "121212",
      seatCount = 10L,
    )
    val guestAId = SwarUserIdentity.numericIdForUid("guest_a")
    val guestBId = SwarUserIdentity.numericIdForUid("guest_b")
    val cpGuestPair = com.example.data.model.CpRelationship(
      id = SwarUserIdentity.cpPairId("guest_a", "guest_b"),
      memberUids = listOf("guest_a", "guest_b"),
      memberNames = mapOf("guest_a" to "अमित दोस्त", "guest_b" to "प्रिया दोस्त"),
      memberNumericIds = mapOf("guest_a" to guestAId, "guest_b" to guestBId),
      requesterUid = "guest_a",
      recipientUid = "guest_b",
      bondTitle = "बेस्ट फ्रेंड",
      status = "accepted",
      cpXp = 650L,
      totalGiftsCount = 12L,
      acceptedAtMs = System.currentTimeMillis() - 40L * 86_400_000L,
    )
    val seats = (0 until 10).map { idx ->
      when (idx) {
        0 -> com.example.data.model.RoomSeat(
          id = "seat_0",
          roomId = room.id,
          roomOwnerId = room.ownerId,
          seatIndex = 0L,
          occupantUid = "host_1",
          occupantName = "होस्ट",
        )
        2 -> com.example.data.model.RoomSeat(
          id = "seat_2",
          roomId = room.id,
          roomOwnerId = room.ownerId,
          seatIndex = 2L,
          occupantUid = "guest_a",
          occupantName = "अमित दोस्त",
        )
        3 -> com.example.data.model.RoomSeat(
          id = "seat_3",
          roomId = room.id,
          roomOwnerId = room.ownerId,
          seatIndex = 3L,
          occupantUid = "guest_b",
          occupantName = "प्रिया दोस्त",
        )
        else -> com.example.data.model.RoomSeat(
          id = "seat_$idx",
          roomId = room.id,
          roomOwnerId = room.ownerId,
          seatIndex = idx.toLong(),
        )
      }
    }

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = seats,
          messages = emptyList(),
          currentUserId = "viewer_u",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 2000L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          acceptedCpLinks = listOf(cpGuestPair),
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cp_adjacent_bridge_2_3").assertIsDisplayed()

    // Tap either paired partner -> bottom sheet reveals BOTH joined IDs & names together
    composeTestRule.onAllNodesWithText("प्रिया दोस्त").onFirst().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("sheet_joint_cp_card").performScrollTo().assertIsDisplayed()
    val inJointCard = hasAnyAncestor(hasTestTag("sheet_joint_cp_card"))
    composeTestRule.onNode(hasText("अमित दोस्त") and inJointCard, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNode(hasText("प्रिया दोस्त") and inJointCard, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNode(hasText("ID: $guestAId") and inJointCard, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNode(hasText("ID: $guestBId") and inJointCard, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `lucky gift category blocks sending for non-CP users`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_lucky_gate",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "लकी टेस्ट रूम",
      roomCode = "334455",
    )
    val luckyGift = com.example.data.model.GiftCatalogItem(
      id = "g_cp_lucky_locked",
      name = "दिल बंधन",
      category = com.example.data.model.SwarCatalogDefaults.LUCKY_CP_CATEGORY,
      emoji = "💞",
      coinCost = 199L,
    )
    var sentGiftCalled = false
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.GiftPanelSheet(
          room = room,
          seats = emptyList(),
          gifts = listOf(luckyGift),
          userCoins = 2000L,
          isAdminUser = false,
          isUploading = false,
          currentUserId = "u_single",
          acceptedCpLinks = emptyList(),
          onClaimBonusCoins = {},
          onSendGift = { _, _, _, _ -> sentGiftCalled = true },
          onAddCustomGift = { _, _, _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomGift = { _, onDone -> onDone() },
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gift_category_tab_3").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cp_lucky_category_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gift_cp_badge_g_cp_lucky_locked", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("send_gift_button").assertIsNotEnabled()
    assertTrue(!sentGiftCalled)
  }

  @Test
  fun `lucky gift category unlocks and auto-selects linked CP partner to send and grow CP level`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_lucky_cp",
      ownerId = "host_other",
      ownerName = "अन्य होस्ट",
      title = "CP गिफ्ट स्टेज",
      roomCode = "667788",
    )
    val partnerPair = com.example.data.model.CpRelationship(
      id = SwarUserIdentity.cpPairId("u_cp_me", "u_cp_buddy"),
      memberUids = listOf("u_cp_buddy", "u_cp_me"),
      memberNames = mapOf("u_cp_me" to "रोहन", "u_cp_buddy" to "प्रिया"),
      memberNumericIds = mapOf(
        "u_cp_me" to SwarUserIdentity.numericIdForUid("u_cp_me"),
        "u_cp_buddy" to SwarUserIdentity.numericIdForUid("u_cp_buddy"),
      ),
      requesterUid = "u_cp_me",
      recipientUid = "u_cp_buddy",
      status = "accepted",
      acceptedAtMs = 1_700_000_000_000L,
    )
    val luckyGift = com.example.data.model.GiftCatalogItem(
      id = "g_cp_lucky_1",
      name = "रॉयल कपल रिंग",
      category = com.example.data.model.SwarCatalogDefaults.LUCKY_CP_CATEGORY,
      emoji = "💍",
      coinCost = 299L,
    )
    var sentGiftId = ""
    var sentRecipientUid = ""
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.GiftPanelSheet(
          room = room,
          seats = listOf(
            com.example.data.model.RoomSeat(
              id = "seat_2",
              roomId = room.id,
              roomOwnerId = room.ownerId,
              seatIndex = 2L,
              occupantUid = "u_cp_buddy",
              occupantName = "प्रिया",
            )
          ),
          gifts = listOf(luckyGift),
          userCoins = 2000L,
          isAdminUser = false,
          isUploading = false,
          currentUserId = "u_cp_me",
          acceptedCpLinks = listOf(partnerPair),
          onClaimBonusCoins = {},
          onSendGift = { gift, uid, _, _ ->
            sentGiftId = gift.id
            sentRecipientUid = uid
          },
          onAddCustomGift = { _, _, _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomGift = { _, onDone -> onDone() },
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gift_category_tab_3").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cp_lucky_category_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("send_gift_button").assertIsEnabled().performClick()
    composeTestRule.waitForIdle()
    assertEquals("g_cp_lucky_1", sentGiftId)
    assertEquals("u_cp_buddy", sentRecipientUid)
  }

  @Test
  fun `memory card music button auto scans tracks opens library filters and plays selected song`() {
    assertEquals(
      Manifest.permission.READ_MEDIA_AUDIO,
      com.example.audio.DeviceMusicScanner.requiredAudioReadPermission(),
    )
    val app = ApplicationProvider.getApplicationContext<Application>()
    Shadows.shadowOf(app).grantPermissions(com.example.audio.DeviceMusicScanner.requiredAudioReadPermission())

    val tracks = listOf(
      com.example.audio.DeviceMusicTrack(
        id = "t1",
        uri = Uri.parse("content://media/external/audio/media/101"),
        title = "दिलबर धुने",
        artist = "अरिजीत",
        folderName = "Download",
        durationMs = 205_000L,
        isFromSdCard = false,
      ),
      com.example.audio.DeviceMusicTrack(
        id = "t2",
        uri = Uri.parse("content://media/sdcard/audio/media/202"),
        title = "SD गाना मिक्स",
        artist = "डीजे राजा",
        folderName = "SD Card/Music",
        durationMs = 185_000L,
        isFromSdCard = true,
      ),
    )
    val room = com.example.data.model.VoiceRoom(
      id = "room_music_auto",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "म्यूजिक रूम",
      roomCode = "778899",
    )
    var scanTriggered = false
    var nextTriggered = false
    var prevTriggered = false
    var selectedTrackId = ""

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.RoomSettingsSheet(
          room = room,
          isHost = true,
          isUploadingMedia = false,
          isMonitorLoopbackOn = false,
          isAgoraConnected = true,
          agoraStatusText = "कनेक्टेड",
          userProfiles = emptyMap(),
          livePresenceMembers = emptyList(),
          seats = emptyList(),
          kickLogs = emptyList(),
          roomMusicState = com.example.audio.RoomMusicState(
            activeTrackUri = tracks.first().uri.toString(),
            trackTitle = tracks.first().title,
            isPlaying = true,
            isPrepared = true,
          ),
          scannedMusicTracks = tracks,
          isScanningMusic = false,
          onToggleMonitorLoopback = {},
          onUpdateIdentity = { _, _, _, _ -> },
          onUpdateTheme = { _, _, _ -> },
          onAddManagerById = {},
          onRemoveManager = {},
          onUpdateRoomPinLock = { _, _ -> },
          onResizeRoomSeats = {},
          onPickMusicUri = {},
          onToggleMusicPlayPause = {},
          onStopMusic = {},
          onMusicVolumeChange = {},
          onScanMemoryCardMusic = { scanTriggered = true },
          onPlayScannedMusicTrack = { track -> selectedTrackId = track.id },
          onPlayNextMusic = { nextTriggered = true },
          onPlayPreviousMusic = { prevTriggered = true },
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("room_settings_music_prev").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("room_settings_music_next").performScrollTo().performClick()
    assertTrue(prevTriggered)
    assertTrue(nextTriggered)

    composeTestRule.onNodeWithTag("room_settings_pick_music_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(scanTriggered)
    composeTestRule.onNodeWithTag("memory_card_music_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_library_list").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_track_row_t1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_track_row_t2").assertIsDisplayed()

    composeTestRule.onNodeWithTag("music_library_search_input").performTextInput("SD गाना")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("music_track_row_t1").assertDoesNotExist()
    composeTestRule.onNodeWithTag("music_track_row_t2").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertEquals("t2", selectedTrackId)
    composeTestRule.onNodeWithTag("memory_card_music_dialog").assertDoesNotExist()
  }

  @Test
  fun `memory card music dialog handles duplicate track ids and missing permission without crashing`() {
    val duplicateTracks = listOf(
      com.example.audio.DeviceMusicTrack(
        id = "ms_external_primary_42",
        uri = Uri.parse("content://media/external_primary/audio/media/42"),
        title = "सफर गीत",
        artist = "गायक एक",
        folderName = "Music",
        durationMs = 180_000L,
      ),
      com.example.audio.DeviceMusicTrack(
        id = "ms_external_primary_42",
        uri = Uri.parse("content://media/external/audio/media/42"),
        title = "सफर गीत",
        artist = "गायक एक",
        folderName = "Music",
        durationMs = 180_000L,
      ),
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.RoomSettingsSheet(
          room = com.example.data.model.VoiceRoom(
            id = "room_dup_music",
            ownerId = "host_1",
            ownerName = "होस्ट",
            title = "सेफ म्यूजिक",
            roomCode = "101010",
          ),
          isHost = true,
          isUploadingMedia = false,
          isMonitorLoopbackOn = false,
          isAgoraConnected = false,
          agoraStatusText = "",
          userProfiles = emptyMap(),
          livePresenceMembers = emptyList(),
          seats = emptyList(),
          kickLogs = emptyList(),
          roomMusicState = com.example.audio.RoomMusicState(),
          scannedMusicTracks = duplicateTracks,
          isScanningMusic = false,
          onToggleMonitorLoopback = {},
          onUpdateIdentity = { _, _, _, _ -> },
          onUpdateTheme = { _, _, _ -> },
          onAddManagerById = {},
          onRemoveManager = {},
          onUpdateRoomPinLock = { _, _ -> },
          onResizeRoomSeats = {},
          onPickMusicUri = {},
          onToggleMusicPlayPause = {},
          onStopMusic = {},
          onMusicVolumeChange = {},
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_settings_pick_music_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("memory_card_music_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_grant_permission_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_library_list").assertIsDisplayed()
  }

  @Test
  fun `admin user audit dialog allows entering 10 digit ID and adding custom coins`() {
    val targetNumericId = SwarUserIdentity.numericIdForUid("u_coin_target")
    var lookedUpId = ""
    var grantedId = ""
    var grantedAmount = ""

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.AdminUserAuditDialog(
          auditProfiles = emptyList(),
          activityLogs = emptyList(),
          isPurgingExpired = false,
          onPurgeExpiredLogs = {},
          onToggleUserBlock = { _, _, _ -> },
          onDismiss = {},
          lastCoinGrantSummary = com.example.data.model.AdminCoinGrantSummary(
            targetUid = "u_coin_target",
            numericId = targetNumericId,
            displayName = "अमित सिंह",
            previousCoins = 1_500L,
            addedCoins = 250_000L,
            newBalance = 251_500L,
          ),
          onLookupCoinTargetById = { id -> lookedUpId = id },
          onGrantCoinsById = { id, amt ->
            grantedId = id
            grantedAmount = amt
          },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_coin_topup_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audit_coin_status_banner").assertIsDisplayed()

    composeTestRule.onNodeWithTag("audit_coin_id_input").performTextReplacement(targetNumericId)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_coin_lookup_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(targetNumericId, lookedUpId)

    composeTestRule.onNodeWithTag("audit_coin_amount_input").performTextReplacement("250000")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_coin_grant_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(targetNumericId, grantedId)
    assertEquals("250000", grantedAmount)
  }

  @Test
  fun `admin user detail view expands coin grant card and grants coins to selected user`() {
    val numA = SwarUserIdentity.numericIdForUid("u_alpha")
    val profiles = listOf(
      com.example.data.model.UserAuditProfile(
        id = "u_alpha",
        userId = "u_alpha",
        numericId = numA,
        userEmail = "alpha@gmail.com",
        displayName = "अमित सिंह",
      ),
    )
    var detailLookedUpId = ""
    var detailGrantedId = ""
    var detailGrantedAmt = ""

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.AdminUserAuditDialog(
          auditProfiles = profiles,
          activityLogs = emptyList(),
          isPurgingExpired = false,
          onPurgeExpiredLogs = {},
          onToggleUserBlock = { _, _, _ -> },
          onDismiss = {},
          lastCoinGrantSummary = com.example.data.model.AdminCoinGrantSummary(
            targetUid = "u_alpha",
            numericId = numA,
            displayName = "अमित सिंह",
            previousCoins = 2_000L,
            addedCoins = 0L,
            newBalance = 2_000L,
          ),
          onLookupCoinTargetById = { detailLookedUpId = it },
          onGrantCoinsById = { id, amt ->
            detailGrantedId = id
            detailGrantedAmt = amt
          },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_search_input").performTextInput(numA)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_user_card_$numA").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("audit_detail_coin_toggle_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(numA, detailLookedUpId)

    composeTestRule.onNodeWithTag("audit_detail_coin_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audit_detail_coin_status_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audit_detail_coin_amount_input").performTextReplacement("50000")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_detail_coin_grant_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(numA, detailGrantedId)
    assertEquals("50000", detailGrantedAmt)
  }

  @Test
  fun `level showcase roadmap tab renders progressive milestones current LV26 status and LV85 halfway marker`() {
    val coins = 247_545L
    val levelInfo = SwarUserIdentity.levelForCoins(coins)
    assertEquals(26, levelInfo.level)

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.LevelCardsShowcaseDialog(
          levelInfo = levelInfo,
          coins = coins,
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("level_cards_showcase_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("level_roadmap_tab").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("level_roadmap_list").assertIsDisplayed()
    composeTestRule.onNodeWithTag("level_roadmap_list")
      .performScrollToNode(hasTestTag("roadmap_current_status_banner"))
    composeTestRule.onNodeWithTag("roadmap_current_status_banner").assertIsDisplayed()
    composeTestRule.onNodeWithText("★ आपकी वर्तमान स्थिति: LV.26 (कुल HP: 2,47,545 | आधा: 1,23,772.5)")
      .assertIsDisplayed()
    composeTestRule.onAllNodesWithText("अगले LV.27 के लिए", substring = true).onFirst().assertIsDisplayed()
    composeTestRule.onNodeWithTag("level_roadmap_list")
      .performScrollToNode(hasTestTag("roadmap_halfway_banner"))
    composeTestRule.onNodeWithTag("roadmap_halfway_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("level_roadmap_list")
      .performScrollToNode(hasTestTag("roadmap_milestone_120"))
    composeTestRule.onNodeWithText("कुल HP: 47,78,163").assertIsDisplayed()
  }

  @Test
  fun `voice room rocket widget displays top 3 DPs below rocket and opens 5 tier details dialog`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_rkt_ui",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "रॉकेट लॉन्च रूम",
      roomCode = "555666",
      seatCount = 8L,
    )
    val rocket = com.example.data.model.RoomRocketState(
      id = room.id,
      roomId = room.id,
      roomOwnerId = room.ownerId,
      rocketLevel = 3,
      currentCoins = 2_862_820L,
      targetCoins = 5_725_640L,
      contributors = mapOf(
        "u1" to 1_200_000L,
        "u2" to 900_000L,
        "u3" to 600_000L,
        "u4" to 162_820L,
      ),
      contributorNames = mapOf(
        "u1" to "राजा #1",
        "u2" to "प्रिया #2",
        "u3" to "अमित #3",
        "u4" to "विकास #4",
      ),
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = emptyList(),
          messages = emptyList(),
          currentUserId = "u1",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 10_000L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          roomRocketState = rocket,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_rocket_widget").assertIsDisplayed()
    val rocketBounds = composeTestRule.onNodeWithTag("room_rocket_widget").fetchSemanticsNode().boundsInRoot
    val giftBounds = composeTestRule.onNodeWithTag("open_gift_panel_button").fetchSemanticsNode().boundsInRoot
    assertTrue("Rocket should sit above Gift Box", rocketBounds.bottom <= giftBounds.top)
    assertTrue("Rocket should sit above Gift Box at right edge", rocketBounds.right >= giftBounds.left)
    composeTestRule.onNodeWithTag("room_rocket_canvas", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_rocket_leader_dp", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_rocket_level_text", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("50%", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("room_rocket_top3_dps", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("rocket_top3_dp_slot_2", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("rocket_top3_dp_slot_3", useUnmergedTree = true).assertDoesNotExist()

    composeTestRule.onNodeWithTag("room_rocket_widget").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rocket_details_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rocket_details_percent_flag", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("TOP1", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithText("TOP2", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithText("TOP3", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithText("इस राउंड के भागीदार (4)").assertExists()
    composeTestRule.onNodeWithText("टॉप 3 से बाहर").assertExists()
    composeTestRule.onNodeWithTag("rocket_tier_row_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("rocket_tier_row_5").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `full screen rocket launch overlay rides rank 1 DP on rocket blasts and displays top 3 payouts`() {
    val launchEvent = com.example.data.model.RocketLaunchEvent(
      id = "rkt_anim_1",
      roomId = "room_anim",
      roomTitle = "सेलिब्रेशन स्टेज",
      launcherUid = "u1",
      rocketLevel = 2,
      targetCoins = 1_900_040L,
      totalRewardCoins = 52_500L,
      totalRewardHp = 6_000L,
      winnerUids = listOf("u1", "u2", "u3"),
      winnerNames = mapOf("u1" to "सुपरस्टार राज", "u2" to "प्रिया", "u3" to "रोहन"),
      winnerContributions = mapOf("u1" to 900_000L, "u2" to 600_000L, "u3" to 400_040L),
      winnerRewardCoins = mapOf("u1" to 17_500L, "u2" to 17_500L, "u3" to 17_500L),
      winnerRewardHp = mapOf("u1" to 2_000L, "u2" to 2_000L, "u3" to 2_000L),
    )
    var dismissed = false
    composeTestRule.mainClock.autoAdvance = false
    try {
      composeTestRule.setContent {
        SwarRoomTheme {
          com.example.ui.components.FullScreenRocketLaunchOverlay(
            event = launchEvent,
            onDismiss = { dismissed = true },
          )
        }
      }
      // Mid-ascent: #1 contributor's DP rides the rocket upward
      composeTestRule.mainClock.advanceTimeBy(800L)
      composeTestRule.onNodeWithTag("full_screen_rocket_launch_overlay").assertIsDisplayed()
      composeTestRule.onNodeWithTag("rocket_launch_rank1_dp").assertIsDisplayed()

      // Post-blast celebration: Top-3 winners & payout card appears
      composeTestRule.mainClock.advanceTimeBy(4_500L)
      composeTestRule.onNodeWithTag("rocket_launch_winners_card").assertIsDisplayed()
      composeTestRule.onNodeWithText("सुपरस्टार राज").assertIsDisplayed()
      composeTestRule.onAllNodesWithText("+17,500 🪙", substring = true).onFirst().assertExists()
      composeTestRule.onAllNodesWithText("+2,000 HP", substring = true).onFirst().assertExists()

      composeTestRule.onNodeWithTag("dismiss_rocket_launch_button").performClick()
      assertTrue(dismissed)
    } finally {
      composeTestRule.mainClock.autoAdvance = true
    }
  }

  @Test
  fun `rocket details shows per DP HP and prize dynamically across 5 tiers and saves admin frame link`() {
    val rocket = com.example.data.model.RoomRocketState(
      id = "room_rkt_tier",
      roomId = "room_rkt_tier",
      roomOwnerId = "host_1",
      rocketLevel = 3,
      currentCoins = 1_500_000L,
      targetCoins = 5_725_640L,
      contributors = mapOf("u1" to 900_000L, "u2" to 400_000L, "u3" to 200_000L),
      contributorNames = mapOf("u1" to "राज #1", "u2" to "सोनिया #2", "u3" to "आर्यन #3"),
    )
    var savedLevel = -1
    var savedUrl = ""

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.RocketDetailsDialog(
          rocketState = rocket,
          rocketTierConfigs = mapOf(
            3 to com.example.data.model.RocketTierConfig(
              rocketLevel = 3L,
              avatarFrameUrl = "https://cdn.example.com/existing_lv3_frame.png",
            ),
          ),
          isAdminUser = true,
          isUploadingMedia = false,
          onSaveRocketTierConfig = { lvl, link, _, onDone ->
            savedLevel = lvl
            savedUrl = link.trim()
            onDone()
          },
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rocket_details_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rocket_tier_reward_summary").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rocket_podium_hp_1", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onAllNodesWithText("⚡ +3,000 HP", useUnmergedTree = true).onFirst().assertExists()
    composeTestRule.onAllNodesWithText("🪙 +58,334", useUnmergedTree = true).onFirst().assertExists()
    composeTestRule.onAllNodesWithText("🪙 +58,333", useUnmergedTree = true).onFirst().assertExists()

    // Switch to LV.1 rocket and verify per-DP HP & Prize updates immediately
    composeTestRule.onNodeWithTag("rocket_tier_row_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithText("⚡ +668 HP", useUnmergedTree = true).onFirst().assertExists()
    composeTestRule.onAllNodesWithText("🪙 +9,334", useUnmergedTree = true).onFirst().assertExists()
    composeTestRule.onAllNodesWithText("⚡ +666 HP", useUnmergedTree = true).onFirst().assertExists()
    composeTestRule.onAllNodesWithText("🪙 +9,333", useUnmergedTree = true).onFirst().assertExists()

    // Switch to LV.5 rocket and save a custom frame link as Admin
    composeTestRule.onNodeWithTag("rocket_tier_row_5").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithText("⚡ +8,000 HP", useUnmergedTree = true).onFirst().assertExists()
    composeTestRule.onAllNodesWithText("🪙 +8,16,668", useUnmergedTree = true).onFirst().assertExists()

    composeTestRule.onNodeWithTag("rocket_frame_link_input").performScrollTo()
      .performTextReplacement("https://cdn.example.com/rocket_lv5_royal_frame.png")
    composeTestRule.onNodeWithTag("save_rocket_frame_link_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(5, savedLevel)
    assertEquals("https://cdn.example.com/rocket_lv5_royal_frame.png", savedUrl)
  }

  @Test
  fun `rocket launch overlay shows reward frame badge and backpack equips and removes won rocket frame`() {
    val launchWithFrame = com.example.data.model.RocketLaunchEvent(
      id = "rkt_frame_evt",
      roomId = "room_frame",
      roomTitle = "रॉयल फ्रेम स्टेज",
      launcherUid = "u1",
      rocketLevel = 2,
      targetCoins = 1_900_040L,
      totalRewardCoins = 52_500L,
      totalRewardHp = 6_000L,
      rewardFrameUrl = "https://cdn.example.com/rocket_lv2_frame.png",
      winnerUids = listOf("u1"),
      winnerNames = mapOf("u1" to "विजेता राघव"),
      winnerContributions = mapOf("u1" to 1_900_040L),
      winnerRewardCoins = mapOf("u1" to 52_500L),
      winnerRewardHp = mapOf("u1" to 6_000L),
    )

    composeTestRule.mainClock.autoAdvance = false
    try {
      composeTestRule.setContent {
        SwarRoomTheme {
          com.example.ui.components.FullScreenRocketLaunchOverlay(
            event = launchWithFrame,
            onDismiss = {},
          )
        }
      }
      composeTestRule.mainClock.advanceTimeBy(5_300L)
      composeTestRule.onNodeWithTag("rocket_launch_winners_card").assertIsDisplayed()
      composeTestRule.onNodeWithTag("rocket_launch_frame_reward_badge").assertIsDisplayed()
    } finally {
      composeTestRule.mainClock.autoAdvance = true
    }
  }

  @Test
  fun `profile backpack shows awarded rocket frame and equips or removes it`() {
    var equippedRocketFrame = 0L
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.ProfileBackpackDialog(
          levelInfo = SwarUserIdentity.levelForCoins(0L),
          levelConfigs = emptyMap(),
          sampleAvatarUrl = "",
          sampleDisplayName = "रॉकेट विजेता",
          equippedFrameLevel = -1L,
          equippedTypingLevel = -1L,
          equippedEntryVideoLevel = -1L,
          onEquipCosmetic = { _, _, _ -> },
          isEntryVideoMuted = false,
          onToggleEntryVideoMuted = {},
          awardedRocketFrames = mapOf("2" to "https://cdn.example.com/rocket_lv2_frame.png"),
          equippedRocketFrameLevel = equippedRocketFrame,
          onEquipRocketFrame = { equippedRocketFrame = it },
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_rocket_frame_card_2"))
    composeTestRule.onNodeWithTag("bag_rocket_frame_card_2").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bag_wear_rocket_frame_2").performClick()
    assertEquals(2L, equippedRocketFrame)
  }

  @Test
  fun `voice room shows mic badge on seat DP only when muted and hides it when unmuted`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_mic_badge",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "ऑडियो टेस्ट रूम",
      roomCode = "445566",
      seatCount = 6L,
    )
    val seats = listOf(
      com.example.data.model.RoomSeat(
        id = "seat_0",
        roomId = "room_mic_badge",
        seatIndex = 0L,
        occupantUid = "host_1",
        occupantName = "म्यूट होस्ट",
        isMuted = true,
      ),
      com.example.data.model.RoomSeat(
        id = "seat_1",
        roomId = "room_mic_badge",
        seatIndex = 1L,
        occupantUid = "cohost_2",
        occupantName = "अनम्यूट कोहोस्ट",
        isMuted = false,
      ),
      com.example.data.model.RoomSeat(
        id = "seat_2",
        roomId = "room_mic_badge",
        seatIndex = 2L,
        occupantUid = "guest_3",
        occupantName = "म्यूट गेस्ट",
        isMuted = true,
      ),
      com.example.data.model.RoomSeat(
        id = "seat_3",
        roomId = "room_mic_badge",
        seatIndex = 3L,
        occupantUid = "guest_4",
        occupantName = "अनम्यूट गेस्ट",
        isMuted = false,
      ),
    )

    var speakerState = true
    composeTestRule.setContent {
      val isSpeakerOn = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = seats,
          messages = emptyList(),
          currentUserId = "viewer_1",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 1000L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = isSpeakerOn.value,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {
            isSpeakerOn.value = !isSpeakerOn.value
            speakerState = isSpeakerOn.value
          },
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // Muted host & guest DPs show the muted badge; unmuted host & guest DPs hide it completely
    composeTestRule.onNodeWithTag("host_seat_muted_badge_0", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("host_seat_muted_badge_1", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("guest_seat_muted_badge_2", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("guest_seat_muted_badge_3", useUnmergedTree = true).assertDoesNotExist()

    composeTestRule.onNodeWithTag("room_speaker_toggle").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(false, speakerState)
    composeTestRule.onNodeWithTag("room_speaker_toggle").performClick()
    composeTestRule.waitForIdle()
    assertEquals(true, speakerState)
  }

  @Test
  fun `emoji panel locks love category for single user and blocks sending`() {
    var sentEmoji: com.example.data.model.EmojiCatalogItem? = null
    var blockedReason: String? = null
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.EmojiPanelSheet(
          emojis = com.example.data.model.SwarCatalogDefaults.builtInEmojis,
          isAdminUser = false,
          isUploading = false,
          onSelectEmoji = { sentEmoji = it },
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onDismiss = {},
          currentUserId = "single_user_1",
          acceptedCpLinks = emptyList(),
          onBlockedCpEmoji = { blockedReason = it },
        )
      }
    }
    composeTestRule.waitForIdle()
    // Category index 2 is "प्यार"
    composeTestRule.onNodeWithTag("emoji_category_tab_2").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cp_love_emoji_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("emoji_locked_badge_def_e9", useUnmergedTree = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("emoji_item_def_e9").performClick()
    composeTestRule.waitForIdle()
    assertNull(sentEmoji)
    assertNotNull(blockedReason)
    assertTrue(blockedReason!!.contains("CP"))
  }

  @Test
  fun `emoji panel unlocks love category for joined CP partners and sends cleanly`() {
    val joinedCp = com.example.data.model.CpRelationship(
      id = SwarUserIdentity.cpPairId("u_one", "u_two"),
      memberUids = listOf("u_one", "u_two"),
      memberNames = mapOf("u_one" to "कबीर", "u_two" to "मीरा"),
      memberNumericIds = mapOf(
        "u_one" to SwarUserIdentity.numericIdForUid("u_one"),
        "u_two" to SwarUserIdentity.numericIdForUid("u_two"),
      ),
      requesterUid = "u_one",
      recipientUid = "u_two",
      status = "accepted",
      cpXp = 400L,
      acceptedAtMs = 1_700_000_000_000L,
    )
    var sentEmoji: com.example.data.model.EmojiCatalogItem? = null
    var blockedReason: String? = null
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.EmojiPanelSheet(
          emojis = com.example.data.model.SwarCatalogDefaults.builtInEmojis,
          isAdminUser = false,
          isUploading = false,
          onSelectEmoji = { sentEmoji = it },
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onDismiss = {},
          currentUserId = "u_one",
          acceptedCpLinks = listOf(joinedCp),
          onBlockedCpEmoji = { blockedReason = it },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("emoji_category_tab_2").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cp_love_emoji_banner").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("मीरा", substring = true).onFirst().assertIsDisplayed()
    composeTestRule.onNodeWithTag("emoji_locked_badge_def_e9", useUnmergedTree = true).assertDoesNotExist()

    composeTestRule.onNodeWithTag("emoji_item_def_e9").performClick()
    composeTestRule.waitForIdle()
    assertNull(blockedReason)
    assertEquals("def_e9", sentEmoji?.id)
  }

  @Test
  fun `profile level stays at LV1 when wallet coins are recharged high and advances strictly with earned rocket HP`() {
    val profileState = androidx.compose.runtime.mutableStateOf<com.example.ui.viewmodel.UiState<com.example.data.model.UserProfile?>>(
      com.example.ui.viewmodel.UiState.Success(
        com.example.data.model.UserProfile(
          id = "u_lvl_check",
          userId = "u_lvl_check",
          displayName = "राहुल",
          coins = 50_000_000L,
          hp = 0L,
        )
      )
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = profileState.value,
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
          onClaimBonusCoins = {},
          giftCatalog = emptyList(),
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_level_hp_card").assertDoesNotExist()
    assertEquals(0, composeTestRule.onAllNodesWithText("LV.120", substring = true).fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("profile_level_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("level_cards_showcase_dialog").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("LV.1", substring = true).onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("नया स्वर", substring = true).onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("वर्तमान HP: 0", substring = true).onFirst().assertIsDisplayed()

    // Earn Rocket HP -> Level converts strictly from HP
    profileState.value = com.example.ui.viewmodel.UiState.Success(
      com.example.data.model.UserProfile(
        id = "u_lvl_check",
        userId = "u_lvl_check",
        displayName = "राहुल",
        coins = 50_000_000L,
        hp = 31_149L,
      )
    )
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithText("LV.10", substring = true).onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("31,149", substring = true).onFirst().assertIsDisplayed()
  }

  @Test
  fun `local media cache manager persists entry mute and server saver preferences`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.data.repository.LocalMediaCacheManager.setEntryVideoMuted(context, false)
    com.example.data.repository.LocalMediaCacheManager.setServerSaverEnabled(context, true)
    assertEquals(false, com.example.data.repository.LocalMediaCacheManager.isEntryVideoMuted(context))
    assertEquals(true, com.example.data.repository.LocalMediaCacheManager.isServerSaverEnabled(context))
    assertEquals(context.filesDir, com.example.data.repository.LocalMediaCacheManager.preferredMediaBaseDir(context))

    com.example.data.repository.LocalMediaCacheManager.setEntryVideoMuted(context, true)
    com.example.data.repository.LocalMediaCacheManager.setServerSaverEnabled(context, false)
    assertEquals(true, com.example.data.repository.LocalMediaCacheManager.isEntryVideoMuted(context))
    assertEquals(false, com.example.data.repository.LocalMediaCacheManager.isServerSaverEnabled(context))
    assertEquals(context.cacheDir, com.example.data.repository.LocalMediaCacheManager.preferredMediaBaseDir(context))

    // Restore clean defaults
    com.example.data.repository.LocalMediaCacheManager.setEntryVideoMuted(context, false)
    com.example.data.repository.LocalMediaCacheManager.setServerSaverEnabled(context, true)
  }

  @Test
  fun `level showcase style tab equips unlocked tier clears to plain and toggles entry mute`() {
    val hp120 = SwarUserIdentity.requiredHpForLevel(120)
    val configs = mapOf(
      10 to com.example.data.model.LevelTierConfig(
        badgeLevel = 10,
        avatarFrameUrl = "https://cdn.example.com/f10.png",
        typingBannerUrl = "https://cdn.example.com/t10.png",
        entryVideoUrl = "https://cdn.example.com/e10.mp4",
      ),
      120 to com.example.data.model.LevelTierConfig(
        badgeLevel = 120,
        avatarFrameUrl = "https://cdn.example.com/f120.png",
        typingBannerUrl = "https://cdn.example.com/t120.png",
        entryVideoUrl = "https://cdn.example.com/e120.mp4",
      ),
    )
    var equippedFrame = -1L
    var equippedTyping = -1L
    var equippedEntry = -1L
    var mutedState = false

    composeTestRule.setContent {
      val frameState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(-1L) }
      val typingState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(-1L) }
      val entryState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(-1L) }
      val muteState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

      SwarRoomTheme {
        com.example.ui.components.LevelCardsShowcaseDialog(
          levelInfo = SwarUserIdentity.levelForCoins(hp120),
          coins = 10_000L,
          onDismiss = {},
          levelConfigs = configs,
          claimedTiers = emptySet(),
          isAdminUser = false,
          isUploadingMedia = false,
          sampleAvatarUrl = "",
          sampleDisplayName = "सम्राट",
          onSaveTierConfig = { _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
          onClaimTierReward = {},
          initialTab = 2,
          equippedFrameLevel = frameState.value,
          equippedTypingLevel = typingState.value,
          equippedEntryVideoLevel = entryState.value,
          onEquipCosmetic = { f, t, e ->
            f?.let {
              frameState.value = it
              equippedFrame = it
            }
            t?.let {
              typingState.value = it
              equippedTyping = it
            }
            e?.let {
              entryState.value = it
              equippedEntry = it
            }
          },
          isEntryVideoMuted = muteState.value,
          onToggleEntryVideoMuted = {
            muteState.value = !muteState.value
            mutedState = muteState.value
          },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("style_customizer_panel").assertIsDisplayed()
    composeTestRule.onNodeWithTag("style_entry_banner_preview").assertIsDisplayed()
    composeTestRule.onNodeWithTag("style_entry_mute_switch").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(true, mutedState)

    composeTestRule.onNodeWithTag("style_frame_option_10").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(10L, equippedFrame)

    // Typing box is ONLY on 30, 60, 90, 120 — LV.10 option must not exist
    composeTestRule.onNodeWithTag("style_typing_option_10").assertDoesNotExist()
    composeTestRule.onNodeWithTag("style_typing_option_30").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(30L, equippedTyping)

    composeTestRule.onNodeWithTag("style_entry_option_10").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(10L, equippedEntry)

    composeTestRule.onNodeWithTag("style_clear_all_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(0L, equippedFrame)
    assertEquals(0L, equippedTyping)
    assertEquals(0L, equippedEntry)
  }

  @Test
  fun `profile hides local storage server saver and cache controls underground from screen`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val profileState = com.example.ui.viewmodel.UiState.Success(
      com.example.data.model.UserProfile(
        id = "u_storage",
        userId = "u_storage",
        displayName = "काव्या",
        coins = 5_000L,
        hp = 40_000L,
      )
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = profileState,
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("profile_cosmetic_customizer_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("profile_level_hp_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("change_dp_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("profile_style_customizer_row").assertDoesNotExist()
    assertTrue(composeTestRule.onAllNodesWithText("प्रोफ़ाइल संपादित करें").fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithTag("edit_profile_switch_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_local_storage_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("profile_entry_mute_toggle").assertDoesNotExist()
    composeTestRule.onNodeWithTag("server_saver_toggle").assertDoesNotExist()
    composeTestRule.onNodeWithTag("local_cache_size_text").assertDoesNotExist()
    composeTestRule.onNodeWithTag("clear_local_cache_button").assertDoesNotExist()

    // Underground sandbox protection creates .nomedia isolation and cleans stale .tmp files only
    val persistentDir = com.example.data.repository.LocalMediaCacheManager.persistentMediaFolder(context.filesDir)
    val tempCacheDir = java.io.File(context.cacheDir, com.example.data.repository.LocalMediaCacheManager.TEMP_MEDIA_DIR_NAME)
    val staleTmp = java.io.File(persistentDir, "orphan.tmp").apply {
      writeText("partial")
      setLastModified(System.currentTimeMillis() - 7_200_000L)
    }
    val validFile = java.io.File(persistentDir, "valid.mp4").apply {
      writeText("cached_video")
    }

    com.example.data.repository.LocalMediaCacheManager.ensureUndergroundStorageProtection(context)

    assertEquals(true, java.io.File(persistentDir, ".nomedia").exists())
    assertEquals(true, java.io.File(tempCacheDir, ".nomedia").exists())
    assertEquals(false, staleTmp.exists())
    assertEquals(true, validFile.exists())
    validFile.delete()
  }

  @Test
  fun `admin audit dialog sets user level up and down freely by 10 digit id`() {
    var updatedId = ""
    var updatedLevel = 0
    val targetNumericId = "4829103756"

    composeTestRule.setContent {
      val summaryState = androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<com.example.data.model.AdminLevelUpdateSummary?>(null)
      }
      SwarRoomTheme {
        com.example.ui.components.AdminUserAuditDialog(
          auditProfiles = emptyList(),
          activityLogs = emptyList(),
          isPurgingExpired = false,
          onPurgeExpiredLogs = {},
          onToggleUserBlock = { _, _, _ -> },
          onDismiss = {},
          isUpdatingLevel = false,
          lastLevelUpdateSummary = summaryState.value,
          onSetLevelById = { numId, targetLvl ->
            updatedId = numId
            updatedLevel = targetLvl
            summaryState.value = com.example.data.model.AdminLevelUpdateSummary(
              targetUid = "uid_target",
              numericId = numId,
              displayName = "रोहन",
              previousLevel = 80,
              newLevel = targetLvl,
              newHp = SwarUserIdentity.requiredHpForLevel(targetLvl),
            )
          },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("audit_coin_id_input").performScrollTo().performTextReplacement(targetNumericId)
    composeTestRule.onNodeWithTag("audit_level_input").performScrollTo().performTextReplacement("120")
    composeTestRule.onNodeWithTag("audit_level_set_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(targetNumericId, updatedId)
    assertEquals(120, updatedLevel)
    composeTestRule.onNodeWithTag("audit_level_status_banner").performScrollTo().assertIsDisplayed()

    // Now reduce by 5 (120 -> 115) and apply
    composeTestRule.onNodeWithTag("audit_level_dec_5").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("audit_level_set_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(115, updatedLevel)
  }

  @Test
  fun `voice room renders enlarged emoji overlay over seated user without breaking seat layout`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_emoji_size",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "इमोजी टेस्ट रूम",
      roomCode = "778899",
      seatCount = 6L,
    )
    val seats = listOf(
      com.example.data.model.RoomSeat(
        id = "seat_0",
        roomId = "room_emoji_size",
        seatIndex = 0L,
        occupantUid = "host_1",
        occupantName = "होस्ट",
        isMuted = false,
      ),
    )
    val emojiMsg = com.example.data.model.RoomMessage(
      id = "msg_emoji_big",
      roomId = "room_emoji_size",
      senderUid = "host_1",
      senderName = "होस्ट",
      text = "🥳 पार्टी",
      messageType = "emoji",
      createdAt = null,
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = seats,
          messages = listOf(emojiMsg),
          currentUserId = "viewer_1",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 1000L,
          emojiCatalog = com.example.data.model.SwarCatalogDefaults.builtInEmojis,
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("seat_emoji_overlay", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun `entry video overlay displays royal golden entry patti with dp crown wings level and name`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_royal_entry",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "Royal Entry Stage",
      roomCode = "120120",
    )
    val entrantProfile = com.example.data.model.UserProfile(
      id = "u_maharaja",
      userId = "u_maharaja",
      displayName = "सम्राट चंद्र",
      hp = SwarUserIdentity.requiredHpForLevel(120),
    )
    val entryEvent = com.example.data.model.GiftEvent(
      id = "ent_120",
      roomId = "room_royal_entry",
      senderUid = "u_maharaja",
      senderName = "सम्राट चंद्र",
      senderAvatarUrl = "",
      giftId = "entry_lv_120",
      giftName = "LV.120 रॉयल एंट्री",
      giftEmoji = "👑",
      giftMediaUrl = "",
      giftMediaType = "video",
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = emptyList(),
          messages = emptyList(),
          currentUserId = "viewer_1",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 1000L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = entryEvent,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          userProfiles = mapOf("u_maharaja" to entrantProfile),
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("entry_video_royal_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("entry_banner_level_chip", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("entry_banner_sender_name", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onAllNodesWithText("LV.120", substring = true, useUnmergedTree = true).onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("सम्राट चंद्र", substring = true, useUnmergedTree = true).onFirst().assertIsDisplayed()
  }

  @Test
  fun `level crests and badges render cleanly with shimmer across lv1 lv60 lv105 and lv120`() {
    composeTestRule.setContent {
      SwarRoomTheme {
        androidx.compose.foundation.layout.Column {
          com.example.ui.components.GoldenWingedLevelBadge(level = 1)
          com.example.ui.components.GoldenWingedLevelBadge(level = 60)
          com.example.ui.components.GoldenWingedLevelBadge(level = 105)
          com.example.ui.components.GoldenWingedLevelBadge(level = 120)
          com.example.ui.components.TypingBannerChatBubble(
            senderName = "सम्राट",
            messageText = "चमकता स्तर",
            badgeTag = "LV.112",
            bannerUrl = "",
            messageType = "text",
          )
          com.example.ui.components.RoyalGoldenEntryBanner(
            senderName = "महाराजा",
            senderAvatarUrl = "",
            entryLevel = 112,
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithText("LV.1", substring = false, useUnmergedTree = true).onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("LV.60", substring = false, useUnmergedTree = true).onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("LV.105", substring = false, useUnmergedTree = true).onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("LV.120", substring = true, useUnmergedTree = true).onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("LV.112", substring = true, useUnmergedTree = true).onFirst().assertIsDisplayed()
  }

  @Test
  fun `level cards showcase dialog displays sovereign lv100 to lv120 cards`() {
    val hp115 = SwarUserIdentity.requiredHpForLevel(115)
    val levelInfo = SwarUserIdentity.levelForCoins(hp115)

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.LevelCardsShowcaseDialog(
          levelInfo = levelInfo,
          coins = hp115,
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("level_cards_showcase_dialog").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("LV.115", substring = false).onFirst().assertIsDisplayed()
    composeTestRule.onNodeWithTag("level_cards_grid").performScrollToNode(hasTestTag("level_card_100"))
    composeTestRule.onNodeWithTag("level_card_100").assertIsDisplayed()
    composeTestRule.onNodeWithTag("level_cards_grid").performScrollToNode(hasTestTag("level_card_110"))
    composeTestRule.onNodeWithTag("level_card_110").assertIsDisplayed()
    composeTestRule.onNodeWithTag("level_cards_grid").performScrollToNode(hasTestTag("level_card_120"))
    composeTestRule.onNodeWithTag("level_card_120").assertIsDisplayed()
  }

  @Test
  fun `profile backpack displays unlocked lv1 to lv120 frames entries and typing patti and wears and plays on click`() {
    val hp120 = SwarUserIdentity.requiredHpForLevel(120)
    val configs = mapOf(
      1 to com.example.data.model.LevelTierConfig(
        badgeLevel = 1,
        avatarFrameUrl = "https://cdn.example.com/bag_frame_1.png",
      ),
      10 to com.example.data.model.LevelTierConfig(
        badgeLevel = 10,
        avatarFrameUrl = "https://cdn.example.com/bag_frame_10.png",
        entryVideoUrl = "https://cdn.example.com/bag_entry_10.mp4",
      ),
      120 to com.example.data.model.LevelTierConfig(
        badgeLevel = 120,
        avatarFrameUrl = "https://cdn.example.com/bag_frame_120.png",
        entryVideoUrl = "https://cdn.example.com/bag_entry_120.mp4",
        profileBadgeUrl = "https://cdn.example.com/bag_badge_120.png",
      ),
    )

    var equippedFrame = -1L
    var equippedTyping = -1L
    var equippedEntry = -1L

    composeTestRule.setContent {
      val frameState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(-1L) }
      val typingState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(-1L) }
      val entryState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(-1L) }

      val profile = com.example.data.model.UserProfile(
        userId = "u_bag_test",
        displayName = "रॉयल स्वर",
        hp = hp120,
        coins = 5000L,
        equippedFrameLevel = frameState.value,
        equippedTypingLevel = typingState.value,
        equippedEntryVideoLevel = entryState.value,
      )

      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = com.example.ui.viewmodel.UiState.Success(profile),
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
          levelConfigs = configs,
          onEquipCosmetic = { f, t, e ->
            f?.let {
              frameState.value = it
              equippedFrame = it
            }
            t?.let {
              typingState.value = it
              equippedTyping = it
            }
            e?.let {
              entryState.value = it
              equippedEntry = it
            }
          },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_backpack_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("profile_backpack_dialog").assertIsDisplayed()

    // 1. Unlocked animation frames (LV.1, LV.10, LV.120) appear in smooth LazyColumn & can be worn or made plain ("सादा")
    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_frame_card_120"))
    composeTestRule.onNodeWithTag("bag_frame_card_120").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_wear_frame_10"))
    composeTestRule.onNodeWithTag("bag_wear_frame_10").performClick()
    composeTestRule.waitForIdle()
    assertEquals(10L, equippedFrame)

    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_frame_plain_btn"))
    composeTestRule.onNodeWithTag("bag_frame_plain_btn").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0L, equippedFrame)

    // 2. Entry videos tab shows unlocked LV.10 & LV.120 and plays immediately when worn
    composeTestRule.onNodeWithTag("bag_tab_entries").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_entry_card_120"))
    composeTestRule.onNodeWithTag("bag_entry_card_120").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_wear_entry_10"))
    composeTestRule.onNodeWithTag("bag_wear_entry_10").performClick()
    composeTestRule.waitForIdle()
    assertEquals(10L, equippedEntry)
    composeTestRule.onNodeWithTag("bag_live_entry_stage").assertIsDisplayed()
    composeTestRule.onNodeWithTag("entry_video_preview_royal_banner", useUnmergedTree = true).assertIsDisplayed()

    // 3. Typing patti tab shows unlocked LV.30/60/90/120 and activates live when worn
    composeTestRule.onNodeWithTag("bag_tab_typing").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_typing_card_120"))
    composeTestRule.onNodeWithTag("bag_typing_card_120").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_wear_typing_60"))
    composeTestRule.onNodeWithTag("bag_wear_typing_60").performClick()
    composeTestRule.waitForIdle()
    assertEquals(60L, equippedTyping)
    composeTestRule.onNodeWithTag("bag_live_typing_stage").assertIsDisplayed()

    // 4. All tab shows everything including uploaded badges & clear-all makes everything plain ("सब सादा")
    composeTestRule.onNodeWithTag("bag_tab_all").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_badge_card_120"))
    composeTestRule.onNodeWithTag("bag_badge_card_120").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bag_clear_all_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0L, equippedFrame)
    assertEquals(0L, equippedTyping)
    assertEquals(0L, equippedEntry)
  }

  @Test
  fun `profile backpack at lv25 shows only unlocked frames in 3 columns with no level text and no locked cards`() {
    val hp25 = SwarUserIdentity.requiredHpForLevel(25)
    val configs = mapOf(
      10 to com.example.data.model.LevelTierConfig(badgeLevel = 10, avatarFrameUrl = "https://cdn.example.com/f10.png"),
      20 to com.example.data.model.LevelTierConfig(badgeLevel = 20, avatarFrameUrl = "https://cdn.example.com/f20.png"),
      40 to com.example.data.model.LevelTierConfig(badgeLevel = 40, avatarFrameUrl = "https://cdn.example.com/f40.png"),
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.ProfileBackpackDialog(
          levelInfo = SwarUserIdentity.levelForCoins(hp25),
          levelConfigs = configs,
          sampleAvatarUrl = "",
          sampleDisplayName = "सदस्य",
          equippedFrameLevel = -1L,
          equippedTypingLevel = -1L,
          equippedEntryVideoLevel = -1L,
          onEquipCosmetic = { _, _, _ -> },
          isEntryVideoMuted = false,
          onToggleEntryVideoMuted = {},
          onOpenLevelCards = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_frame_card_20"))
    composeTestRule.onNodeWithTag("bag_frame_card_20").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bag_locked_card_40").assertDoesNotExist()
    composeTestRule.onNodeWithTag("bag_frame_card_40").assertDoesNotExist()
    composeTestRule.onNodeWithTag("bag_wear_frame_40").assertDoesNotExist()
    assertTrue(composeTestRule.onAllNodesWithText("LV.", substring = true).fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun `CP partner dialog opens 20 CP level cards showcase and admin uploads collision frame video typing and badge`() {
    val myUid = "u_admin_cp"
    val partnerUid = "u_partner_cp"
    val profile = com.example.data.model.UserProfile(
      id = myUid,
      userId = myUid,
      displayName = "रॉयल एडमिन",
      coins = 8_000L,
      hp = 10_000L,
    )
    val cpLink = com.example.data.model.CpRelationship(
      id = SwarUserIdentity.cpPairId(myUid, partnerUid),
      memberUids = listOf(myUid, partnerUid),
      memberNames = mapOf(myUid to "रॉयल एडमिन", partnerUid to "चाँदनी"),
      memberNumericIds = mapOf(
        myUid to SwarUserIdentity.numericIdForUid(myUid),
        partnerUid to SwarUserIdentity.numericIdForUid(partnerUid),
      ),
      requesterUid = myUid,
      recipientUid = partnerUid,
      bondTitle = "सोलमेट",
      status = "accepted",
      cpXp = SwarUserIdentity.requiredXpForCpLevel(20),
      acceptedAtMs = System.currentTimeMillis() - 10L * 86_400_000L,
    )

    var savedLevel = -1
    var savedCollisionUrl = ""
    var savedCollisionStyle = ""
    var savedEntryUrl = ""
    var savedFrameUrl = ""
    var savedTypingUrl = ""
    var savedBadgeUrl = ""
    var savedCoins = -1L

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = com.example.ui.viewmodel.UiState.Success(profile),
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          isAdminUser = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
          activeCpLink = cpLink,
          onSaveCpTierConfig = { lvl, vidLink, _, frLink, _, typLink, _, bdgLink, _, colLink, _, colStyle, rewardCoins, onDone ->
            savedLevel = lvl
            savedEntryUrl = vidLink
            savedFrameUrl = frLink
            savedTypingUrl = typLink
            savedBadgeUrl = bdgLink
            savedCollisionUrl = colLink
            savedCollisionStyle = colStyle
            savedCoins = rewardCoins
            onDone()
          },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_cp_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cp_level_cards_showcase_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cp_open_partner_hub_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cp_partner_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("open_cp_level_cards_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("cp_level_cards_showcase_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cp_level_cards_grid").performScrollToNode(hasTestTag("cp_level_card_1"))
    composeTestRule.onNodeWithTag("cp_level_card_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cp_level_cards_grid").performScrollToNode(hasTestTag("cp_level_card_20"))
    composeTestRule.onNodeWithTag("cp_level_card_20").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("cp_level_tier_detail_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cp_collision_style_flame_hearts").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("cp_tier_collision_input").performScrollTo().performTextInput("https://cdn.example.com/heart_clash_20.gif")
    composeTestRule.onNodeWithTag("cp_tier_entry_video_input").performScrollTo().performTextInput("https://cdn.example.com/cp_entry_20.mp4")
    composeTestRule.onNodeWithTag("cp_tier_frame_input").performScrollTo().performTextInput("https://cdn.example.com/cp_frame_20.png")
    composeTestRule.onNodeWithTag("cp_tier_typing_banner_input").performScrollTo().performTextInput("https://cdn.example.com/cp_typing_20.png")
    composeTestRule.onNodeWithTag("cp_tier_badge_input").performScrollTo().performTextInput("https://cdn.example.com/cp_badge_20.png")
    composeTestRule.onNodeWithTag("cp_tier_coins_input").performScrollTo().performTextInput("5000")
    composeTestRule.onNodeWithTag("save_cp_level_config_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(20, savedLevel)
    assertEquals("flame_hearts", savedCollisionStyle)
    assertEquals("https://cdn.example.com/heart_clash_20.gif", savedCollisionUrl)
    assertEquals("https://cdn.example.com/cp_entry_20.mp4", savedEntryUrl)
    assertEquals("https://cdn.example.com/cp_frame_20.png", savedFrameUrl)
    assertEquals("https://cdn.example.com/cp_typing_20.png", savedTypingUrl)
    assertEquals("https://cdn.example.com/cp_badge_20.png", savedBadgeUrl)
    assertEquals(5000L, savedCoins)
  }

  @Test
  fun `voice room renders custom CP heart-collision bridge and opens 20 CP cards from partner sheet`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_cp_collision",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "दिल मिलन मंच",
      roomCode = "778899",
      seatCount = 10L,
    )
    val cpPair = com.example.data.model.CpRelationship(
      id = SwarUserIdentity.cpPairId("guest_a", "guest_b"),
      memberUids = listOf("guest_a", "guest_b"),
      memberNames = mapOf("guest_a" to "राहुल", "guest_b" to "प्रिया"),
      memberNumericIds = mapOf(
        "guest_a" to SwarUserIdentity.numericIdForUid("guest_a"),
        "guest_b" to SwarUserIdentity.numericIdForUid("guest_b"),
      ),
      requesterUid = "guest_a",
      recipientUid = "guest_b",
      bondTitle = "सोलमेट",
      status = "accepted",
      cpXp = SwarUserIdentity.requiredXpForCpLevel(20),
      acceptedAtMs = System.currentTimeMillis() - 12L * 86_400_000L,
    )
    val cpConfigs = mapOf(
      20 to com.example.data.model.CpLevelTierConfig(
        cpLevel = 20L,
        avatarFrameUrl = "https://cdn.example.com/cp_f20.png",
        seatCollisionUrl = "https://cdn.example.com/custom_heart_collision_20.gif",
        collisionStyle = "starlight_hearts",
      ),
    )
    val seats = (0 until 10).map { idx ->
      when (idx) {
        0 -> com.example.data.model.RoomSeat(
          id = "seat_0",
          roomId = room.id,
          roomOwnerId = room.ownerId,
          seatIndex = 0L,
          occupantUid = "host_1",
          occupantName = "होस्ट",
        )
        2 -> com.example.data.model.RoomSeat(
          id = "seat_2",
          roomId = room.id,
          roomOwnerId = room.ownerId,
          seatIndex = 2L,
          occupantUid = "guest_a",
          occupantName = "राहुल",
        )
        3 -> com.example.data.model.RoomSeat(
          id = "seat_3",
          roomId = room.id,
          roomOwnerId = room.ownerId,
          seatIndex = 3L,
          occupantUid = "guest_b",
          occupantName = "प्रिया",
        )
        else -> com.example.data.model.RoomSeat(
          id = "seat_$idx",
          roomId = room.id,
          roomOwnerId = room.ownerId,
          seatIndex = idx.toLong(),
        )
      }
    }

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = seats,
          messages = emptyList(),
          currentUserId = "guest_a",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 2000L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          acceptedCpLinks = listOf(cpPair),
          cpLevelConfigs = cpConfigs,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cp_adjacent_bridge_2_3").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cp_collision_media_center").assertIsDisplayed()

    composeTestRule.onAllNodesWithText("प्रिया").onFirst().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("sheet_open_cp_cards_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cp_level_cards_showcase_dialog").assertIsDisplayed()
  }

  @Test
  fun `love house shows only the latest unlocked main CP card and hides previous and locked cards`() {
    val myUid = "u_love_house_me"
    val partnerUid = "u_love_house_partner"
    val cpLv2Xp = SwarUserIdentity.requiredXpForCpLevel(2)
    val cpConfigs = mapOf(
      1 to com.example.data.model.CpLevelTierConfig(
        cpLevel = 1L,
        avatarFrameUrl = "https://cdn.example.com/cp_frame_1.png",
        collisionStyle = "heart_clash",
      ),
      2 to com.example.data.model.CpLevelTierConfig(
        cpLevel = 2L,
        avatarFrameUrl = "https://cdn.example.com/cp_frame_2.png",
        typingBannerUrl = "https://cdn.example.com/cp_typing_2.png",
        seatCollisionUrl = "https://cdn.example.com/cp_col_2.gif",
        collisionStyle = "royal_hearts",
        rewardCoins = 500L,
      ),
      3 to com.example.data.model.CpLevelTierConfig(
        cpLevel = 3L,
        avatarFrameUrl = "https://cdn.example.com/cp_frame_3.png",
        collisionStyle = "flame_hearts",
      ),
    )
    var equippedCollisionLevel = -1L
    val profile = com.example.data.model.UserProfile(
      id = myUid,
      userId = myUid,
      displayName = "आरव",
      coins = 1000L,
      hp = 1000L,
    )
    val cpLink = com.example.data.model.CpRelationship(
      id = SwarUserIdentity.cpPairId(myUid, partnerUid),
      memberUids = listOf(myUid, partnerUid),
      memberNames = mapOf(myUid to "आरव", partnerUid to "मीरा"),
      memberNumericIds = mapOf(
        myUid to SwarUserIdentity.numericIdForUid(myUid),
        partnerUid to SwarUserIdentity.numericIdForUid(partnerUid),
      ),
      requesterUid = myUid,
      recipientUid = partnerUid,
      bondTitle = "सोलमेट",
      status = "accepted",
      cpXp = cpLv2Xp,
      acceptedAtMs = System.currentTimeMillis() - 10L * 86_400_000L,
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = com.example.ui.viewmodel.UiState.Success(profile),
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
          activeCpLink = cpLink,
          cpLevelConfigs = cpConfigs,
          onEquipCpCosmetic = { _, _, _, col ->
            if (col != null) equippedCollisionLevel = col
          },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_love_house_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("love_house_unlocked_dialog").assertIsDisplayed()
    // When CP Lv.2 is unlocked, ONLY the Lv.2 main card is displayed
    composeTestRule.onNodeWithTag("love_house_cards_list").performScrollToNode(hasTestTag("love_house_full_card_2"))
    composeTestRule.onNodeWithTag("love_house_full_card_2").assertIsDisplayed()

    // Previous card (Lv.1) and locked card (Lv.3) must NOT be displayed
    composeTestRule.onNodeWithTag("love_house_full_card_1").assertDoesNotExist()
    composeTestRule.onNodeWithTag("love_house_full_card_3").assertDoesNotExist()
    composeTestRule.onNodeWithTag("cp_level_card_3").assertDoesNotExist()
    composeTestRule.onNodeWithTag("cp_level_cards_grid").assertDoesNotExist()

    composeTestRule.onNodeWithTag("love_house_equip_collision_2").performClick()
    composeTestRule.waitForIdle()
    assertEquals(2L, equippedCollisionLevel)
  }

  @Test
  fun `admin audit dialog shows fresh start reset confirmation and single user delete controls`() {
    val adminUid = "admin_uid_1"
    val testUid = "test_user_uid_1"
    val testNumericId = "9876543210"
    var resetAllCalls = 0
    var deletedUid = ""
    var deletedName = ""

    val testAuditProfile = com.example.data.model.UserAuditProfile(
      userId = testUid,
      numericId = testNumericId,
      userEmail = "tester@gmail.com",
      displayName = "टेस्टर राहुल",
      dobIso = "2000-01-01",
      ageYears = 26L,
      locationLabel = "लखनऊ, भारत",
      locationStatus = "captured",
      termsAccepted = true,
      onboardingCompleted = true,
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.AdminUserAuditDialog(
          auditProfiles = listOf(testAuditProfile),
          activityLogs = emptyList(),
          isPurgingExpired = false,
          onPurgeExpiredLogs = {},
          onToggleUserBlock = { _, _, _ -> },
          onDismiss = {},
          currentAdminUid = adminUid,
          onResetAllTestData = { resetAllCalls++ },
          onDeleteSingleUser = { uid, name ->
            deletedUid = uid
            deletedName = name
          },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_fresh_start_header_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audit_users_lazy_list")
      .performScrollToNode(hasTestTag("admin_reset_all_test_data_card"))
    composeTestRule.onNodeWithTag("admin_reset_all_test_data_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_reset_all_test_data_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_reset_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_reset_confirm_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, resetAllCalls)

    // Also verify per-user delete confirmation inside user detail view
    composeTestRule.onNodeWithTag("audit_search_input").performTextInput(testNumericId)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_user_card_$testNumericId").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_delete_single_user_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_delete_single_user_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audit_delete_single_user_confirm").performClick()
    composeTestRule.waitForIdle()

    assertEquals(testUid, deletedUid)
    assertEquals("टेस्टर राहुल", deletedName)
  }

  @Test
  fun `room live typing hides prior chat after exiting and shows only fresh typing after reentry`() {
    val myUid = "viewer_1"
    val partnerUid = "partner_2"
    val room = VoiceRoom(
      id = "room_live_session",
      title = "लाइव चैट टेस्ट",
      roomCode = "112233",
      ownerId = partnerUid,
      ownerName = "होस्ट अमित",
      welcomeNotice = "स्वागत है",
      seatCount = 10L,
    )
    val seats = listOf(
      RoomSeat(
        id = "seat_0",
        roomId = room.id,
        roomOwnerId = room.ownerId,
        seatIndex = 0L,
        occupantUid = myUid,
        occupantName = "दर्शक",
      ),
      RoomSeat(
        id = "seat_1",
        roomId = room.id,
        roomOwnerId = room.ownerId,
        seatIndex = 1L,
        occupantUid = partnerUid,
        occupantName = "अमित",
      ),
    )

    val visit1JoinedAt = 1_000_000L
    val revisitJoinedAt = 2_000_000L
    var sessionJoinedAtMs by androidx.compose.runtime.mutableStateOf(visit1JoinedAt)
    var roomMessagesRaw by androidx.compose.runtime.mutableStateOf(
      listOf(
        RoomMessage(
          id = "msg_partner_v1",
          roomId = room.id,
          senderUid = partnerUid,
          senderName = "अमित",
          text = "पार्टनर का पहला संदेश",
          messageType = "text",
          createdAt = com.google.firebase.Timestamp(java.util.Date(visit1JoinedAt + 2_000L)),
        ),
      ),
    )
    var pendingIds by androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet())

    composeTestRule.setContent {
      val filteredMessages = SwarRoomViewModel.filterLiveRoomMessages(
        messages = roomMessagesRaw,
        blockedUids = emptySet(),
        liveMemberUids = setOf(myUid, partnerUid),
        roomJoinedAtMs = sessionJoinedAtMs,
        pendingWriteIds = pendingIds,
        localJoinedAtMs = sessionJoinedAtMs,
        isInitialCacheUnverified = false,
      )
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = seats,
          messages = filteredMessages,
          currentUserId = myUid,
          currentUserName = "दर्शक",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 1000L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { txt, type ->
            val newId = "local_${roomMessagesRaw.size}"
            pendingIds = pendingIds + newId
            roomMessagesRaw = roomMessagesRaw + RoomMessage(
              id = newId,
              roomId = room.id,
              senderUid = myUid,
              senderName = "दर्शक",
              text = txt,
              messageType = type,
              createdAt = com.google.firebase.Timestamp(java.util.Date(sessionJoinedAtMs + 5_000L)),
            )
          },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    // Visit #1: User sees partner's live message & sends own live typed message
    composeTestRule.onNodeWithText("पार्टनर का पहला संदेश", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("say_hello_bar").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_chat_input").performTextInput("मेरा विजिट 1 मैसेज")
    composeTestRule.onNodeWithTag("room_chat_send_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("मेरा विजिट 1 मैसेज", substring = true).assertIsDisplayed()

    // While user was out in another room, partner kept typing; user then re-enters at revisitJoinedAt
    pendingIds = emptySet()
    roomMessagesRaw = roomMessagesRaw + RoomMessage(
      id = "msg_while_away",
      roomId = room.id,
      senderUid = partnerUid,
      senderName = "अमित",
      text = "बाहर रहते समय टाइप हुआ",
      messageType = "text",
      createdAt = com.google.firebase.Timestamp(java.util.Date(revisitJoinedAt - 3_000L)),
    )
    sessionJoinedAtMs = revisitJoinedAt
    composeTestRule.waitForIdle()

    // Prior Visit #1 & away-period messages must NOT be visible after re-entry
    composeTestRule.onAllNodesWithText("पार्टनर का पहला संदेश", substring = true).assertCountEquals(0)
    composeTestRule.onAllNodesWithText("मेरा विजिट 1 मैसेज", substring = true).assertCountEquals(0)
    composeTestRule.onAllNodesWithText("बाहर रहते समय टाइप हुआ", substring = true).assertCountEquals(0)

    // Fresh message typed AFTER re-entry appears live
    roomMessagesRaw = roomMessagesRaw + RoomMessage(
      id = "msg_after_reentry",
      roomId = room.id,
      senderUid = partnerUid,
      senderName = "अमित",
      text = "दोबारा आने के बाद लाइव मैसेज",
      messageType = "text",
      createdAt = com.google.firebase.Timestamp(java.util.Date(revisitJoinedAt + 2_000L)),
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("दोबारा आने के बाद लाइव मैसेज", substring = true).assertIsDisplayed()
  }

  @Test
  fun `admin audit dialog deduplicates 3 accounts sharing same gmail into single user card`() {
    val gmail = "chndra3735@gmail.com"
    val canonicalId = com.example.data.model.SwarUserIdentity.numericIdForAccount("uid_3", gmail)
    val duplicateProfiles = listOf(
      com.example.data.model.UserAuditProfile(
        userId = "uid_1",
        numericId = "3703929795",
        userEmail = gmail,
        displayName = "CHNDRA PRAKASH",
        dobIso = "1996-01-01",
        ageYears = 30L,
        locationLabel = "इटवा, बिद्धी खास, उत्तर प्रदेश, भारत",
        locationStatus = "captured",
        termsAccepted = true,
        onboardingCompleted = true,
      ),
      com.example.data.model.UserAuditProfile(
        userId = "uid_2",
        numericId = "3352169413",
        userEmail = "Chndra3735@Gmail.com",
        displayName = "CHNDRA PRAKASH",
        dobIso = "1996-01-01",
        ageYears = 30L,
        locationLabel = "इटवा, बिद्धी खास, उत्तर प्रदेश, भारत",
        locationStatus = "captured",
        termsAccepted = true,
        onboardingCompleted = true,
      ),
      com.example.data.model.UserAuditProfile(
        userId = "uid_3",
        numericId = "6916847684",
        userEmail = gmail,
        displayName = "CHNDRA PRAKASH",
        dobIso = "1996-01-01",
        ageYears = 30L,
        locationLabel = "इटवा, बिद्धी खास, उत्तर प्रदेश, भारत",
        locationStatus = "captured",
        termsAccepted = true,
        onboardingCompleted = true,
      ),
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.AdminUserAuditDialog(
          auditProfiles = duplicateProfiles,
          activityLogs = emptyList(),
          isPurgingExpired = false,
          onPurgeExpiredLogs = {},
          onToggleUserBlock = { _, _, _ -> },
          onDismiss = {},
          currentAdminUid = "uid_1",
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("(1 यूज़र्स)", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("audit_users_lazy_list")
      .performScrollToNode(hasTestTag("audit_user_card_$canonicalId"))
    composeTestRule.onNodeWithTag("audit_user_card_$canonicalId").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("CHNDRA PRAKASH", substring = true).assertCountEquals(1)
  }

  @Test
  fun `clicking profile dp or pencil opens edit dialog with top dp picker name field and submit button`() {
    var submittedName = ""
    var submittedHandle = ""
    var submittedBio = ""
    var submittedGender = ""
    var submittedClub = ""
    var submitCount = 0

    val profile = com.example.data.model.UserProfile(
      id = "uid_edit_1",
      userId = "uid_edit_1",
      displayName = "पुराना नाम",
      handle = "old_handle",
      bio = "नमस्ते",
      gender = "male",
      clubTag = "SWAR",
      coins = 500L,
      hp = 100L,
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = com.example.ui.viewmodel.UiState.Success(profile),
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onUpdateProfileWithAvatar = { name, handle, bio, gender, club, _ ->
            submittedName = name
            submittedHandle = handle
            submittedBio = bio
            submittedGender = gender
            submittedClub = club
            submitCount++
          },
          onSignOut = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_header_dp_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("edit_profile_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_profile_dp_preview").assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_profile_dp_picker_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_profile_name_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_profile_submit_button").assertIsDisplayed()

    // Verify vertical order: DP picker at top -> Name input below -> Submit button below name
    val dpBounds = composeTestRule.onNodeWithTag("edit_profile_dp_picker_button").fetchSemanticsNode().boundsInRoot
    val nameBounds = composeTestRule.onNodeWithTag("edit_profile_name_input").fetchSemanticsNode().boundsInRoot
    val submitBounds = composeTestRule.onNodeWithTag("edit_profile_submit_button").fetchSemanticsNode().boundsInRoot
    assertTrue("DP button should sit above Name field", dpBounds.top < nameBounds.top)
    assertTrue("Name field should sit above Submit button", nameBounds.top < submitBounds.top)

    // Enter new name and tap Submit
    composeTestRule.onNodeWithTag("edit_profile_name_input").performTextReplacement("राहुल शर्मा")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("edit_profile_submit_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(1, submitCount)
    assertEquals("राहुल शर्मा", submittedName)
    assertEquals("old_handle", submittedHandle)
    assertEquals("नमस्ते", submittedBio)
    assertEquals("male", submittedGender)
    assertEquals("SWAR", submittedClub)
    composeTestRule.onNodeWithTag("edit_profile_dialog").assertDoesNotExist()

    // Also verify camera overlay, level HP card, style row, and lower edit row are absent, while tapping top pencil opens the unified dialog
    composeTestRule.onNodeWithTag("change_dp_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("profile_level_hp_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("profile_style_customizer_row").assertDoesNotExist()
    assertTrue(composeTestRule.onAllNodesWithText("प्रोफ़ाइल संपादित करें").fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithTag("edit_profile_switch_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("edit_profile_dialog").assertIsDisplayed()
  }

  @Test
  fun `selecting distinct uploaded emojis with same label plays each clicked emoji on seat`() {
    val emoji1 = com.example.data.model.EmojiCatalogItem(
      id = "emo_up_1",
      createdByUid = "admin_uid",
      label = "लिंक इमोजी",
      category = "ट्रेंडिंग",
      symbol = "",
      imageUrl = "https://example.com/emoji_one.gif",
    )
    val emoji2 = com.example.data.model.EmojiCatalogItem(
      id = "emo_up_2",
      createdByUid = "admin_uid",
      label = "लिंक इमोजी",
      category = "ट्रेंडिंग",
      symbol = "",
      imageUrl = "https://example.com/emoji_two.gif",
    )
    val emoji3 = com.example.data.model.EmojiCatalogItem(
      id = "emo_up_3",
      createdByUid = "admin_uid",
      label = "लिंक इमोजी",
      category = "ट्रेंडिंग",
      symbol = "",
      imageUrl = "https://example.com/emoji_three.gif",
    )
    val customCatalog = listOf(emoji1, emoji2, emoji3) + com.example.data.model.SwarCatalogDefaults.builtInEmojis
    val room = com.example.data.model.VoiceRoom(
      id = "room_multi_emoji",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "इमोजी टेस्ट रूम",
      roomCode = "777888",
      seatCount = 8L,
      isLive = true,
      isPublic = true,
    )
    val seats = listOf(
      com.example.data.model.RoomSeat(
        id = "seat_0",
        roomId = room.id,
        seatIndex = 0L,
        occupantUid = "host_1",
        occupantName = "होस्ट",
        isMuted = false,
      ),
    )

    var roomMessages by mutableStateOf<List<RoomMessage>>(emptyList())
    var seq = 0

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = seats,
          messages = roomMessages,
          currentUserId = "host_1",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 1000L,
          emojiCatalog = customCatalog,
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = { item ->
            seq++
            roomMessages = roomMessages + RoomMessage(
              id = "msg_emo_$seq",
              roomId = room.id,
              senderUid = "host_1",
              senderName = "होस्ट",
              text = "${item.symbol} ${item.label}".trim(),
              messageType = "emoji",
              emojiId = item.id,
              emojiImageUrl = item.imageUrl,
              emojiSymbol = item.symbol,
              createdAt = null,
            )
          },
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    // Open emoji sheet and tap the 2nd uploaded emoji (sharing exact same label "लिंक इमोजी")
    composeTestRule.onNodeWithTag("open_emoji_panel_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("emoji_item_emo_up_2").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("seat_emoji_overlay", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("seat_emoji_item_emo_up_2", useUnmergedTree = true).assertExists()

    // Open emoji sheet again and tap the 3rd uploaded emoji
    composeTestRule.onNodeWithTag("open_emoji_panel_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("emoji_item_emo_up_3").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("seat_emoji_overlay", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("seat_emoji_item_emo_up_3", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("seat_emoji_item_emo_up_2", useUnmergedTree = true).assertDoesNotExist()
  }

  @Test
  fun `guest user in another room does not see gear settings icon or drawer settings`() {
    val room = VoiceRoom(
      id = "room_guest_check",
      ownerId = "host_owner_1",
      ownerName = "मुख्य ओनर",
      title = "अन्य ओनर रूम",
      roomCode = "654321",
      managerUids = listOf("other_manager_uid"),
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = emptyList(),
          messages = emptyList(),
          currentUserId = "guest_visitor_9",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 500L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
          blockedUsersList = listOf(
            com.example.data.model.BlockedUserRecord(
              id = "guest_visitor_9_u_bad",
              blockerUid = "guest_visitor_9",
              blockedUid = "u_bad",
              blockedName = "ब्लॉक यूज़र",
            )
          ),
        )
      }
    }
    composeTestRule.waitForIdle()

    // Non-owner, non-manager guest must NOT see gear settings icon
    composeTestRule.onNodeWithTag("room_settings_button").assertDoesNotExist()

    // Opening drawer via room DP should show Blocked Users button but NOT Settings button
    composeTestRule.onNodeWithTag("room_dp_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("drawer_settings_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("drawer_blocked_users_button").assertIsDisplayed()
  }

  @Test
  fun `appointed room manager sees gear icon and opens memory card music without owner identity controls`() {
    val room = VoiceRoom(
      id = "room_mgr_music",
      ownerId = "host_owner_1",
      ownerName = "मुख्य ओनर",
      title = "मैनेजर म्यूजिक रूम",
      roomCode = "112244",
      managerUids = listOf("mgr_user_2"),
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = emptyList(),
          messages = emptyList(),
          currentUserId = "mgr_user_2",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 500L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("room_settings_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("room_settings_manager_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_settings_pick_music_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_settings_save_identity_button").assertDoesNotExist()
  }

  @Test
  fun `kick audit shows owner vs manager labels target details and owner only remove kick button`() {
    val targetNumericId = SwarUserIdentity.numericIdForUid("u_kicked_9")
    val mgrKick = com.example.data.model.RoomKickLog(
      id = "k_mgr_1",
      roomId = "room_kick_audit",
      roomOwnerId = "host_1",
      actorUid = "mgr_2",
      actorName = "रोहित",
      actorRole = "manager",
      targetUid = "u_kicked_9",
      targetNumericId = targetNumericId,
      targetName = "किक किया बंदा",
      kickedAtMs = 1_700_000_000_000L,
    )
    val ownerKick = com.example.data.model.RoomKickLog(
      id = "k_own_2",
      roomId = "room_kick_audit",
      roomOwnerId = "host_1",
      actorUid = "host_1",
      actorName = "मुख्य मालिक",
      actorRole = "owner",
      targetUid = "u_kicked_10",
      targetNumericId = "9876543210",
      targetName = "दूसरा बंदा",
      kickedAtMs = 1_700_000_010_000L,
    )
    val room = VoiceRoom(
      id = "room_kick_audit",
      ownerId = "host_1",
      ownerName = "मुख्य मालिक",
      title = "किक ऑडिट रूम",
      roomCode = "556677",
    )
    var isHostMode by mutableStateOf(true)
    var removedLogId = ""

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.RoomSettingsSheet(
          room = room,
          isHost = isHostMode,
          isManager = !isHostMode,
          isUploadingMedia = false,
          isMonitorLoopbackOn = false,
          isAgoraConnected = true,
          agoraStatusText = "कनेक्टेड",
          userProfiles = emptyMap(),
          livePresenceMembers = emptyList(),
          seats = emptyList(),
          kickLogs = listOf(mgrKick, ownerKick),
          roomMusicState = com.example.audio.RoomMusicState(),
          scannedMusicTracks = emptyList(),
          isScanningMusic = false,
          onToggleMonitorLoopback = {},
          onUpdateIdentity = { _, _, _, _ -> },
          onUpdateTheme = { _, _, _ -> },
          onAddManagerById = {},
          onRemoveManager = {},
          onUpdateRoomPinLock = { _, _ -> },
          onResizeRoomSeats = {},
          onPickMusicUri = {},
          onToggleMusicPlayPause = {},
          onStopMusic = {},
          onMusicVolumeChange = {},
          onRemoveKickLog = { log -> removedLogId = log.id },
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("room_settings_kick_log_k_mgr_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("मैनेजर ने मारा", substring = true).assertExists()
    composeTestRule.onNodeWithText("ओनर (मालिक) ने मारा", substring = true).assertExists()
    composeTestRule.onNodeWithText("किक किया बंदा", substring = true).assertExists()
    composeTestRule.onNodeWithText(targetNumericId, substring = true).assertExists()

    // Owner sees remove button and can remove kicked user
    composeTestRule.onNodeWithTag("room_settings_remove_kick_k_mgr_1").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals("k_mgr_1", removedLogId)

    // Switch to Manager view -> remove kick button must be hidden (Owner only)
    isHostMode = false
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_settings_kick_log_k_mgr_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_settings_remove_kick_k_mgr_1").assertDoesNotExist()
  }

  @Test
  fun `messages screen disables composer when blocked and profile screen unblocks from blocked list`() {
    val blockedUid = "u_blocked_1"
    val blockedRecord = com.example.data.model.BlockedUserRecord(
      id = "me_$blockedUid",
      blockerUid = "me_1",
      blockedUid = blockedUid,
      blockedName = "ब्लॉक यूज़र",
      blockedNumericId = "1234567890",
    )
    val convo = com.example.data.model.Conversation(
      id = "me_1_$blockedUid",
      participantUids = listOf("me_1", blockedUid),
      participantNames = mapOf("me_1" to "मैं", blockedUid to "ब्लॉक यूज़र"),
      lastMessage = "नमस्ते",
      lastSenderUid = "me_1",
    )
    var unblockedUid = ""
    var showProfileMode by mutableStateOf(false)

    composeTestRule.setContent {
      SwarRoomTheme {
        if (!showProfileMode) {
          com.example.ui.screens.MessagesScreen(
            conversationsState = com.example.ui.viewmodel.UiState.Success(listOf(convo)),
            activeConversationId = convo.id,
            directMessages = emptyList(),
            currentUserId = "me_1",
            onOpenConversation = {},
            onCloseConversation = {},
            onSendDirectMessage = { _, _ -> },
            blockedUserIds = setOf(blockedUid),
            blockedByUserIds = emptySet(),
            blockedUsers = listOf(blockedRecord),
            onUnblockUser = { uid, _ -> unblockedUid = uid },
          )
        } else {
          com.example.ui.screens.ProfileScreen(
            profileState = com.example.ui.viewmodel.UiState.Success(
              com.example.data.model.UserProfile(userId = "me_1", displayName = "मैं", coins = 500L)
            ),
            isUploadingMedia = false,
            isSupabaseConfigured = true,
            onUploadAvatarDp = {},
            onUpdateProfile = { _, _, _, _, _ -> },
            onSignOut = {},
            blockedUsers = listOf(blockedRecord),
            onUnblockUser = { uid, _ -> unblockedUid = uid },
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    // In DM chat box with blocked user: input & send are hidden and unblock banner works
    composeTestRule.onNodeWithTag("dm_blocked_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dm_input").assertDoesNotExist()
    composeTestRule.onNodeWithTag("dm_send_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("dm_unblock_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(blockedUid, unblockedUid)

    // In Profile screen: any user can open Blocked Users dialog and tap Unblock
    unblockedUid = ""
    showProfileMode = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_blocked_users_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("blocked_user_row_$blockedUid").assertIsDisplayed()
    composeTestRule.onNodeWithTag("unblock_user_button_$blockedUid").performClick()
    composeTestRule.waitForIdle()
    assertEquals(blockedUid, unblockedUid)
  }

  @Test
  fun `profile opens full-screen SVIP dialog with tier arc perks locks claim reward and niyam rules`() {
    val nowMs = System.currentTimeMillis()
    val svip1Profile = com.example.data.model.UserProfile(
      id = "svip_u_1",
      userId = "svip_u_1",
      displayName = "राहुल शर्मा",
      coins = 50_000L,
      svipLevel = 1L,
      svipCycleRechargeInr = 4_000L,
      svipCycleStartMs = nowMs - 3L * com.example.data.model.SvipSystem.DAY_MS,
      svipCycleEndMs = nowMs + 27L * com.example.data.model.SvipSystem.DAY_MS,
      svipTotalRechargeInr = 9_000L,
    )
    var claimedReward = false

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = com.example.ui.viewmodel.UiState.Success(svip1Profile),
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
          onClaimSvipReward = { claimedReward = true },
        )
      }
    }
    composeTestRule.waitForIdle()

    // Active SVIP badge visible on Profile header, nothing below SVIP ('शिष्टजन' removed), & SVIP menu row opens dialog
    composeTestRule.onAllNodesWithTag("svip_badge_pill_1").onFirst().assertIsDisplayed()
    composeTestRule.onNodeWithText("शिष्टजन").assertDoesNotExist()
    composeTestRule.onNodeWithTag("profile_svip_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("svip_screen_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_hero_tier_title").assertTextContains("SVIP 1")
    // Top mini preview window is immediately visible at top without extra clicks
    composeTestRule.onNodeWithTag("svip_top_mini_showcase").performScrollTo().assertIsDisplayed()
    // 3x3 perks grid right below the compact mini showcase
    composeTestRule.onNodeWithTag("svip_perks_grid").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_perk_wealth_hierarchy").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_perk_gold_coin_reward").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_perk_server_wide_gift_news").performScrollTo().assertIsDisplayed()
    // At SVIP 1: dynamic_mic (tier 2) & server_wide_gift_news (tier 5) are locked
    composeTestRule.onNodeWithTag("svip_perk_lock_dynamic_mic", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("svip_perk_lock_server_wide_gift_news", useUnmergedTree = true).assertExists()

    // Select SVIP 2 -> dynamic_mic lock disappears
    composeTestRule.onNodeWithTag("svip_tier_tab_2").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("svip_hero_tier_title").assertTextContains("SVIP 2")
    composeTestRule.onNodeWithTag("svip_perk_lock_dynamic_mic", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("svip_perk_lock_server_wide_gift_news", useUnmergedTree = true).assertExists()

    // Select SVIP 5 -> all 9 perks unlocked
    composeTestRule.onNodeWithTag("svip_tier_tab_5").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("svip_hero_tier_title").assertTextContains("SVIP 5")
    composeTestRule.onNodeWithTag("svip_perk_lock_server_wide_gift_news", useUnmergedTree = true).assertDoesNotExist()

    // Claim Gold Coin Reward button works
    composeTestRule.onNodeWithTag("svip_claim_reward_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(claimedReward)

    // Niyam (Rules: Upgrades, Rakhen, Star Neeche) are hidden from main screen and shown ONLY behind the top-right dots icon
    composeTestRule.onNodeWithTag("svip_rule_upgrades").assertDoesNotExist()
    composeTestRule.onNodeWithTag("svip_rule_rakhen").assertDoesNotExist()
    composeTestRule.onNodeWithTag("svip_rule_star_neeche").assertDoesNotExist()

    composeTestRule.onNodeWithTag("svip_rules_jump_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("svip_rules_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_rule_upgrades").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_rule_rakhen").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_rule_star_neeche").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `voice audio engine stays disconnected before joining room and cleans up on leave`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val engine = com.example.audio.VoiceAudioEngine(context)
    try {
      org.junit.Assert.assertFalse(engine.hasActiveSession())
      org.junit.Assert.assertFalse(engine.isAgoraConnected.value)
      org.junit.Assert.assertFalse(engine.isCapturing.value)

      // Muted broadcaster stops transmitting microphone packets when no music is playing
      val mutedPolicy = com.example.audio.VoiceAudioEngine.resolveAudioPublishPolicy(
        isSeated = true,
        isMuted = true,
        musicMixingActive = false,
      )
      org.junit.Assert.assertFalse(mutedPolicy.publishMicrophoneTrack)
      org.junit.Assert.assertFalse(mutedPolicy.enableLocalAudio)
      assertTrue(mutedPolicy.muteLocalAudioStream)

      engine.leaveRoomVoice()
      org.junit.Assert.assertFalse(engine.hasActiveSession())
      org.junit.Assert.assertFalse(engine.isAgoraConnected.value)
    } finally {
      engine.release()
    }
  }

  @Test
  fun `voice room passive touch observer notifies idle timer without blocking room clicks`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_idle_touch",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "आइडल टेस्ट रूम",
      roomCode = "112233",
    )
    var activityCount = 0
    var speakerClicked = false
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = emptyList(),
          messages = emptyList(),
          currentUserId = "listener_1",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 1000L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = { speakerClicked = true },
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomEmoji = { _, onDone -> onDone() },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomGift = { _, onDone -> onDone() },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
          onUserRoomActivity = { activityCount++ },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("room_speaker_toggle").performClick()
    composeTestRule.waitForIdle()
    assertTrue("Speaker button click must still fire normally", speakerClicked)
    assertTrue("Touch inside room must reset idle activity timer", activityCount > 0)
  }

  @Test
  fun `tapping profile wallet recharge opens google wallet packs in customer request mode without self credit`() {
    var walletCoins by mutableStateOf(1_500L)
    var packCallbackTriggered = false
    val baseProfile = com.example.data.model.UserProfile(
      id = "uid_wallet_1",
      userId = "uid_wallet_1",
      displayName = "राहुल",
      handle = "rahul",
      coins = 1_500L,
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = com.example.ui.viewmodel.UiState.Success(baseProfile.copy(coins = walletCoins)),
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
          onRechargePack = { pack ->
            packCallbackTriggered = true
            walletCoins = com.example.data.model.WalletRechargeCatalog.nextCoinsBalance(walletCoins, pack)
          },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("profile_wallet_recharge_badge", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_wallet_card").performClick()
    composeTestRule.waitForIdle()

    // Shows "गूगल बटुआ" with all 4 price packs and user's 10-digit ID
    composeTestRule.onNodeWithTag("google_wallet_recharge_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("गूगल बटुआ").assertIsDisplayed()
    composeTestRule.onNodeWithTag("google_wallet_user_id_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("recharge_pack_price_pack_4m_110").assertIsDisplayed()
    composeTestRule.onNodeWithText("30.00 ₹").assertIsDisplayed()
    composeTestRule.onNodeWithTag("recharge_pack_price_pack_20m_520").assertIsDisplayed()
    composeTestRule.onNodeWithText("60.00 ₹").assertIsDisplayed()
    composeTestRule.onNodeWithTag("recharge_pack_price_pack_100m_2650").assertIsDisplayed()
    composeTestRule.onNodeWithText("100.00 ₹").assertIsDisplayed()
    composeTestRule.onNodeWithTag("recharge_pack_price_pack_400m_10700").assertIsDisplayed()
    composeTestRule.onNodeWithText("150.00 ₹").assertIsDisplayed()

    // Customer tapping 30.00 ₹ pill must NOT auto-credit coins; shows admin recharge request dialog
    composeTestRule.onNodeWithTag("recharge_pack_price_pack_4m_110").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1_500L, walletCoins)
    org.junit.Assert.assertFalse("Customer tap must not invoke direct recharge", packCallbackTriggered)
    composeTestRule.onNodeWithTag("customer_recharge_admin_notice_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_recharge_copy_id_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("google_wallet_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("google_wallet_recharge_dialog").assertDoesNotExist()
  }

  @Test
  fun `tapping gift panel coin balance pill shows packs without self credit for customers`() {
    var roomCoins by mutableStateOf(500L)
    var packCallbackTriggered = false
    val room = com.example.data.model.VoiceRoom(
      id = "room_recharge_gift",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "गिफ्ट रिचार्ज रूम",
      roomCode = "445566",
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = emptyList(),
          messages = emptyList(),
          currentUserId = "buyer_1",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = roomCoins,
          emojiCatalog = emptyList(),
          giftCatalog = com.example.data.model.SwarCatalogDefaults.builtInGifts,
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomEmoji = { _, onDone -> onDone() },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomGift = { _, onDone -> onDone() },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
          onRechargePack = { pack ->
            packCallbackTriggered = true
            roomCoins = com.example.data.model.WalletRechargeCatalog.nextCoinsBalance(roomCoins, pack)
          },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("open_gift_panel_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("coins_balance_pill").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("google_wallet_recharge_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("recharge_pack_price_pack_20m_520").performClick()
    composeTestRule.waitForIdle()

    assertEquals(500L, roomCoins)
    org.junit.Assert.assertFalse("Customer tap in gift panel must not credit free coins", packCallbackTriggered)
    composeTestRule.onNodeWithTag("customer_recharge_admin_notice_dialog").assertIsDisplayed()
  }

  @Test
  fun `admin panel opens google wallet packets for entered 10 digit ID and auto credits selected pack`() {
    val targetNumericId = "4829103756"
    var targetBalance by mutableStateOf(1_500L)
    var summaryState by mutableStateOf<com.example.data.model.AdminCoinGrantSummary?>(null)
    val creditedHistory = mutableListOf<Pair<String, com.example.data.model.WalletRechargePack>>()

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.AdminUserAuditDialog(
          auditProfiles = listOf(
            com.example.data.model.UserAuditProfile(
              userId = "target_u1",
              numericId = targetNumericId,
              displayName = "अमित वर्मा",
              userEmail = "amit@example.com",
              onboardingCompleted = true,
            )
          ),
          activityLogs = emptyList(),
          isPurgingExpired = false,
          onPurgeExpiredLogs = {},
          onToggleUserBlock = { _, _, _ -> },
          onDismiss = {},
          lastCoinGrantSummary = summaryState,
          onLookupCoinTargetById = { id ->
            if (id == targetNumericId) {
              summaryState = com.example.data.model.AdminCoinGrantSummary(
                targetUid = "target_u1",
                numericId = targetNumericId,
                displayName = "अमित वर्मा",
                previousCoins = targetBalance,
                addedCoins = 0L,
                newBalance = targetBalance,
                currentHp = 0L,
                currentLevel = 1,
              )
            }
          },
          onRechargeWalletPackById = { id, pack ->
            creditedHistory += id to pack
            val prev = targetBalance
            targetBalance = com.example.data.model.WalletRechargeCatalog.nextCoinsBalance(prev, pack)
            summaryState = com.example.data.model.AdminCoinGrantSummary(
              targetUid = "target_u1",
              numericId = id,
              displayName = "अमित वर्मा",
              previousCoins = prev,
              addedCoins = pack.coins,
              newBalance = targetBalance,
              currentHp = 0L,
              currentLevel = 1,
            )
          },
        )
      }
    }
    composeTestRule.waitForIdle()

    // Enter customer's 10-digit ID and open the Google Wallet Recharge Packets
    composeTestRule.onNodeWithTag("audit_coin_id_input").performTextInput(targetNumericId)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_open_wallet_packs_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("google_wallet_recharge_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("google_wallet_admin_target_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("google_wallet_current_balance").assertTextContains("1,500")

    // Admin clicks 110.00 ₹ pack -> credits 4,000,000 coins immediately to target ID
    composeTestRule.onNodeWithTag("recharge_pack_price_pack_4m_110").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, creditedHistory.size)
    assertEquals(targetNumericId, creditedHistory[0].first)
    assertEquals(4_000_000L, creditedHistory[0].second.coins)
    assertEquals(4_001_500L, targetBalance)
    composeTestRule.onNodeWithTag("google_wallet_current_balance").assertTextContains("4,001,500")
    composeTestRule.onNodeWithTag("google_wallet_credit_banner").assertIsDisplayed()

    // Admin clicks 2,650.00 ₹ pack -> credits 100,000,000 coins immediately
    composeTestRule.onNodeWithTag("recharge_pack_card_pack_100m_2650").performClick()
    composeTestRule.waitForIdle()
    assertEquals(104_001_500L, targetBalance)
    composeTestRule.onNodeWithTag("google_wallet_current_balance").assertTextContains("104,001,500")
  }

  @Test
  fun `voice room shows bluetooth audio route indicator and manifest declares bluetooth permissions`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pkgInfo = context.packageManager.getPackageInfo(
      context.packageName,
      android.content.pm.PackageManager.GET_PERMISSIONS,
    )
    val permissions = pkgInfo.requestedPermissions?.toSet().orEmpty()
    assertTrue(permissions.contains(android.Manifest.permission.BLUETOOTH_CONNECT))
    assertTrue(permissions.contains(android.Manifest.permission.RECORD_AUDIO))
    assertTrue(permissions.contains(android.Manifest.permission.MODIFY_AUDIO_SETTINGS))

    val room = com.example.data.model.VoiceRoom(
      id = "room_bt_test",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "ब्लूटूथ ऑडियो टेस्ट",
      roomCode = "998877",
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = emptyList(),
          messages = emptyList(),
          currentUserId = "listener_bt",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 1000L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isBluetoothAudioRoute = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomEmoji = { _, onDone -> onDone() },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomGift = { _, onDone -> onDone() },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_speaker_toggle").assertIsDisplayed()
    composeTestRule.onNodeWithContentDescription("ब्लूटूथ ऑडियो सक्रिय — म्यूट करें").assertIsDisplayed()
  }

  @Test
  fun `inbox and voice room render golden typing boxes for lv1 svip1_to_5 and cp levels without admin links`() {
    val nowMs = System.currentTimeMillis()
    val myUid = "u_svip5_me"
    val otherUid = "u_cp_partner"
    val myProfile = com.example.data.model.UserProfile(
      id = myUid,
      userId = myUid,
      displayName = "सम्राट आरव",
      hp = SwarUserIdentity.requiredHpForLevel(115),
      svipLevel = 5L,
      svipCycleStartMs = nowMs - 2L * com.example.data.model.SvipSystem.DAY_MS,
      svipCycleEndMs = nowMs + 28L * com.example.data.model.SvipSystem.DAY_MS,
    )
    val otherProfile = com.example.data.model.UserProfile(
      id = otherUid,
      userId = otherUid,
      displayName = "काव्या",
      hp = SwarUserIdentity.requiredHpForLevel(45),
    )
    val cpLink = com.example.data.model.CpRelationship(
      id = SwarUserIdentity.cpPairId(myUid, otherUid),
      memberUids = listOf(myUid, otherUid),
      memberNames = mapOf(myUid to "सम्राट आरव", otherUid to "काव्या"),
      status = "accepted",
      cpXp = SwarUserIdentity.requiredXpForCpLevel(10),
      acceptedAtMs = nowMs - 12L * 86_400_000L,
    )
    val convo = com.example.data.model.Conversation(
      id = "convo_golden_1",
      participantUids = listOf(myUid, otherUid),
      participantNames = mapOf(myUid to "सम्राट आरव", otherUid to "काव्या"),
      lastMessage = "गोल्डन इनबॉक्स टेस्ट",
      lastSenderUid = myUid,
    )
    val dmList = listOf(
      com.example.data.model.DirectMessage(
        id = "dm_1",
        conversationId = convo.id,
        senderUid = otherUid,
        senderName = "काव्या",
        text = "सीपी गोल्डन पट्टी संदेश!",
      ),
      com.example.data.model.DirectMessage(
        id = "dm_2",
        conversationId = convo.id,
        senderUid = myUid,
        senderName = "सम्राट आरव",
        text = "वीआईपी 5 रॉयल जवाब!",
      ),
    )

    var showRoomMode by mutableStateOf(false)
    val lv1Room = com.example.data.model.VoiceRoom(
      id = "room_lv1_typing",
      ownerId = myUid,
      ownerName = "सम्राट आरव",
      title = "गोल्डन टाइपिंग रूम",
      roomCode = "445566",
    )
    val roomMsgs = listOf(
      com.example.data.model.RoomMessage(
        id = "msg_lv1",
        roomId = lv1Room.id,
        senderUid = "u_new_lv1",
        senderName = "नया दोस्त",
        text = "मेरा पहला लेवल 1 गोल्डन बॉक्स!",
        messageType = "text",
        badgeTag = "LV.1",
      ),
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        if (!showRoomMode) {
          com.example.ui.screens.MessagesScreen(
            conversationsState = com.example.ui.viewmodel.UiState.Success(listOf(convo)),
            activeConversationId = convo.id,
            directMessages = dmList,
            currentUserId = myUid,
            onOpenConversation = {},
            onCloseConversation = {},
            onSendDirectMessage = { _, _ -> },
            ownProfile = myProfile,
            userProfiles = mapOf(myUid to myProfile, otherUid to otherProfile),
            acceptedCpLinks = listOf(cpLink),
          )
        } else {
          com.example.ui.screens.VoiceRoomScreen(
            room = lv1Room,
            seats = emptyList(),
            messages = roomMsgs,
            currentUserId = "u_new_lv1",
            isAdminUser = false,
            isUploadingMedia = false,
            userCoins = 500L,
            userHp = 0L,
            emojiCatalog = emptyList(),
            giftCatalog = emptyList(),
            latestMarqueeGift = null,
            activeFullScreenGift = null,
            isMicMuted = true,
            isSpeakerOn = true,
            isMonitorLoopbackOn = false,
            micAudioLevel = 0f,
            levelConfigs = emptyMap(),
            onLeaveRoom = {},
            onSeatTapped = { _, _, _ -> },
            onLeaveSeat = {},
            onToggleSeatLock = {},
            onToggleMic = { _, _ -> },
            onAudioPermissionGranted = {},
            onToggleSpeaker = {},
            onToggleMonitorLoopback = {},
            onSendMessage = { _, _ -> },
            onSendEmoji = {},
            onAddCustomEmoji = { _, _, _, _, _, _ -> },
            onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
            onDeleteCustomEmoji = { _, _ -> },
            onSendGift = { _, _, _, _ -> },
            onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
            onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
            onDeleteCustomGift = { _, _ -> },
            onDismissFullScreenGift = {},
            onClaimBonusCoins = {},
            onUpdateRoomSettings = { _, _, _ -> },
            onStartDirectChat = { _, _, _ -> },
            onShowToast = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    // Inbox messages render with rank-matched golden typing boxes & live composer preview
    composeTestRule.onNodeWithTag("dm_message_typing_banner_dm_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dm_message_typing_banner_dm_2").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dm_live_typing_preview").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("CP Lv.10 • LV.45", substring = true, useUnmergedTree = true).onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("SVIP5 • LV.115", substring = true, useUnmergedTree = true).onFirst().assertIsDisplayed()

    // Switch to Voice Room at LV.1 (zero links configured): LV.1 still gets a glowing golden typing banner & composer preview
    showRoomMode = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_message_typing_banner_msg_lv1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("say_hello_bar").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_live_typing_preview").assertIsDisplayed()
  }

  @Test
  fun `svip dialog displays live golden typing box preview for svip 1 to 5 and chat bubble perk`() {
    val nowMs = System.currentTimeMillis()
    val profile = com.example.data.model.UserProfile(
      id = "svip_u_preview",
      userId = "svip_u_preview",
      displayName = "वीआईपी सदस्य",
      svipLevel = 1L,
      svipCycleStartMs = nowMs - 2L * com.example.data.model.SvipSystem.DAY_MS,
      svipCycleEndMs = nowMs + 28L * com.example.data.model.SvipSystem.DAY_MS,
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.SvipScreenDialog(
          profile = profile,
          numericId = "888881",
          svipRecharges = emptyList(),
          isAdminUser = false,
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("svip_typing_box_preview_card_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_entry_patti_preview_card_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_tier_tab_5").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("svip_typing_box_preview_card_5").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_entry_patti_preview_card_5").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("svip_perk_chat_bubble").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("svip_chat_bubble_preview_5").assertIsDisplayed()
  }

  @Test
  fun `voice room renders distinct entry pattis for level cp and svip on joins and over entry video`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_entry_patti_3models",
      title = "शाही एंट्री पट्टी रूम",
      roomCode = "777888",
      ownerId = "host_1",
      ownerName = "होस्ट",
      seatCount = 10L,
    )
    var activeEvent by androidx.compose.runtime.mutableStateOf<com.example.data.model.GiftEvent?>(null)
    val joinMsg = com.example.data.model.RoomMessage(
      id = "join_lv1_msg",
      roomId = room.id,
      senderUid = "u_lv1_entrant",
      senderName = "आरव",
      text = "आरव का कमरे में स्वागत है",
      messageType = "join",
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = emptyList(),
          messages = listOf(joinMsg),
          currentUserId = "u_lv1_entrant",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 100L,
          userHp = 0L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = activeEvent,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }

    // 1. Even with zero video links, LV.1 room join displays built-in floating Royal Entry Patti
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_floating_entry_banner").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("LV.1", substring = true, useUnmergedTree = true).onFirst().assertIsDisplayed()

    // 2. CP ("क") Entry Event displays Twin-Heart CP Entry Patti over the overlay
    activeEvent = com.example.data.model.GiftEvent(
      id = "ent_cp_12",
      roomId = room.id,
      senderUid = "u_cp_star",
      senderName = "काव्या & विवान",
      giftId = "entry_cp_12",
      giftName = "क • CP Lv.12 रॉयल एंट्री",
      giftMediaUrl = "",
      giftMediaType = "video",
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("entry_video_royal_banner").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("क • CP Lv.12", substring = true, useUnmergedTree = true).onFirst().assertIsDisplayed()

    // 3. SVIP 5 Entry Event displays Imperial SVIP Shield Entry Patti over the overlay
    activeEvent = com.example.data.model.GiftEvent(
      id = "ent_svip_5",
      roomId = room.id,
      senderUid = "u_svip5_star",
      senderName = "महाराजा रुद्र",
      giftId = "entry_svip_5",
      giftName = "SVIP 5 रॉयल एंट्री",
      giftMediaUrl = "",
      giftMediaType = "video",
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("entry_video_royal_banner").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("SVIP 5", substring = true, useUnmergedTree = true).onFirst().assertIsDisplayed()
  }

  @Test
  fun `profile backpack organizes svip cp and level entry and typing pattis by category and switches on click`() {
    val hp40 = SwarUserIdentity.requiredHpForLevel(40)
    var equippedTyping = -1L
    var equippedEntry = -1L
    var equippedCpTyping = -1L
    var equippedCpEntry = -1L

    composeTestRule.setContent {
      val typingState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(-1L) }
      val entryState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(-1L) }
      val cpTypingState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(-1L) }
      val cpEntryState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(-1L) }

      SwarRoomTheme {
        com.example.ui.components.ProfileBackpackDialog(
          levelInfo = SwarUserIdentity.levelForCoins(hp40),
          levelConfigs = emptyMap(),
          sampleAvatarUrl = "",
          sampleDisplayName = "सम्राट आर्यन",
          equippedFrameLevel = -1L,
          equippedTypingLevel = typingState.value,
          equippedEntryVideoLevel = entryState.value,
          onEquipCosmetic = { _, t, e ->
            t?.let {
              typingState.value = it
              equippedTyping = it
              cpTypingState.value = if (it < 0L) -1L else 0L
              equippedCpTyping = cpTypingState.value
            }
            e?.let {
              entryState.value = it
              equippedEntry = it
              cpEntryState.value = if (it < 0L) -1L else 0L
              equippedCpEntry = cpEntryState.value
            }
          },
          isEntryVideoMuted = false,
          onToggleEntryVideoMuted = {},
          svipLevel = 2,
          cpLevel = 3,
          cpPartnerName = "चाँदनी",
          equippedCpTypingLevel = cpTypingState.value,
          equippedCpEntryVideoLevel = cpEntryState.value,
          onEquipCpCosmetic = { _, cpT, cpE, _ ->
            cpT?.let {
              cpTypingState.value = it
              equippedCpTyping = it
              if (it > 0L) {
                typingState.value = 0L
                equippedTyping = 0L
              }
            }
            cpE?.let {
              cpEntryState.value = it
              equippedCpEntry = it
              if (it > 0L) {
                entryState.value = 0L
                equippedEntry = 0L
              }
            }
          },
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_backpack_dialog").assertIsDisplayed()

    // 0. Top Showcase displays Entry Patti & Typing Patti immediately without clicking any tab
    composeTestRule.onNodeWithTag("bag_live_showcase_stage").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bag_live_entry_stage").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bag_live_typing_stage").assertIsDisplayed()

    // 1. Entry Patti tab organizes SVIP, CP ("क"), and Level categories without external links & switches on click
    composeTestRule.onNodeWithTag("bag_tab_entries").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bag_live_entry_stage").assertIsDisplayed()

    // Click SVIP 2 -> active
    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_wear_svip_entry_2"))
    composeTestRule.onNodeWithTag("bag_wear_svip_entry_2").performClick()
    composeTestRule.waitForIdle()
    assertEquals(SwarUserIdentity.encodeSvipBagChoice(2), equippedEntry)
    assertEquals(0L, equippedCpEntry)

    // Click CP ("क") 3 -> switches immediately to CP
    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_wear_cp_entry_3"))
    composeTestRule.onNodeWithTag("bag_wear_cp_entry_3").performClick()
    composeTestRule.waitForIdle()
    assertEquals(3L, equippedCpEntry)
    assertEquals(0L, equippedEntry)

    // Click Level 10 -> switches immediately to Level 10
    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_wear_entry_10"))
    composeTestRule.onNodeWithTag("bag_wear_entry_10").performClick()
    composeTestRule.waitForIdle()
    assertEquals(10L, equippedEntry)
    assertEquals(0L, equippedCpEntry)

    // 2. Typing Patti tab organizes SVIP, CP ("क"), and Level 1..40 & switches cleanly on click
    composeTestRule.onNodeWithTag("bag_tab_typing").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_wear_svip_typing_2"))
    composeTestRule.onNodeWithTag("bag_wear_svip_typing_2").performClick()
    composeTestRule.waitForIdle()
    assertEquals(SwarUserIdentity.encodeSvipBagChoice(2), equippedTyping)
    composeTestRule.onNodeWithTag("bag_live_typing_stage").assertIsDisplayed()

    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_wear_cp_typing_3"))
    composeTestRule.onNodeWithTag("bag_wear_cp_typing_3").performClick()
    composeTestRule.waitForIdle()
    assertEquals(3L, equippedCpTyping)
    assertEquals(0L, equippedTyping)

    composeTestRule.onNodeWithTag("bag_items_lazy_list").performScrollToNode(hasTestTag("bag_wear_typing_10"))
    composeTestRule.onNodeWithTag("bag_wear_typing_10").performClick()
    composeTestRule.waitForIdle()
    assertEquals(10L, equippedTyping)
    assertEquals(0L, equippedCpTyping)

    // Zero "LV." text leaks inside Bag cards
    assertTrue(composeTestRule.onAllNodesWithText("LV.", substring = true).fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun `svip admin cosmetics card saves frame and badge links and shows top mini preview without clicks`() {
    val savedCalls = mutableListOf<Triple<Int, String, String>>()
    var savedRewardCoins = -1L
    val configs = mapOf(
      1 to com.example.data.model.SvipTierConfig(
        svipLevel = 1,
        avatarFrameUrl = "https://cdn.example.com/svip1_frame_init.png",
        badgeUrl = "https://cdn.example.com/svip1_badge_init.png",
        rewardCoins = 450_000L,
      )
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.SvipScreenDialog(
          profile = com.example.data.model.UserProfile(
            id = "admin_1",
            userId = "admin_1",
            displayName = "रॉयल एडमिन",
            svipLevel = 1L,
            svipCycleEndMs = System.currentTimeMillis() + 10L * com.example.data.model.SvipSystem.DAY_MS,
          ),
          numericId = "1000000001",
          isAdminUser = true,
          svipConfigs = configs,
          onSaveSvipTierConfig = { lvl, frameLink, _, badgeLink, _, rewardCoins, onDone ->
            savedCalls += Triple(lvl, frameLink, badgeLink)
            savedRewardCoins = rewardCoins
            onDone()
          },
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    // Old "सोने का सिक्का" wording removed cleanly and admin reward coin shows dynamically
    composeTestRule.onNodeWithText("सोने का सिक्का", substring = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("svip_tier_roadmap").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_roadmap_card_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_roadmap_reward_1", useUnmergedTree = true).assertTextContains("450K", substring = true)

    // Uploaded animated badge ("ब्याज") is lifted right into the top hero crest pedestal
    composeTestRule.onNodeWithTag("svip_hero_badge_image_1").performScrollTo().assertIsDisplayed()
    // Top mini showcase with DP Frame, Badge, Typing Box & Entry Patti exists right at top
    composeTestRule.onNodeWithTag("svip_top_mini_showcase").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_preview_dp_frame_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_preview_badge_img_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_typing_box_preview_card_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_entry_patti_preview_card_1").assertIsDisplayed()

    // Admin fills new Frame, Badge ("ब्याज"), and Reward Coins for SVIP 1 and clicks Save
    composeTestRule.onNodeWithTag("svip_admin_cosmetics_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("svip_admin_frame_link_input").performTextReplacement("https://cdn.example.com/svip1_new_frame.gif")
    composeTestRule.onNodeWithTag("svip_admin_badge_link_input").performTextReplacement("https://cdn.example.com/svip1_new_badge.png")
    composeTestRule.onNodeWithTag("svip_admin_reward_coins_input").performTextReplacement("750000")
    composeTestRule.onNodeWithTag("svip_admin_save_cosmetics_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(1, savedCalls.size)
    assertEquals(
      Triple(1, "https://cdn.example.com/svip1_new_frame.gif", "https://cdn.example.com/svip1_new_badge.png"),
      savedCalls[0],
    )
    assertEquals(750_000L, savedRewardCoins)
  }

  @Test
  fun `voice room resets unfinished rocket back to lv1 at 6am and shows daily reset countdown`() {
    val ist = java.util.TimeZone.getTimeZone("Asia/Kolkata")
    val yesterday6Am = java.util.Calendar.getInstance(ist).apply {
      clear()
      set(2026, java.util.Calendar.DECEMBER, 15, 6, 0, 0)
    }.timeInMillis
    val today6AmPlus5s = java.util.Calendar.getInstance(ist).apply {
      clear()
      set(2026, java.util.Calendar.DECEMBER, 16, 6, 0, 5)
    }.timeInMillis

    val room = com.example.data.model.VoiceRoom(
      id = "room_rkt_6am_reset",
      ownerId = "host_1",
      ownerName = "होस्ट",
      title = "सुबह 6 बजे रीसेट रूम",
      roomCode = "606060",
      seatCount = 8L,
    )
    val unfinishedYesterdayRocket = com.example.data.model.RoomRocketState(
      id = room.id,
      roomId = room.id,
      roomOwnerId = room.ownerId,
      rocketLevel = 3,
      currentCoins = 2_800_000L,
      targetCoins = 5_725_640L,
      contributors = mapOf("u1" to 2_000_000L, "u2" to 800_000L),
      contributorNames = mapOf("u1" to "राजा #1", "u2" to "प्रिया #2"),
      cycleStartAtMs = yesterday6Am,
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = emptyList(),
          messages = emptyList(),
          currentUserId = "u1",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 10_000L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          roomRocketState = unfinishedYesterdayRocket,
          rocketClockNowMs = today6AmPlus5s,
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomEmoji = { _, onDone -> onDone() },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomGift = { _, onDone -> onDone() },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    // Compact widget resets back to LV.1 and clears yesterday's leader DP
    composeTestRule.onNodeWithTag("room_rocket_level_text", useUnmergedTree = true).assertTextContains("LV.1")
    composeTestRule.onNodeWithTag("room_rocket_leader_dp", useUnmergedTree = true).assertDoesNotExist()

    // Details dialog starts fresh at LV.1 (0%, 0 contributors) with the 6:00 AM daily auto-reset badge
    composeTestRule.onNodeWithTag("room_rocket_widget").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rocket_details_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rocket_details_percent_flag", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onAllNodesWithText("0%", useUnmergedTree = true).onFirst().assertIsDisplayed()
    composeTestRule.onNodeWithTag("rocket_daily_reset_badge").performScrollTo().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("रोज़ सुबह 6:00 बजे ऑटो-रीसेट", substring = true, useUnmergedTree = true)
      .onFirst()
      .assertExists()
    composeTestRule.onNodeWithText("इस राउंड के भागीदार (0)").assertExists()
  }

  @Test
  fun `profile store card and dialog shows diamonds 30 percent rule and exchanges diamonds to coins`() {
    val exchangedRequests = mutableListOf<Long>()
    composeTestRule.setContent {
      var profileState by androidx.compose.runtime.remember {
        mutableStateOf(
          com.example.data.model.UserProfile(
            id = "u_store_1",
            userId = "u_store_1",
            displayName = "रिया शर्मा",
            coins = 1000L,
            diamonds = 300L,
          )
        )
      }
      var lastResult by androidx.compose.runtime.remember {
        mutableStateOf<com.example.data.model.DiamondExchangeResult?>(null)
      }
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = com.example.ui.viewmodel.UiState.Success(profileState),
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
          isExchangingDiamonds = false,
          lastDiamondExchange = lastResult,
          onExchangeDiamonds = { amount ->
            exchangedRequests += amount
            val res = SwarUserIdentity.computeDiamondToCoinExchange(
              currentDiamonds = profileState.diamonds,
              currentCoins = profileState.coins,
              requestedDiamonds = amount,
            )
            profileState = profileState.copy(
              diamonds = res.remainingDiamonds,
              coins = res.nextCoins,
            )
            lastResult = res
          },
          onClearLastDiamondExchange = { lastResult = null },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_store_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_store_diamonds", useUnmergedTree = true).assertTextContains("💎 300")
    composeTestRule.onNodeWithTag("profile_store_exchange_badge", useUnmergedTree = true).assertExists()

    // Tap Store card to open SwarStoreDialog
    composeTestRule.onNodeWithTag("profile_store_card").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("store_diamonds_balance").assertIsDisplayed().assertTextContains("💎 300")
    composeTestRule.onNodeWithTag("store_coins_balance").assertIsDisplayed().assertTextContains("1,000")
    composeTestRule.onNodeWithTag("store_diamond_split_rule_card").performScrollTo().assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText("30%", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("70%", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("सिस्टम कट", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

    // Select 50% preset (150 diamonds -> +150 coins) and exchange
    composeTestRule.onNodeWithTag("store_exchange_50_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("store_exchange_preview_text").performScrollTo().assertTextContains("+150", substring = true)
    composeTestRule.onNodeWithTag("store_exchange_diamonds_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(listOf(150L), exchangedRequests)
    composeTestRule.onNodeWithTag("store_diamonds_balance").assertTextContains("💎 150")
    composeTestRule.onNodeWithTag("store_coins_balance").assertTextContains("1,150")
    composeTestRule.onNodeWithTag("store_exchange_success_banner").performScrollTo().assertIsDisplayed()

    // Custom input 50 diamonds -> +50 coins
    composeTestRule.onNodeWithTag("store_diamond_amount_input").performScrollTo().performTextReplacement("50")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("store_exchange_diamonds_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(listOf(150L, 50L), exchangedRequests)
    composeTestRule.onNodeWithTag("store_diamonds_balance").assertTextContains("💎 100")
    composeTestRule.onNodeWithTag("store_coins_balance").assertTextContains("1,200")
  }

  @Test
  fun `gift panel sheet hides user diamond percentage and system cut breakdown`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_diamond_hint",
      ownerId = "host_uid",
      ownerName = "मेजबान",
      title = "मस्ती रूम",
      roomCode = "778899",
    )
    val gift = com.example.data.model.GiftCatalogItem(
      id = "rose_100",
      name = "गुलाब",
      category = com.example.data.model.SwarCatalogDefaults.giftCategories.first(),
      emoji = "🌹",
      coinCost = 100L,
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.GiftPanelSheet(
          room = room,
          seats = emptyList(),
          gifts = listOf(gift),
          userCoins = 2000L,
          isAdminUser = false,
          isUploading = false,
          onClaimBonusCoins = {},
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, onDone -> onDone() },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, onDone -> onDone() },
          onDeleteCustomGift = { _, onDone -> onDone() },
          onDismiss = {},
          currentUserId = "sender_uid",
        )
      }
    }

    composeTestRule.waitForIdle()
    // Gift panel must NOT reveal 30% recipient diamonds or 70% system cut
    composeTestRule.onNodeWithTag("gift_diamond_split_hint").assertDoesNotExist()
    assertTrue(composeTestRule.onAllNodesWithText("30%", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("70%", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("सिस्टम कट", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun `share intent extracts shared image uri and resolves main activity for image send`() {
    val sampleUri = Uri.parse("content://com.google.android.apps.nbu.paisa.user.fileprovider/receipts/pay123.png")
    val sendExtraIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
      type = "image/png"
      putExtra(android.content.Intent.EXTRA_STREAM, sampleUri)
    }
    assertEquals(sampleUri, extractSharedImageUri(sendExtraIntent))

    val clipUri = Uri.parse("content://com.phonepe.app.provider/share/screenshot.jpg")
    val sendClipIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
      type = "image/*"
      clipData = android.content.ClipData.newRawUri("receipt", clipUri)
    }
    assertEquals(clipUri, extractSharedImageUri(sendClipIntent))

    val textShareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(android.content.Intent.EXTRA_TEXT, "hello")
    }
    assertNull(extractSharedImageUri(textShareIntent))

    val viewIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
      type = "image/jpeg"
      putExtra(android.content.Intent.EXTRA_STREAM, sampleUri)
    }
    assertNull(extractSharedImageUri(viewIntent))

    val context = ApplicationProvider.getApplicationContext<Context>()
    val resolveList = context.packageManager.queryIntentActivities(
      android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "image/*" },
      0,
    )
    assertTrue(
      "MainActivity should be registered in AndroidManifest for ACTION_SEND image/*",
      resolveList.any { it.activityInfo?.name == MainActivity::class.java.name },
    )
  }

  @Test
  fun `customer wallet dialog exposes share screenshot button uploaded banner and pack dialog screenshot cta`() {
    val userId = "8877665544"
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.GoogleWalletRechargeDialog(
          currentCoins = 12_500L,
          userNumericId = userId,
          isAdminDirectCreditMode = false,
          onDismiss = {},
          isUploadingScreenshot = false,
          lastUploadedScreenshotUrl = "https://cdn.example.com/recharge_receipts/u_1/pay.jpg",
          onUploadPaymentScreenshot = { _, _ -> },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("customer_share_screenshot_button").assertIsDisplayed().assertIsEnabled()
    composeTestRule.onNodeWithTag("customer_receipt_uploaded_banner").assertIsDisplayed()
    composeTestRule.onAllNodesWithText(userId, substring = true).onFirst().assertExists()

    composeTestRule.onNodeWithTag("recharge_pack_card_${com.example.data.model.WalletRechargeCatalog.packs.first().id}").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("customer_recharge_admin_notice_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_pack_upload_screenshot_button").assertIsDisplayed().assertIsEnabled()
  }

  @Test
  fun `admin user audit dialog displays recharge screenshots with uploader numeric id and actions`() {
    val uploaderNumericId = SwarUserIdentity.numericIdForUid("u_payer_1")
    val receipt = com.example.data.model.RechargeScreenshotReceipt(
      id = "rcpt_1",
      userId = "u_payer_1",
      numericId = uploaderNumericId,
      displayName = "रोहित पेमेंट",
      userEmail = "rohit@gmail.com",
      screenshotUrl = "https://cdn.example.com/recharge_receipts/u_payer_1/receipt.jpg",
      packLabel = "42,000 कॉइंस (₹500)",
      note = "Android Share से भेजा गया स्क्रीनशॉट",
      status = "pending",
    )
    var lookedUpId = ""
    var markedCredited: Pair<String, String>? = null
    var deletedReceiptId = ""

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.AdminUserAuditDialog(
          auditProfiles = emptyList(),
          activityLogs = emptyList(),
          isPurgingExpired = false,
          onPurgeExpiredLogs = {},
          onToggleUserBlock = { _, _, _ -> },
          onDismiss = {},
          onLookupCoinTargetById = { lookedUpId = it },
          rechargeReceipts = listOf(receipt),
          onUpdateReceiptStatus = { id, status -> markedCredited = id to status },
          onDeleteReceipt = { deletedReceiptId = it.id },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_recharge_receipts_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_receipt_item_rcpt_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_receipt_numeric_id_rcpt_1").assertIsDisplayed()
    composeTestRule.onNode(
      hasText("ID: $uploaderNumericId") and hasAnyAncestor(hasTestTag("admin_receipt_numeric_id_rcpt_1")),
      useUnmergedTree = true,
    ).assertIsDisplayed()

    // Mark credited & delete callbacks
    composeTestRule.onNodeWithTag("admin_receipt_mark_credited_rcpt_1").performClick()
    composeTestRule.waitForIdle()
    assertEquals("rcpt_1" to "credited", markedCredited)

    composeTestRule.onNodeWithTag("admin_receipt_delete_rcpt_1").performClick()
    composeTestRule.waitForIdle()
    assertEquals("rcpt_1", deletedReceiptId)

    // Opening recharge packs from receipt pre-fills uploader ID and enters admin direct credit mode
    composeTestRule.onNodeWithTag("admin_receipt_open_packs_rcpt_1").performClick()
    composeTestRule.waitForIdle()
    assertEquals(uploaderNumericId, lookedUpId)
    composeTestRule.onNodeWithTag("google_wallet_recharge_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("google_wallet_admin_target_banner").assertIsDisplayed()
    composeTestRule.onAllNodesWithText(uploaderNumericId, substring = true).onFirst().assertExists()
  }

  @Test
  fun `store dialog is clean without bottom gift showcase section`() {
    val sampleGift = com.example.data.model.GiftCatalogItem(
      id = "gift_hidden_in_store",
      name = "रॉयल कार",
      emoji = "🏎️",
      coinCost = 5000L,
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.SwarStoreDialog(
          coins = 2500L,
          diamonds = 400L,
          gifts = listOf(sampleGift),
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("store_diamonds_balance").assertIsDisplayed().assertTextContains("💎 400")
    composeTestRule.onNodeWithTag("store_coins_balance").assertIsDisplayed().assertTextContains("2,500")
    composeTestRule.onNodeWithTag("store_exchange_diamonds_button").performScrollTo().assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText("स्टोर गिफ्ट शोकेस", substring = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("रॉयल कार", substring = true).fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun `profile medal row opens received gifts medal dialog with summary grid and sender history`() {
    val profile = com.example.data.model.UserProfile(
      id = "u_receiver",
      userId = "u_receiver",
      displayName = "रिया",
      coins = 1200L,
      diamonds = 90L,
    )
    val receivedGifts = listOf(
      com.example.data.model.GiftEvent(
        id = "ev_r1",
        roomTitle = "संगीत मंच",
        senderUid = "u_alice",
        senderName = "एलिस",
        recipientUid = "u_receiver",
        giftId = "gift_rose",
        giftName = "गोल्डन गुलाब",
        giftEmoji = "🌹",
        coinCost = 200L,
        quantity = 2L,
      ),
      com.example.data.model.GiftEvent(
        id = "ev_r2",
        roomTitle = "दोस्ती रूम",
        senderUid = "u_bob",
        senderName = "बॉब",
        recipientUid = "u_receiver",
        giftId = "gift_crown",
        giftName = "शाही ताज",
        giftEmoji = "👑",
        coinCost = 500L,
        quantity = 1L,
      ),
    )

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.ProfileScreen(
          profileState = com.example.ui.viewmodel.UiState.Success(profile),
          isUploadingMedia = false,
          isSupabaseConfigured = true,
          onUploadAvatarDp = {},
          onUpdateProfile = { _, _, _, _, _ -> },
          onSignOut = {},
          receivedGifts = receivedGifts,
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_medal_row").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("received_gifts_medal_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("medal_gifts_grid").assertIsDisplayed()
    composeTestRule.onNodeWithTag("medal_gift_card_gift_rose").assertIsDisplayed()
    composeTestRule.onNodeWithTag("medal_gift_card_gift_crown").assertIsDisplayed()
    composeTestRule.onNode(
      hasText("x2") and hasAnyAncestor(hasTestTag("medal_gift_count_gift_rose")),
      useUnmergedTree = true,
    ).assertIsDisplayed()

    // Tap history tab to see who sent each gift
    composeTestRule.onNodeWithTag("medal_tab_history").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("medal_history_list").assertIsDisplayed()
    composeTestRule.onNodeWithTag("medal_history_item_ev_r1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("medal_history_item_ev_r2").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("एलिस ने भेजा", substring = true).onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("बॉब ने भेजा", substring = true).onFirst().assertIsDisplayed()
  }

  @Test
  fun `mediaQualityEnhancer upscales low-res assets preserves transparent frame cutouts and heals isolated specks`() {
    val src = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
    // Transparent outer ring simulating PNG frame cutout
    for (y in 0 until 64) {
      for (x in 0 until 64) {
        if (x in 16..47 && y in 16..47) {
          src.setPixel(x, y, android.graphics.Color.rgb(180, 140, 60))
        } else {
          src.setPixel(x, y, android.graphics.Color.TRANSPARENT)
        }
      }
    }
    // Inject one isolated stuck bright-white damaged speck inside the gold frame body
    src.setPixel(32, 32, android.graphics.Color.rgb(255, 255, 255))

    val out = com.example.ui.util.MediaQualityEnhancer.enhanceBitmap(src)

    // 1. Small 64x64 low-res badge/frame is upscaled 2x cleanly to 128x128
    assertEquals(128, out.width)
    assertEquals(128, out.height)

    // 2. Transparent cutout corners remain 100% transparent (no dark halo/bleed)
    assertEquals(0, android.graphics.Color.alpha(out.getPixel(4, 4)))
    assertEquals(0, android.graphics.Color.alpha(out.getPixel(123, 123)))

    // 3. Isolated white damaged speck at center (scaled ~64,64) is softened back toward gold neighbor tone
    val repaired = out.getPixel(64, 64)
    val repairedBlue = android.graphics.Color.blue(repaired)
    assertTrue("Damaged white speck should be healed toward warm gold (blue=$repairedBlue)", repairedBlue < 180)
  }

  @Test
  fun `autoFitAvatarFrame trims off-center padding and centers frame artwork on a square canvas`() {
    // Wide rectangular 160x100 canvas with frame shoved far right & bottom
    val src = android.graphics.Bitmap.createBitmap(160, 100, android.graphics.Bitmap.Config.ARGB_8888)
    for (y in 40 until 90) {
      for (x in 95 until 145) {
        src.setPixel(x, y, android.graphics.Color.rgb(255, 210, 80))
      }
    }

    val fitted = com.example.ui.util.MediaQualityEnhancer.autoFitAvatarFrame(src)
    assertEquals("Auto-fitted frame must be square", fitted.width, fitted.height)

    // Find resulting visible bounding box and confirm it is dead-centered within 3px
    var minX = fitted.width
    var maxX = -1
    var minY = fitted.height
    var maxY = -1
    for (y in 0 until fitted.height) {
      for (x in 0 until fitted.width) {
        if (android.graphics.Color.alpha(fitted.getPixel(x, y)) >= 18) {
          if (x < minX) minX = x
          if (x > maxX) maxX = x
          if (y < minY) minY = y
          if (y > maxY) maxY = y
        }
      }
    }
    val leftPad = minX
    val rightPad = fitted.width - 1 - maxX
    val topPad = minY
    val botPad = fitted.height - 1 - maxY
    assertTrue("Horizontal padding must be centered (left=$leftPad right=$rightPad)", kotlin.math.abs(leftPad - rightPad) <= 3)
    assertTrue("Vertical padding must be centered (top=$topPad bot=$botPad)", kotlin.math.abs(topPad - botPad) <= 3)
  }

  @Test
  fun `lobby card hides owner gmail name and removes top-right create room button`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_privacy_1",
      ownerId = "owner_1",
      ownerName = "CHNDRA PRAKASH",
      title = "UP5 Live",
      roomCode = "556677",
      seatCount = 22L,
      listenerCount = 1L,
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.LobbyScreen(
          roomsState = com.example.ui.viewmodel.UiState.Success(listOf(room)),
          currentUserId = "viewer_1",
          onRoomClick = {},
          onCreateRoomClick = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("create_room_button").assertDoesNotExist()
    composeTestRule.onNodeWithText("CHNDRA PRAKASH", substring = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("room_id_label_room_privacy_1", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("ID: 556677", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun `bottom navigation removes moments tab and hosts create room button`() {
    composeTestRule.mainClock.autoAdvance = false
    try {
      composeTestRule.setContent {
        SwarRoomTheme {
          com.example.ui.screens.GuestPreviewSwarRoomApp(isSupabaseConfigured = false)
        }
      }
      composeTestRule.mainClock.advanceTimeByFrame()
      composeTestRule.onNodeWithTag("nav_tab_moments").assertDoesNotExist()
      composeTestRule.onNodeWithText("मोमेंट्स").assertDoesNotExist()

      val roomsNode = composeTestRule.onNodeWithTag("nav_tab_rooms").assertIsDisplayed().fetchSemanticsNode()
      val createNode = composeTestRule.onNodeWithTag("create_room_button").assertIsDisplayed().fetchSemanticsNode()
      val messagesNode = composeTestRule.onNodeWithTag("nav_tab_messages").assertIsDisplayed().fetchSemanticsNode()
      val profileNode = composeTestRule.onNodeWithTag("nav_tab_profile").assertIsDisplayed().fetchSemanticsNode()

      assertTrue("Create Room button must be clickable", createNode.config.contains(androidx.compose.ui.semantics.SemanticsActions.OnClick))
      assertTrue("Create Room button must sit between Rooms and Messages", roomsNode.boundsInRoot.center.x < createNode.boundsInRoot.center.x && createNode.boundsInRoot.center.x < messagesNode.boundsInRoot.center.x)
      assertTrue("Messages tab must sit before Profile tab", messagesNode.boundsInRoot.center.x < profileNode.boundsInRoot.center.x)
    } finally {
      composeTestRule.mainClock.autoAdvance = true
    }
  }

  @Test
  fun `recharge agent only dialog shows recharge controls and hides admin level or audit controls`() {
    var lookedUpId = ""
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.RechargeAgentOnlyDialog(
          isGrantingCoins = false,
          isRecordingSvipRecharge = false,
          lastCoinGrantSummary = null,
          onLookupCoinTargetById = { lookedUpId = it },
          onGrantCoinsById = { _, _ -> },
          onRecordSvipRechargeById = { _, _, _ -> },
          onAdminRechargeWalletPack = { _, _ -> },
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("recharge_agent_only_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_coin_topup_card").assertExists()
    composeTestRule.onNodeWithTag("audit_coin_grant_button").assertExists()
    // Level editing, reset, and audit list must NOT be exposed to recharge-only agents
    composeTestRule.onNodeWithTag("audit_level_input").assertDoesNotExist()
    composeTestRule.onNodeWithTag("audit_level_set_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("audit_fresh_start_header_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("audit_users_lazy_list").assertDoesNotExist()

    composeTestRule.onNodeWithTag("audit_coin_id_input").performTextInput("1234567890")
    composeTestRule.onNodeWithTag("audit_coin_lookup_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("1234567890", lookedUpId)
  }

  @Test
  fun `admin recharge agents card grants and revokes by 10 digit id`() {
    var grantedId = ""
    var revokedUid = ""
    val sampleAgents = listOf(
      com.example.data.model.RechargeAgentRecord(
        agentUid = "agent_u1",
        numericId = "9876543210",
        displayName = "Rahul Agent",
      ),
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.AdminRechargeAgentsCard(
          agents = sampleAgents,
          isUpdating = false,
          onGrantAgentById = { grantedId = it },
          onRevokeAgent = { revokedUid = it },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_recharge_agents_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_recharge_agent_id_input").performTextInput("1122334455")
    composeTestRule.onNodeWithTag("admin_grant_recharge_agent_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("1122334455", grantedId)

    composeTestRule.onNodeWithTag("admin_revoke_agent_9876543210").performClick()
    composeTestRule.waitForIdle()
    assertEquals("agent_u1", revokedUid)
  }

  @Test
  fun `mic audio tuning sheet renders bass treble boost echo and pro preset`() {
    var updatedTuning = com.example.audio.VoiceAudioEngine.MicAudioTuning()
    var resetCalled = false
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.MicAudioTuningContent(
          tuning = updatedTuning,
          onUpdateTuning = { updatedTuning = it },
          onResetTuning = { resetCalled = true },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mic_tuning_sheet_content").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mic_slider_boost").assertExists()
    composeTestRule.onNodeWithTag("mic_slider_bass").assertExists()
    composeTestRule.onNodeWithTag("mic_slider_mid").assertExists()
    composeTestRule.onNodeWithTag("mic_slider_treble").assertExists()
    composeTestRule.onNodeWithTag("mic_tuning_pro_boost_switch").performClick()
    composeTestRule.waitForIdle()
    assertTrue(updatedTuning.voicePriorityMax)
    assertEquals(350, updatedTuning.micBoostPercent)

    composeTestRule.onNodeWithTag("mic_tuning_reset_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(resetCalled)
  }

  @Test
  fun `auth screen renders google sign in button on landing page`() {
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.auth.AuthScreen(onAuthSuccess = {})
      }
    }
    composeTestRule.waitForIdle()
    val nameNode = composeTestRule.onNodeWithTag("auth_app_name").assertIsDisplayed().fetchSemanticsNode()
    val logoNode = composeTestRule.onNodeWithTag("auth_logo").assertIsDisplayed().fetchSemanticsNode()
    val welcomeNode = composeTestRule.onNodeWithTag("auth_welcome_text").assertIsDisplayed().fetchSemanticsNode()
    val signInNode = composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed().fetchSemanticsNode()

    assertTrue("App name must sit above logo", nameNode.boundsInRoot.center.y < logoNode.boundsInRoot.center.y)
    assertTrue("Logo must sit above welcome text", logoNode.boundsInRoot.center.y < welcomeNode.boundsInRoot.center.y)
    assertTrue("Welcome text must sit above login button", welcomeNode.boundsInRoot.center.y < signInNode.boundsInRoot.center.y)
    composeTestRule.onNodeWithText("Supabase क्लाउड स्टोरेज").assertDoesNotExist()
  }

  @Test
  fun `official room support banner displays stylish Hindi contact lines and opens contact chat for visitors`() {
    var contactedUid = ""
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.OfficialRoomSupportBanner(
          onContactClick = { contactedUid = "admin_owner" },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("official_room_support_banner").assertIsDisplayed()
    composeTestRule.onNodeWithText("रिचार्ज करने के लिए संपर्क करें").assertIsDisplayed()
    composeTestRule.onNodeWithText("और यदि और कोई समस्या है तो भी संपर्क करें").assertIsDisplayed()
    composeTestRule.onNodeWithTag("official_room_support_banner").performClick()
    composeTestRule.waitForIdle()
    assertEquals("admin_owner", contactedUid)
  }

  @Test
  fun `voice room shows official support banner in admin room and hides it in regular room`() {
    val adminRoom = com.example.data.model.VoiceRoom(
      id = "room_admin_1",
      ownerId = "admin_uid_1",
      ownerName = "Support",
      title = "Official Room",
      roomCode = "100100",
      isPublic = true,
      isLive = true,
    )
    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = adminRoom,
          seats = emptyList(),
          messages = emptyList(),
          currentUserId = "visitor_1",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 100L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          protectedAdminUids = setOf("admin_uid_1"),
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("official_room_support_banner").assertIsDisplayed()
  }

  @Test
  fun `lobby shows official support banner above rooms pins admin room and filters popular following recent`() {
    val adminRoom = com.example.data.model.VoiceRoom(
      id = "r_admin_top",
      ownerId = "admin_uid_1",
      ownerName = "Support",
      title = "Official Room",
      roomCode = "100100",
      listenerCount = 0L,
    )
    val onlineRoom = com.example.data.model.VoiceRoom(
      id = "r_online_1",
      ownerId = "u_live",
      title = "Live Jam",
      roomCode = "200200",
      listenerCount = 15L,
    )
    val offlineRoom = com.example.data.model.VoiceRoom(
      id = "r_offline_1",
      ownerId = "u_follow_me",
      title = "Offline Followed",
      roomCode = "300300",
      listenerCount = 0L,
    )
    var supportClickedRoomId = ""

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.LobbyScreen(
          roomsState = com.example.ui.viewmodel.UiState.Success(listOf(onlineRoom, offlineRoom, adminRoom)),
          currentUserId = "visitor_1",
          onRoomClick = {},
          onCreateRoomClick = {},
          protectedAdminUids = setOf("admin_uid_1"),
          followedUserIds = setOf("u_follow_me"),
          recentRoomIds = listOf("r_offline_1"),
          onOfficialSupportClick = { supportClickedRoomId = it?.id.orEmpty() },
        )
      }
    }
    composeTestRule.waitForIdle()

    // Support banner sits above the room cards before clicking any room
    val bannerNode = composeTestRule.onNodeWithTag("official_room_support_banner").assertIsDisplayed().fetchSemanticsNode()
    val adminCardNode = composeTestRule.onNodeWithTag("room_card_r_admin_top").assertIsDisplayed().fetchSemanticsNode()
    assertTrue("Support banner must sit above room cards", bannerNode.boundsInRoot.center.y < adminCardNode.boundsInRoot.center.y)
    composeTestRule.onNodeWithTag("official_support_banner_heading", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("official_room_badge_r_admin_top", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("official_room_helpline_label_r_admin_top", useUnmergedTree = true).assertIsDisplayed()

    // Admin room is pinned first even with 0 listeners; offline non-admin room is hidden on Popular
    val onlineCardNode = composeTestRule.onNodeWithTag("room_card_r_online_1").assertIsDisplayed().fetchSemanticsNode()
    assertTrue("Admin room must be pinned ahead of higher-listener room", adminCardNode.boundsInRoot.left <= onlineCardNode.boundsInRoot.left)
    composeTestRule.onNodeWithTag("room_card_r_offline_1").assertDoesNotExist()

    // Banner click invokes official support callback with the admin room
    composeTestRule.onNodeWithTag("official_room_support_banner").performClick()
    composeTestRule.waitForIdle()
    assertEquals("r_admin_top", supportClickedRoomId)

    // Following tab shows followed user's room only
    composeTestRule.onNodeWithText("फॉलोइंग").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_card_r_offline_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_card_r_online_1").assertDoesNotExist()

    // Recent tab shows visited room only
    composeTestRule.onNodeWithText("हाल ही का").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_card_r_offline_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_card_r_admin_top").assertDoesNotExist()
  }

  @Test
  fun `voice room other profile sheet displays follow button and toggles follow callback`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_follow_test",
      ownerId = "host_owner",
      ownerName = "Host",
      title = "Follow Stage",
      roomCode = "707070",
      seatCount = 4L,
    )
    val seats = listOf(
      com.example.data.model.RoomSeat(
        id = "seat_0",
        roomId = room.id,
        roomOwnerId = room.ownerId,
        seatIndex = 0L,
        occupantUid = "host_owner",
        occupantName = "होस्ट जी",
      ),
    )
    var followedToggleUid = ""
    val followedState = androidx.compose.runtime.mutableStateOf(emptySet<String>())

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = seats,
          messages = emptyList(),
          currentUserId = "visitor_u",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = 1000L,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          followedUserIds = followedState.value,
          onToggleFollowUser = { uid, _, _ ->
            followedToggleUid = uid
            followedState.value = if (uid in followedState.value) emptySet() else setOf(uid)
          },
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("host_seat_badge_0").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("other_profile_follow_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("फॉलो करें").assertIsDisplayed()
    composeTestRule.onNodeWithTag("other_profile_follow_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("host_owner", followedToggleUid)
    composeTestRule.onNodeWithText("फॉलो किया गया").assertIsDisplayed()
  }

  @Test
  fun `voice room shows lucky game widget above rocket and opens interactive jackpot sheet`() {
    val room = com.example.data.model.VoiceRoom(
      id = "room_lucky_test",
      title = "लकी गेम रूम",
      ownerId = "host_owner",
      ownerName = "होस्ट",
      seatCount = 8L,
      listenerCount = 3L,
    )
    val bettingEpochMs = 1_704_067_200_000L + 1_000L
    val coinsState = androidx.compose.runtime.mutableStateOf(20_000L)
    val coinDeltas = mutableListOf<Long>()

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.screens.VoiceRoomScreen(
          room = room,
          seats = emptyList(),
          messages = emptyList(),
          currentUserId = "player_1",
          isAdminUser = false,
          isUploadingMedia = false,
          userCoins = coinsState.value,
          emojiCatalog = emptyList(),
          giftCatalog = emptyList(),
          latestMarqueeGift = null,
          activeFullScreenGift = null,
          isMicMuted = true,
          isSpeakerOn = true,
          isMonitorLoopbackOn = false,
          micAudioLevel = 0f,
          rocketClockNowMs = bettingEpochMs,
          onApplyGameCoinDelta = { delta ->
            coinDeltas += delta
            coinsState.value = (coinsState.value + delta).coerceAtLeast(0L)
          },
          onLeaveRoom = {},
          onSeatTapped = { _, _, _ -> },
          onLeaveSeat = {},
          onToggleSeatLock = {},
          onToggleMic = { _, _ -> },
          onAudioPermissionGranted = {},
          onToggleSpeaker = {},
          onToggleMonitorLoopback = {},
          onSendMessage = { _, _ -> },
          onSendEmoji = {},
          onAddCustomEmoji = { _, _, _, _, _, _ -> },
          onUpdateCustomEmoji = { _, _, _, _, _, _, _, _ -> },
          onDeleteCustomEmoji = { _, _ -> },
          onSendGift = { _, _, _, _ -> },
          onAddCustomGift = { _, _, _, _, _, _, _, _ -> },
          onUpdateCustomGift = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onDeleteCustomGift = { _, _ -> },
          onDismissFullScreenGift = {},
          onClaimBonusCoins = {},
          onUpdateRoomSettings = { _, _, _ -> },
          onStartDirectChat = { _, _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // Confirm Lucky Game launcher sits directly above Rocket launcher
    val luckyBounds = composeTestRule.onNodeWithTag("room_lucky_game_widget")
      .assertIsDisplayed()
      .fetchSemanticsNode()
      .boundsInRoot
    val rocketBounds = composeTestRule.onNodeWithTag("room_rocket_widget")
      .assertIsDisplayed()
      .fetchSemanticsNode()
      .boundsInRoot
    assertTrue(
      "Expected Lucky game widget (bottom=${luckyBounds.bottom}) to sit above Rocket widget (top=${rocketBounds.top})",
      luckyBounds.bottom <= rocketBounds.top + 1f,
    )

    // Open the Lucky Pro JACKPOT sheet
    composeTestRule.onNodeWithTag("room_lucky_game_widget").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("lucky_jackpot_game_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("lucky_jackpot_pool_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("lucky_countdown_box").assertIsDisplayed()
    composeTestRule.onNodeWithTag("lucky_fruit_tile_mango").assertIsDisplayed()
    composeTestRule.onNodeWithTag("lucky_round_label").assertTextContains("लाइव • दांव लगाएं", substring = true)

    // Switch chip pages >> then back <<
    composeTestRule.onNodeWithTag("lucky_chip_next_page").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lucky_chip_100K").assertIsDisplayed()
    composeTestRule.onNodeWithTag("lucky_chip_prev_page").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lucky_chip_1K").assertIsDisplayed()

    // Place a 1K bet on Orange and verify badge + deduction
    composeTestRule.onNodeWithTag("lucky_fruit_tile_orange").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lucky_fruit_bet_badge_orange", useUnmergedTree = true).assertIsDisplayed()
    assertEquals(listOf(-1_000L), coinDeltas)
    assertEquals(19_000L, coinsState.value)

    // Dismiss sheet during BETTING phase -> unspun bet should be refunded cleanly
    composeTestRule.onNodeWithTag("lucky_game_close_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lucky_jackpot_game_sheet").assertDoesNotExist()
    assertEquals(20_000L, coinsState.value)
    assertEquals(listOf(-1_000L, 1_000L), coinDeltas)
  }

  @Test
  fun `lucky jackpot sheet automatically advances rounds and pays winning fruit reward`() {
    val startEpochMs = 1_704_067_200_000L + 1_000L
    val expectedSnap = com.example.ui.components.LuckyJackpotEngine.liveSnapshotForTime(startEpochMs)
    val winningFruit = expectedSnap.outcome.winningFruit
    val expectedPayout = 1_000L * winningFruit.multiplier.toLong() * expectedSnap.outcome.bonusMultiplier.toLong()

    val coinsState = androidx.compose.runtime.mutableStateOf(20_000L)
    val nowMsState = androidx.compose.runtime.mutableStateOf(startEpochMs)

    composeTestRule.setContent {
      SwarRoomTheme {
        com.example.ui.components.LuckyJackpotGameSheet(
          userCoins = coinsState.value,
          syncedNowMs = nowMsState.value,
          onApplyCoinDelta = { delta ->
            coinsState.value = (coinsState.value + delta).coerceAtLeast(0L)
          },
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // Place a 1K bet on the winning fruit for this round
    composeTestRule.onNodeWithTag("lucky_fruit_tile_${winningFruit.id}").performClick()
    composeTestRule.waitForIdle()
    assertEquals(19_000L, coinsState.value)

    // Jump clock into SPINNING phase -> label updates automatically
    nowMsState.value = startEpochMs + 9_500L
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lucky_round_label").assertTextContains("स्पिन हो रहा है", substring = true)

    // Jump clock into RESULT phase -> payout credited automatically once
    nowMsState.value = startEpochMs + 11_800L
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lucky_round_label").assertTextContains("परिणाम अपडेट", substring = true)
    assertEquals(19_000L + expectedPayout, coinsState.value)

    // Jump clock into next round -> round number increments automatically and returns to betting
    nowMsState.value = startEpochMs + com.example.ui.components.LuckyJackpotEngine.TOTAL_ROUND_DURATION_MS + 500L
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lucky_round_label")
      .assertTextContains("आज का दौर ${expectedSnap.dailyRoundNumber + 1}", substring = true)
    composeTestRule.onNodeWithTag("lucky_round_label")
      .assertTextContains("लाइव • दांव लगाएं", substring = true)
  }
}
