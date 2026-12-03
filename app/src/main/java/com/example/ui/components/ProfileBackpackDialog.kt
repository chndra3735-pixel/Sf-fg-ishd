package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.LevelTierConfig
import com.example.data.model.LevelTierSpec
import com.example.data.model.SwarUserIdentity
import com.example.data.model.UserLevelInfo
import com.example.ui.theme.SwarCoral
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarGold
import com.example.ui.theme.SwarMint

@Composable
fun ProfileBackpackDialog(
  levelInfo: UserLevelInfo,
  levelConfigs: Map<Int, LevelTierConfig>,
  sampleAvatarUrl: String,
  sampleDisplayName: String,
  equippedFrameLevel: Long,
  equippedTypingLevel: Long,
  equippedEntryVideoLevel: Long,
  onEquipCosmetic: (frameLevel: Long?, typingLevel: Long?, entryVideoLevel: Long?) -> Unit,
  isEntryVideoMuted: Boolean,
  onToggleEntryVideoMuted: () -> Unit,
  onOpenLevelCards: () -> Unit = {},
  awardedRocketFrames: Map<String, String> = emptyMap(),
  equippedRocketFrameLevel: Long = 0L,
  onEquipRocketFrame: (Long) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val unlockedTiers = remember(levelInfo.level) {
    SwarUserIdentity.unlockedTiersForLevel(levelInfo.level)
  }

  // Bag strictly displays ONLY unlocked cosmetics (never locked items and never level numbers/status)
  val unlockedFrameTiers = remember(unlockedTiers, levelConfigs) {
    unlockedTiers.filter { levelConfigs[it.badgeLevel]?.avatarFrameUrl?.isNotBlank() == true }.asReversed()
  }
  val unlockedRocketFrameEntries = remember(awardedRocketFrames) {
    (5 downTo 1).mapNotNull { lvl ->
      val url = awardedRocketFrames[lvl.toString()]?.trim().orEmpty()
      if (url.isNotBlank()) lvl to url else null
    }
  }
  val unlockedEntryTiers = remember(unlockedTiers, levelConfigs) {
    unlockedTiers.filter { levelConfigs[it.badgeLevel]?.entryVideoUrl?.isNotBlank() == true }.asReversed()
  }
  val unlockedTypingTiers = remember(unlockedTiers) {
    unlockedTiers.filter { SwarUserIdentity.isTypingBoxTier(it.badgeLevel) }.asReversed()
  }
  val unlockedBadgeTiers = remember(unlockedTiers, levelConfigs) {
    unlockedTiers.filter { levelConfigs[it.badgeLevel]?.profileBadgeUrl?.isNotBlank() == true }.asReversed()
  }

  val totalUnlockedCount = unlockedFrameTiers.size +
    unlockedRocketFrameEntries.size +
    unlockedEntryTiers.size +
    unlockedTypingTiers.size +
    unlockedBadgeTiers.size

  val activeRocketFrameUrl = remember(awardedRocketFrames, equippedRocketFrameLevel) {
    SwarUserIdentity.resolvedRocketFrameUrl(awardedRocketFrames, equippedRocketFrameLevel)
  }
  val activeFrameUrl = remember(levelInfo.level, levelConfigs, equippedFrameLevel, activeRocketFrameUrl) {
    activeRocketFrameUrl.ifBlank {
      SwarUserIdentity.resolvedFrameUrl(levelInfo.level, levelConfigs, equippedFrameLevel)
    }
  }
  val activeTypingUrl = remember(levelInfo.level, levelConfigs, equippedTypingLevel) {
    SwarUserIdentity.resolvedTypingBannerUrl(levelInfo.level, levelConfigs, equippedTypingLevel)
  }
  val activeEntryMatch = remember(levelInfo.level, levelConfigs, equippedEntryVideoLevel) {
    SwarUserIdentity.resolvedEntryVideo(levelInfo.level, levelConfigs, equippedEntryVideoLevel)
  }

  var selectedBagTab by remember { mutableIntStateOf(0) }
  var previewEntryTierLevel by remember(equippedEntryVideoLevel, activeEntryMatch?.first?.badgeLevel) {
    mutableStateOf(activeEntryMatch?.first?.badgeLevel)
  }
  var showVideoStage by remember(equippedEntryVideoLevel) {
    mutableStateOf(equippedEntryVideoLevel > 0L)
  }

  val liveEntrySource = remember(previewEntryTierLevel, levelConfigs) {
    previewEntryTierLevel?.let { lvl -> levelConfigs[lvl]?.entryVideoUrl?.trim().orEmpty() }.orEmpty()
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = Color(0xFF130F26),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .widthIn(max = 720.dp)
        .fillMaxHeight(0.90f)
        .border(1.3.dp, Color(0xFF3A316B), RoundedCornerShape(24.dp))
        .testTag("profile_backpack_dialog"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // 1. Pinned Clean Header (NO level text inside Bag)
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                  Brush.linearGradient(listOf(Color(0xFF29B6F6), Color(0xFF6C4DFF)))
                ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.Backpack,
                contentDescription = "बैगपैक",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
              )
            }
            Column {
              Text(
                text = "मेरा बैगपैक • $totalUnlockedCount आइटम",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "प्राप्त फ्रेम, एंट्री वीडियो व टाइपिंग पट्टी चुनें या सादा रखें",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFB3ACE0),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .background(Color(0xFF251E47))
              .testTag("close_backpack_button"),
          ) {
            Icon(Icons.Filled.Close, contentDescription = "बैगपैक बंद करें", tint = Color.White)
          }
        }

        // 2. Pinned Active Cosmetic Status & Plain ("सादा") Controls (No level numbers shown)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color(0xFF1D173C),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SwarGold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .testTag("bag_live_showcase_stage"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              FramedUserAvatar(
                url = sampleAvatarUrl,
                name = sampleDisplayName,
                avatarSize = 46.dp,
                frameUrl = activeFrameUrl,
                borderColor = if (activeFrameUrl.isNotBlank()) SwarGold else SwarCyan,
                borderWidth = 2.dp,
              )
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = sampleDisplayName.ifBlank { "मेरा स्टाइल" },
                  style = MaterialTheme.typography.labelLarge,
                  color = Color.White,
                  fontWeight = FontWeight.ExtraBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                val hasActiveFrame = activeFrameUrl.isNotBlank() &&
                  (activeRocketFrameUrl.isNotBlank() || equippedFrameLevel != 0L)
                Text(
                  text = buildString {
                    append(if (!hasActiveFrame) "फ्रेम: सादा" else "फ्रेम: सक्रिय ✓")
                    append("  •  ")
                    append(if (equippedEntryVideoLevel == 0L || activeEntryMatch == null) "एंट्री: सादा" else "एंट्री: सक्रिय ✓")
                    append("  •  ")
                    append(if (equippedTypingLevel == 0L || activeTypingUrl.isBlank()) "पट्टी: सादा" else "पट्टी: सक्रिय ✓")
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = SwarCyan,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(
                onClick = onToggleEntryVideoMuted,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .background(Color(0xFF2B2255))
                  .testTag("bag_entry_mute_button"),
              ) {
                Icon(
                  imageVector = if (isEntryVideoMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                  contentDescription = if (isEntryVideoMuted) "एंट्री आवाज़ चालू करें" else "एंट्री आवाज़ म्यूट करें",
                  tint = if (isEntryVideoMuted) SwarCoral else SwarCyan,
                  modifier = Modifier.size(18.dp),
                )
              }
              OutlinedButton(
                onClick = {
                  previewEntryTierLevel = null
                  showVideoStage = false
                  onEquipCosmetic(0L, 0L, 0L)
                  if (equippedRocketFrameLevel > 0L) onEquipRocketFrame(0L)
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                  .height(36.dp)
                  .testTag("bag_clear_all_button"),
              ) {
                Text(
                  text = "सब सादा",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                )
              }
            }

            AnimatedVisibility(
              visible = showVideoStage && liveEntrySource.isNotBlank() && previewEntryTierLevel != null,
              enter = fadeIn() + expandVertically(),
              exit = fadeOut() + shrinkVertically(),
            ) {
              Box(modifier = Modifier.testTag("bag_live_entry_stage")) {
                LevelEntryVideoPreviewBox(
                  videoSource = liveEntrySource,
                  entryLevel = previewEntryTierLevel ?: levelInfo.level,
                  senderName = sampleDisplayName,
                  senderAvatarUrl = sampleAvatarUrl,
                  frameUrl = activeFrameUrl,
                  isMuted = isEntryVideoMuted,
                  onToggleMute = onToggleEntryVideoMuted,
                  showLevelCrest = false,
                )
                Surface(
                  onClick = { showVideoStage = false },
                  shape = RoundedCornerShape(12.dp),
                  color = Color(0xBB000000),
                  modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .testTag("bag_close_video_preview"),
                ) {
                  Text(
                    text = "प्रीव्यू छुपाएं ✕",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  )
                }
              }
            }

            AnimatedVisibility(
              visible = activeTypingUrl.isNotBlank() && (selectedBagTab == 2 || selectedBagTab == 3),
              enter = fadeIn() + expandVertically(),
              exit = fadeOut() + shrinkVertically(),
            ) {
              Box(modifier = Modifier.testTag("bag_live_typing_stage")) {
                TypingBannerChatBubble(
                  senderName = sampleDisplayName.ifBlank { "Swar" },
                  messageText = "पहनी हुई टाइपिंग पट्टी लाइव चल रही है ✨",
                  badgeTag = "★",
                  bannerUrl = activeTypingUrl,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }
        }

        // 3. 4 Category Filter Tabs
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          BagCategoryTabPill(
            title = "👑 फ्रेम (${unlockedFrameTiers.size + unlockedRocketFrameEntries.size})",
            selected = selectedBagTab == 0,
            accentColor = SwarGold,
            onClick = { selectedBagTab = 0 },
            modifier = Modifier
              .weight(1f)
              .testTag("bag_tab_frames"),
          )
          BagCategoryTabPill(
            title = "🎬 एंट्री (${unlockedEntryTiers.size})",
            selected = selectedBagTab == 1,
            accentColor = SwarCyan,
            onClick = { selectedBagTab = 1 },
            modifier = Modifier
              .weight(1f)
              .testTag("bag_tab_entries"),
          )
          BagCategoryTabPill(
            title = "💬 पट्टी (${unlockedTypingTiers.size})",
            selected = selectedBagTab == 2,
            accentColor = SwarMint,
            onClick = { selectedBagTab = 2 },
            modifier = Modifier
              .weight(1f)
              .testTag("bag_tab_typing"),
          )
          BagCategoryTabPill(
            title = "✨ सभी ($totalUnlockedCount)",
            selected = selectedBagTab == 3,
            accentColor = Color(0xFFB39DDB),
            onClick = { selectedBagTab = 3 },
            modifier = Modifier
              .weight(1f)
              .testTag("bag_tab_all"),
          )
        }

        // 4. Crisp 3-Column Grid for Frames, Entry Videos & Badges (Strictly Unlocked Only, Zero Level Text)
        LazyVerticalGrid(
          columns = GridCells.Fixed(3),
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .testTag("bag_items_lazy_list"),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = PaddingValues(bottom = 8.dp),
        ) {
          when (selectedBagTab) {
            0 -> {
              item(key = "frame_quick_mode", span = { GridItemSpan(3) }) {
                BagQuickModeRow(
                  plainLabel = "सादा (कोई फ्रेम नहीं)",
                  isPlainSelected = equippedFrameLevel == 0L && equippedRocketFrameLevel == 0L,
                  onPlainClick = {
                    if (equippedRocketFrameLevel > 0L) onEquipRocketFrame(0L)
                    onEquipCosmetic(0L, null, null)
                  },
                  plainTag = "bag_frame_plain_btn",
                  autoLabel = "ऑटो (सर्वोच्च)",
                  isAutoSelected = equippedFrameLevel < 0L && equippedRocketFrameLevel == 0L,
                  onAutoClick = {
                    if (equippedRocketFrameLevel > 0L) onEquipRocketFrame(0L)
                    onEquipCosmetic(-1L, null, null)
                  },
                  autoTag = "bag_frame_auto_btn",
                )
              }
              if (unlockedFrameTiers.isEmpty() && unlockedRocketFrameEntries.isEmpty()) {
                item(key = "frame_empty", span = { GridItemSpan(3) }) {
                  BagEmptyCategoryCard(
                    icon = Icons.Filled.Style,
                    title = "बैग में अभी कोई फ्रेम नहीं है",
                    subtitle = "नए फ्रेम मिलने पर वे सभी यहाँ 3 कॉलम में पूरे फ्रेम के साथ दिखेंगे।",
                  )
                }
              } else {
                if (unlockedRocketFrameEntries.isNotEmpty()) {
                  item(key = "rocket_frames_hdr", span = { GridItemSpan(3) }) {
                    BagSectionLabel("🚀 रॉकेट विजेता फ्रेम (${unlockedRocketFrameEntries.size})")
                  }
                  items(unlockedRocketFrameEntries, key = { "rocket_frame_${it.first}" }) { (rocketLvl, frameUrl) ->
                    val isWorn = equippedRocketFrameLevel == rocketLvl.toLong()
                    BagRocketFrameGridTile(
                      rocketLevel = rocketLvl,
                      frameUrl = frameUrl,
                      sampleAvatarUrl = sampleAvatarUrl,
                      sampleDisplayName = sampleDisplayName,
                      isExplicitlyWorn = isWorn,
                      onWearOrRemove = {
                        if (isWorn) onEquipRocketFrame(0L) else onEquipRocketFrame(rocketLvl.toLong())
                      },
                    )
                  }
                }
                items(unlockedFrameTiers, key = { "frame_${it.badgeLevel}" }) { tier ->
                  val frameUrl = levelConfigs[tier.badgeLevel]?.avatarFrameUrl.orEmpty()
                  val isExplicitlyWorn = activeRocketFrameUrl.isBlank() && equippedFrameLevel == tier.badgeLevel.toLong()
                  val isCurrentlyActive = activeRocketFrameUrl.isBlank() && activeFrameUrl == frameUrl && equippedFrameLevel != 0L
                  BagFrameGridTile(
                    tier = tier,
                    frameUrl = frameUrl,
                    sampleAvatarUrl = sampleAvatarUrl,
                    sampleDisplayName = sampleDisplayName,
                    isExplicitlyWorn = isExplicitlyWorn,
                    isCurrentlyActive = isCurrentlyActive,
                    onWearOrRemove = {
                      if (isExplicitlyWorn) {
                        onEquipCosmetic(0L, null, null)
                      } else {
                        onEquipCosmetic(tier.badgeLevel.toLong(), null, null)
                      }
                    },
                  )
                }
              }
            }

            1 -> {
              item(key = "entry_quick_mode", span = { GridItemSpan(3) }) {
                BagQuickModeRow(
                  plainLabel = "बंद (सादा प्रवेश)",
                  isPlainSelected = equippedEntryVideoLevel == 0L,
                  onPlainClick = {
                    previewEntryTierLevel = null
                    showVideoStage = false
                    onEquipCosmetic(null, null, 0L)
                  },
                  plainTag = "bag_entry_plain_btn",
                  autoLabel = "ऑटो (सर्वोच्च)",
                  isAutoSelected = equippedEntryVideoLevel < 0L,
                  onAutoClick = {
                    onEquipCosmetic(null, null, -1L)
                    val topTier = SwarUserIdentity.highestUnlockedEntryVideo(levelInfo.level, levelConfigs)?.first?.badgeLevel
                    previewEntryTierLevel = topTier
                    showVideoStage = topTier != null
                  },
                  autoTag = "bag_entry_auto_btn",
                )
              }
              if (unlockedEntryTiers.isEmpty()) {
                item(key = "entry_empty", span = { GridItemSpan(3) }) {
                  BagEmptyCategoryCard(
                    icon = Icons.Filled.Movie,
                    title = "बैग में अभी कोई एंट्री वीडियो नहीं है",
                    subtitle = "प्राप्त हुए सभी एंट्री वीडियो यहाँ चुनने और चलाने के लिए उपलब्ध होंगे।",
                  )
                }
              } else {
                items(unlockedEntryTiers, key = { "entry_${it.badgeLevel}" }) { tier ->
                  val isExplicitlyWorn = equippedEntryVideoLevel == tier.badgeLevel.toLong()
                  val isCurrentlyActive = activeEntryMatch?.first?.badgeLevel == tier.badgeLevel && equippedEntryVideoLevel != 0L
                  BagEntryGridTile(
                    tier = tier,
                    sampleAvatarUrl = sampleAvatarUrl,
                    sampleDisplayName = sampleDisplayName,
                    activeFrameUrl = activeFrameUrl,
                    isExplicitlyWorn = isExplicitlyWorn,
                    isCurrentlyActive = isCurrentlyActive,
                    isPreviewing = showVideoStage && previewEntryTierLevel == tier.badgeLevel,
                    onPlayPreview = {
                      previewEntryTierLevel = tier.badgeLevel
                      showVideoStage = true
                    },
                    onWearAndPlay = {
                      if (isExplicitlyWorn) {
                        if (previewEntryTierLevel == tier.badgeLevel) {
                          previewEntryTierLevel = null
                          showVideoStage = false
                        }
                        onEquipCosmetic(null, null, 0L)
                      } else {
                        previewEntryTierLevel = tier.badgeLevel
                        showVideoStage = true
                        onEquipCosmetic(null, null, tier.badgeLevel.toLong())
                      }
                    },
                  )
                }
              }
            }

            2 -> {
              item(key = "typing_quick_mode", span = { GridItemSpan(3) }) {
                BagQuickModeRow(
                  plainLabel = "सादा चैट बबल",
                  isPlainSelected = equippedTypingLevel == 0L,
                  onPlainClick = { onEquipCosmetic(null, 0L, null) },
                  plainTag = "bag_typing_plain_btn",
                  autoLabel = "ऑटो (सर्वोच्च)",
                  isAutoSelected = equippedTypingLevel < 0L,
                  onAutoClick = { onEquipCosmetic(null, -1L, null) },
                  autoTag = "bag_typing_auto_btn",
                )
              }
              if (unlockedTypingTiers.isEmpty()) {
                item(key = "typing_empty", span = { GridItemSpan(3) }) {
                  BagEmptyCategoryCard(
                    icon = Icons.Filled.AutoAwesome,
                    title = "बैग में अभी कोई टाइपिंग पट्टी नहीं है",
                    subtitle = "मिली हुई सभी गोल्डन टाइपिंग पट्टियाँ यहीं बैग में दिखेंगी।",
                  )
                }
              } else {
                items(
                  items = unlockedTypingTiers,
                  key = { "typing_${it.badgeLevel}" },
                  span = { GridItemSpan(3) },
                ) { tier ->
                  val bannerUrl = SwarUserIdentity.effectiveTierTypingBannerUrl(tier.badgeLevel, levelConfigs)
                  val isExplicitlyWorn = equippedTypingLevel == tier.badgeLevel.toLong()
                  val isCurrentlyActive = activeTypingUrl == bannerUrl && equippedTypingLevel != 0L
                  BagTypingBannerItemCard(
                    tier = tier,
                    bannerUrl = bannerUrl,
                    sampleDisplayName = sampleDisplayName,
                    isExplicitlyWorn = isExplicitlyWorn,
                    isCurrentlyActive = isCurrentlyActive,
                    onWearOrRemove = {
                      if (isExplicitlyWorn) {
                        onEquipCosmetic(null, 0L, null)
                      } else {
                        onEquipCosmetic(null, tier.badgeLevel.toLong(), null)
                      }
                    },
                  )
                }
              }
            }

            else -> {
              if (totalUnlockedCount == 0) {
                item(key = "all_empty", span = { GridItemSpan(3) }) {
                  BagEmptyCategoryCard(
                    icon = Icons.Filled.Backpack,
                    title = "बैग अभी खाली है",
                    subtitle = "जो भी फ्रेम, एंट्री वीडियो, टाइपिंग पट्टी व बैज आपको मिलेंगे, वे सभी बिना किसी लेवल टैग के यहाँ दिखेंगे।",
                  )
                }
              } else {
                if (unlockedRocketFrameEntries.isNotEmpty()) {
                  item(key = "all_rocket_frames_hdr", span = { GridItemSpan(3) }) {
                    BagSectionLabel("🚀 रॉकेट विजेता फ्रेम (${unlockedRocketFrameEntries.size})")
                  }
                  items(unlockedRocketFrameEntries, key = { "all_rocket_frame_${it.first}" }) { (rocketLvl, frameUrl) ->
                    val isWorn = equippedRocketFrameLevel == rocketLvl.toLong()
                    BagRocketFrameGridTile(
                      rocketLevel = rocketLvl,
                      frameUrl = frameUrl,
                      sampleAvatarUrl = sampleAvatarUrl,
                      sampleDisplayName = sampleDisplayName,
                      isExplicitlyWorn = isWorn,
                      onWearOrRemove = {
                        if (isWorn) onEquipRocketFrame(0L) else onEquipRocketFrame(rocketLvl.toLong())
                      },
                    )
                  }
                }
                if (unlockedFrameTiers.isNotEmpty()) {
                  item(key = "all_frames_hdr", span = { GridItemSpan(3) }) {
                    BagSectionLabel("👑 एनीमेशन फ्रेम (${unlockedFrameTiers.size})")
                  }
                  items(unlockedFrameTiers, key = { "all_frame_${it.badgeLevel}" }) { tier ->
                    val frameUrl = levelConfigs[tier.badgeLevel]?.avatarFrameUrl.orEmpty()
                    val isExplicitlyWorn = activeRocketFrameUrl.isBlank() && equippedFrameLevel == tier.badgeLevel.toLong()
                    val isCurrentlyActive = activeRocketFrameUrl.isBlank() && activeFrameUrl == frameUrl && equippedFrameLevel != 0L
                    BagFrameGridTile(
                      tier = tier,
                      frameUrl = frameUrl,
                      sampleAvatarUrl = sampleAvatarUrl,
                      sampleDisplayName = sampleDisplayName,
                      isExplicitlyWorn = isExplicitlyWorn,
                      isCurrentlyActive = isCurrentlyActive,
                      onWearOrRemove = {
                        if (isExplicitlyWorn) onEquipCosmetic(0L, null, null)
                        else onEquipCosmetic(tier.badgeLevel.toLong(), null, null)
                      },
                    )
                  }
                }
                if (unlockedEntryTiers.isNotEmpty()) {
                  item(key = "all_entries_hdr", span = { GridItemSpan(3) }) {
                    BagSectionLabel("🎬 एंट्री वीडियो (${unlockedEntryTiers.size})")
                  }
                  items(unlockedEntryTiers, key = { "all_entry_${it.badgeLevel}" }) { tier ->
                    val isExplicitlyWorn = equippedEntryVideoLevel == tier.badgeLevel.toLong()
                    val isCurrentlyActive = activeEntryMatch?.first?.badgeLevel == tier.badgeLevel && equippedEntryVideoLevel != 0L
                    BagEntryGridTile(
                      tier = tier,
                      sampleAvatarUrl = sampleAvatarUrl,
                      sampleDisplayName = sampleDisplayName,
                      activeFrameUrl = activeFrameUrl,
                      isExplicitlyWorn = isExplicitlyWorn,
                      isCurrentlyActive = isCurrentlyActive,
                      isPreviewing = showVideoStage && previewEntryTierLevel == tier.badgeLevel,
                      onPlayPreview = {
                        previewEntryTierLevel = tier.badgeLevel
                        showVideoStage = true
                      },
                      onWearAndPlay = {
                        if (isExplicitlyWorn) {
                          if (previewEntryTierLevel == tier.badgeLevel) {
                            previewEntryTierLevel = null
                            showVideoStage = false
                          }
                          onEquipCosmetic(null, null, 0L)
                        } else {
                          previewEntryTierLevel = tier.badgeLevel
                          showVideoStage = true
                          onEquipCosmetic(null, null, tier.badgeLevel.toLong())
                        }
                      },
                    )
                  }
                }
                if (unlockedTypingTiers.isNotEmpty()) {
                  item(key = "all_typing_hdr", span = { GridItemSpan(3) }) {
                    BagSectionLabel("💬 गोल्डन टाइपिंग पट्टी (${unlockedTypingTiers.size})")
                  }
                  items(
                    items = unlockedTypingTiers,
                    key = { "all_typing_${it.badgeLevel}" },
                    span = { GridItemSpan(3) },
                  ) { tier ->
                    val bannerUrl = SwarUserIdentity.effectiveTierTypingBannerUrl(tier.badgeLevel, levelConfigs)
                    val isExplicitlyWorn = equippedTypingLevel == tier.badgeLevel.toLong()
                    val isCurrentlyActive = activeTypingUrl == bannerUrl && equippedTypingLevel != 0L
                    BagTypingBannerItemCard(
                      tier = tier,
                      bannerUrl = bannerUrl,
                      sampleDisplayName = sampleDisplayName,
                      isExplicitlyWorn = isExplicitlyWorn,
                      isCurrentlyActive = isCurrentlyActive,
                      onWearOrRemove = {
                        if (isExplicitlyWorn) onEquipCosmetic(null, 0L, null)
                        else onEquipCosmetic(null, tier.badgeLevel.toLong(), null)
                      },
                    )
                  }
                }
                if (unlockedBadgeTiers.isNotEmpty()) {
                  item(key = "all_badges_hdr", span = { GridItemSpan(3) }) {
                    BagSectionLabel("🏅 अर्जित प्रोफ़ाइल बैज (${unlockedBadgeTiers.size})")
                  }
                  items(unlockedBadgeTiers, key = { "all_badge_${it.badgeLevel}" }) { tier ->
                    BagUnlockedBadgeTile(
                      tier = tier,
                      badgeUrl = levelConfigs[tier.badgeLevel]?.profileBadgeUrl.orEmpty(),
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
private fun BagSectionLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = SwarGold,
    fontWeight = FontWeight.ExtraBold,
    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
  )
}

@Composable
private fun BagCategoryTabPill(
  title: String,
  selected: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = if (selected) accentColor else Color(0xFF211B40),
    modifier = modifier
      .height(42.dp)
      .border(1.dp, if (selected) accentColor else Color(0xFF3C336A), RoundedCornerShape(12.dp)),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 4.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) Color(0xFF1A1200) else Color(0xFFE0DAF8),
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun BagQuickModeRow(
  plainLabel: String,
  isPlainSelected: Boolean,
  onPlainClick: () -> Unit,
  plainTag: String,
  autoLabel: String,
  isAutoSelected: Boolean,
  onAutoClick: () -> Unit,
  autoTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      onClick = onPlainClick,
      shape = RoundedCornerShape(10.dp),
      color = if (isPlainSelected) SwarCoral.copy(alpha = 0.22f) else Color(0xFF211B40),
      modifier = Modifier
        .weight(1f)
        .height(44.dp)
        .border(1.dp, if (isPlainSelected) SwarCoral else Color(0xFF3A3168), RoundedCornerShape(10.dp))
        .testTag(plainTag),
    ) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
        Text(
          text = plainLabel,
          style = MaterialTheme.typography.labelSmall,
          color = if (isPlainSelected) SwarCoral else Color(0xFFD5D0EE),
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Surface(
      onClick = onAutoClick,
      shape = RoundedCornerShape(10.dp),
      color = if (isAutoSelected) SwarCyan.copy(alpha = 0.22f) else Color(0xFF211B40),
      modifier = Modifier
        .weight(1f)
        .height(44.dp)
        .border(1.dp, if (isAutoSelected) SwarCyan else Color(0xFF3A3168), RoundedCornerShape(10.dp))
        .testTag(autoTag),
    ) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
        Text(
          text = autoLabel,
          style = MaterialTheme.typography.labelSmall,
          color = if (isAutoSelected) SwarCyan else Color(0xFFD5D0EE),
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

/**
 * 3-Column Bag Frame Tile: displays the FULL animated/PNG frame unclipped over a clean DP preview,
 * without any level label or lock state.
 */
@Composable
private fun BagFrameGridTile(
  tier: LevelTierSpec,
  frameUrl: String,
  sampleAvatarUrl: String,
  sampleDisplayName: String,
  isExplicitlyWorn: Boolean,
  isCurrentlyActive: Boolean,
  onWearOrRemove: () -> Unit,
) {
  Surface(
    onClick = onWearOrRemove,
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF1D173A),
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = if (isCurrentlyActive) 1.6.dp else 1.dp,
        color = if (isCurrentlyActive) SwarMint else tier.rimColor.copy(alpha = 0.5f),
        shape = RoundedCornerShape(16.dp),
      )
      .testTag("bag_frame_card_${tier.badgeLevel}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      // Generous full-frame showcase canvas (100% unclipped wings/crowns visible!)
      Box(
        modifier = Modifier.size(84.dp),
        contentAlignment = Alignment.Center,
      ) {
        UserAvatar(
          url = sampleAvatarUrl,
          name = sampleDisplayName,
          size = 52.dp,
          borderColor = tier.rimColor,
          borderWidth = 1.5.dp,
        )
        if (frameUrl.isNotBlank()) {
          AsyncImage(
            model = frameUrl,
            contentDescription = "${tier.titleHindi} फ्रेम",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
          )
        }
      }

      Text(
        text = tier.titleHindi,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )

      Button(
        onClick = onWearOrRemove,
        colors = ButtonDefaults.buttonColors(
          containerColor = if (isExplicitlyWorn) SwarMint.copy(alpha = 0.22f) else SwarGold,
          contentColor = if (isExplicitlyWorn) SwarMint else Color(0xFF2B1800),
        ),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(36.dp)
          .testTag("bag_wear_frame_${tier.badgeLevel}"),
      ) {
        if (isExplicitlyWorn) {
          Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(13.dp))
          Spacer(modifier = Modifier.width(3.dp))
          Text("पहना ✓", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, maxLines = 1)
        } else {
          Text("पहनें", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun BagRocketFrameGridTile(
  rocketLevel: Int,
  frameUrl: String,
  sampleAvatarUrl: String,
  sampleDisplayName: String,
  isExplicitlyWorn: Boolean,
  onWearOrRemove: () -> Unit,
) {
  val spec = remember(rocketLevel) { SwarUserIdentity.rocketTierSpec(rocketLevel) }
  Surface(
    onClick = onWearOrRemove,
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF1D173A),
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = if (isExplicitlyWorn) 1.6.dp else 1.dp,
        color = if (isExplicitlyWorn) SwarMint else spec.primaryColor.copy(alpha = 0.65f),
        shape = RoundedCornerShape(16.dp),
      )
      .testTag("bag_rocket_frame_card_$rocketLevel"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier.size(84.dp),
        contentAlignment = Alignment.Center,
      ) {
        UserAvatar(
          url = sampleAvatarUrl,
          name = sampleDisplayName,
          size = 52.dp,
          borderColor = spec.primaryColor,
          borderWidth = 1.5.dp,
        )
        if (frameUrl.isNotBlank()) {
          AsyncImage(
            model = frameUrl,
            contentDescription = "रॉकेट ${spec.titleHindi} फ्रेम",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
          )
        }
      }

      Text(
        text = "🚀 ${spec.titleHindi}",
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )

      Button(
        onClick = onWearOrRemove,
        colors = ButtonDefaults.buttonColors(
          containerColor = if (isExplicitlyWorn) SwarMint.copy(alpha = 0.22f) else SwarGold,
          contentColor = if (isExplicitlyWorn) SwarMint else Color(0xFF2B1800),
        ),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(36.dp)
          .testTag("bag_wear_rocket_frame_$rocketLevel"),
      ) {
        if (isExplicitlyWorn) {
          Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(13.dp))
          Spacer(modifier = Modifier.width(3.dp))
          Text("पहना ✓", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, maxLines = 1)
        } else {
          Text("पहनें", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, maxLines = 1)
        }
      }
    }
  }
}

/**
 * 3-Column Bag Entry Video Tile without any level text.
 */
@Composable
private fun BagEntryGridTile(
  tier: LevelTierSpec,
  sampleAvatarUrl: String,
  sampleDisplayName: String,
  activeFrameUrl: String,
  isExplicitlyWorn: Boolean,
  isCurrentlyActive: Boolean,
  isPreviewing: Boolean,
  onPlayPreview: () -> Unit,
  onWearAndPlay: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF1D173A),
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = if (isCurrentlyActive || isPreviewing) 1.6.dp else 1.dp,
        color = if (isCurrentlyActive) SwarMint else SwarGold.copy(alpha = 0.55f),
        shape = RoundedCornerShape(16.dp),
      )
      .testTag("bag_entry_card_${tier.badgeLevel}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(64.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(
            Brush.verticalGradient(listOf(Color(0xFF2D1E54), Color(0xFF150E2C)))
          )
          .border(1.dp, tier.rimColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FramedUserAvatar(
            url = sampleAvatarUrl,
            name = sampleDisplayName,
            avatarSize = 34.dp,
            frameUrl = activeFrameUrl,
            borderColor = SwarGold,
            borderWidth = 1.dp,
          )
          Icon(
            imageVector = Icons.Filled.Movie,
            contentDescription = null,
            tint = SwarCyan,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      Text(
        text = "${tier.titleHindi} एंट्री",
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        OutlinedButton(
          onClick = onPlayPreview,
          shape = RoundedCornerShape(8.dp),
          contentPadding = PaddingValues(horizontal = 2.dp),
          modifier = Modifier
            .weight(0.9f)
            .height(34.dp)
            .testTag("bag_play_entry_${tier.badgeLevel}"),
        ) {
          Icon(Icons.Filled.PlayArrow, contentDescription = "प्रीव्यू देखें", tint = SwarCyan, modifier = Modifier.size(14.dp))
        }
        Button(
          onClick = onWearAndPlay,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isExplicitlyWorn) SwarMint.copy(alpha = 0.22f) else SwarGold,
            contentColor = if (isExplicitlyWorn) SwarMint else Color(0xFF2B1800),
          ),
          shape = RoundedCornerShape(8.dp),
          contentPadding = PaddingValues(horizontal = 4.dp),
          modifier = Modifier
            .weight(1.4f)
            .height(34.dp)
            .testTag("bag_wear_entry_${tier.badgeLevel}"),
        ) {
          Text(
            text = if (isExplicitlyWorn) "सक्रिय ✓" else "पहनें",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 10.sp,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
private fun BagTypingBannerItemCard(
  tier: LevelTierSpec,
  bannerUrl: String,
  sampleDisplayName: String,
  isExplicitlyWorn: Boolean,
  isCurrentlyActive: Boolean,
  onWearOrRemove: () -> Unit,
) {
  val cleanTitle = remember(bannerUrl) {
    SwarUserIdentity.typingBoxThemeTitle(bannerUrl)
      .replace(Regex("""\s*\(LV\.\d+\)"""), "")
      .trim()
  }
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF1D173A),
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = if (isCurrentlyActive) 1.5.dp else 1.dp,
        color = if (isCurrentlyActive) SwarMint else SwarGold.copy(alpha = 0.55f),
        shape = RoundedCornerShape(16.dp),
      )
      .testTag("bag_typing_card_${tier.badgeLevel}"),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "💬 $cleanTitle",
          style = MaterialTheme.typography.labelLarge,
          color = SwarGold,
          fontWeight = FontWeight.ExtraBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (isCurrentlyActive) {
          Text(
            text = "सक्रिय ✓",
            style = MaterialTheme.typography.labelSmall,
            color = SwarMint,
            fontWeight = FontWeight.ExtraBold,
          )
        }
      }

      TypingBannerChatBubble(
        senderName = sampleDisplayName.ifBlank { "Swar" },
        messageText = "शानदार लाइव गोल्डन टाइपिंग पट्टी ✨",
        badgeTag = "★",
        bannerUrl = bannerUrl,
        modifier = Modifier.fillMaxWidth(),
      )

      Button(
        onClick = onWearOrRemove,
        colors = ButtonDefaults.buttonColors(
          containerColor = if (isExplicitlyWorn) SwarMint.copy(alpha = 0.2f) else SwarGold,
          contentColor = if (isExplicitlyWorn) SwarMint else Color(0xFF2B1800),
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("bag_wear_typing_${tier.badgeLevel}"),
      ) {
        Text(
          text = if (isExplicitlyWorn) "पहनी हुई है ✓ • उतारें" else "यह टाइपिंग पट्टी पहनें ✓",
          fontWeight = FontWeight.ExtraBold,
          fontSize = 13.sp,
        )
      }
    }
  }
}

/**
 * 3-Column Bag Badge Tile without any level text.
 */
@Composable
private fun BagUnlockedBadgeTile(
  tier: LevelTierSpec,
  badgeUrl: String,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF1D173A),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, tier.rimColor.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
      .testTag("bag_badge_card_${tier.badgeLevel}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      AsyncImage(
        model = badgeUrl,
        contentDescription = "${tier.titleHindi} बैज",
        modifier = Modifier
          .size(62.dp)
          .clip(CircleShape)
          .border(1.5.dp, SwarGold, CircleShape),
        contentScale = ContentScale.Fit,
      )
      Text(
        text = "${tier.titleHindi} बैज",
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
      Text(
        text = "सक्रिय ✓",
        style = MaterialTheme.typography.labelSmall,
        color = SwarMint,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun BagEmptyCategoryCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF1B1536),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, Color(0xFF332B5C), RoundedCornerShape(16.dp)),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(icon, contentDescription = null, tint = SwarGold, modifier = Modifier.size(32.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = Color(0xFFB1AAD8),
        textAlign = TextAlign.Center,
      )
    }
  }
}
