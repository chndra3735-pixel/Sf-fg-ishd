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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.WorkspacePremium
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
  onOpenLevelCards: () -> Unit,
  onDismiss: () -> Unit,
) {
  val allTiers = SwarUserIdentity.levelTiers
  val unlockedTiers = remember(levelInfo.level) {
    SwarUserIdentity.unlockedTiersForLevel(levelInfo.level)
  }
  val lockedTiers = remember(levelInfo.level) {
    allTiers.filter { levelInfo.level < it.minLevel }
  }

  val unlockedFrameTiers = remember(unlockedTiers, levelConfigs) {
    unlockedTiers.filter { levelConfigs[it.badgeLevel]?.avatarFrameUrl?.isNotBlank() == true }.asReversed()
  }
  val lockedFrameTiers = remember(lockedTiers, levelConfigs) {
    lockedTiers.filter { levelConfigs[it.badgeLevel]?.avatarFrameUrl?.isNotBlank() == true }
  }

  val unlockedEntryTiers = remember(unlockedTiers, levelConfigs) {
    unlockedTiers.filter { levelConfigs[it.badgeLevel]?.entryVideoUrl?.isNotBlank() == true }.asReversed()
  }
  val lockedEntryTiers = remember(lockedTiers, levelConfigs) {
    lockedTiers.filter { levelConfigs[it.badgeLevel]?.entryVideoUrl?.isNotBlank() == true }
  }

  val unlockedTypingTiers = remember(unlockedTiers) {
    unlockedTiers.filter { SwarUserIdentity.isTypingBoxTier(it.badgeLevel) }.asReversed()
  }
  val lockedTypingTiers = remember(lockedTiers) {
    lockedTiers.filter { SwarUserIdentity.isTypingBoxTier(it.badgeLevel) }
  }

  val unlockedBadgeTiers = remember(unlockedTiers, levelConfigs) {
    unlockedTiers.filter { levelConfigs[it.badgeLevel]?.profileBadgeUrl?.isNotBlank() == true }.asReversed()
  }

  val totalUnlockedCount = unlockedFrameTiers.size + unlockedEntryTiers.size + unlockedTypingTiers.size + unlockedBadgeTiers.size

  val activeFrameUrl = remember(levelInfo.level, levelConfigs, equippedFrameLevel) {
    SwarUserIdentity.resolvedFrameUrl(levelInfo.level, levelConfigs, equippedFrameLevel)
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
        // 1. Pinned Top Header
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
                text = "मेरा बैगपैक • LV.${levelInfo.level} ($totalUnlockedCount अनलॉक)",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "स्क्रॉल करके मिले हुए फ्रेम, एंट्री वीडियो व पट्टी चुनें या सादा रखें",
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

        // 2. Pinned Compact Active Status + Plain ("सादा") Controls + Expandable Live Preview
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
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  OrnateWingedLevelCrest(
                    tier = SwarUserIdentity.tierForLevel(levelInfo.level),
                    displayText = "LV.${levelInfo.level}",
                    badgeWidth = 78.dp,
                    badgeHeight = 26.dp,
                    isCompact = true,
                  )
                  Text(
                    text = when {
                      equippedFrameLevel == 0L -> "फ्रेम: सादा"
                      equippedFrameLevel > 0L -> "फ्रेम: LV.$equippedFrameLevel"
                      activeFrameUrl.isNotBlank() -> "फ्रेम: ऑटो"
                      else -> "फ्रेम: सादा"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE6E1FA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  text = buildString {
                    append(
                      when {
                        equippedEntryVideoLevel == 0L -> "एंट्री: सादा"
                        equippedEntryVideoLevel > 0L -> "एंट्री: LV.$equippedEntryVideoLevel"
                        activeEntryMatch != null -> "एंट्री: ${activeEntryMatch.first.badgeLabel}"
                        else -> "एंट्री: कोई नहीं"
                      }
                    )
                    append("  •  ")
                    append(
                      when {
                        equippedTypingLevel == 0L -> "पट्टी: सादा"
                        equippedTypingLevel > 0L -> "पट्टी: LV.$equippedTypingLevel"
                        activeTypingUrl.isNotBlank() -> "पट्टी: सक्रिय"
                        else -> "पट्टी: LV.30+"
                      }
                    )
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
                  badgeTag = "LV.${levelInfo.level}",
                  bannerUrl = activeTypingUrl,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }
        }

        // 3. Pinned 4 Category Filter Tabs (Smooth instant switching!)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          BagCategoryTabPill(
            title = "👑 फ्रेम (${unlockedFrameTiers.size})",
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

        // 4. Buttery-Smooth LazyColumn for Scrolling Up & Down Through All LV.1–LV.120 Items
        LazyColumn(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .testTag("bag_items_lazy_list"),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(bottom = 8.dp),
        ) {
          when (selectedBagTab) {
            0 -> {
              item(key = "frame_quick_mode") {
                BagQuickModeRow(
                  plainLabel = "सादा (कोई फ्रेम नहीं)",
                  isPlainSelected = equippedFrameLevel == 0L,
                  onPlainClick = { onEquipCosmetic(0L, null, null) },
                  plainTag = "bag_frame_plain_btn",
                  autoLabel = "ऑटो (सर्वोच्च)",
                  isAutoSelected = equippedFrameLevel < 0L,
                  onAutoClick = { onEquipCosmetic(-1L, null, null) },
                  autoTag = "bag_frame_auto_btn",
                )
              }
              if (unlockedFrameTiers.isEmpty()) {
                item(key = "frame_empty") {
                  BagEmptyCategoryCard(
                    icon = Icons.Filled.Style,
                    title = "अनलॉक स्तरों पर अभी कोई फ्रेम नहीं है",
                    subtitle = "जैसे-जैसे नए लेवल (LV.1 से LV.120) खुलेंगे और कार्ड में फ्रेम अपलोड होंगे, वे सभी यहाँ बैग में दिखेंगे।",
                  )
                }
              } else {
                items(unlockedFrameTiers, key = { "frame_${it.badgeLevel}" }) { tier ->
                  val frameUrl = levelConfigs[tier.badgeLevel]?.avatarFrameUrl.orEmpty()
                  val isExplicitlyWorn = equippedFrameLevel == tier.badgeLevel.toLong()
                  val isCurrentlyActive = activeFrameUrl == frameUrl && equippedFrameLevel != 0L
                  BagFrameItemCard(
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
              if (lockedFrameTiers.isNotEmpty()) {
                item(key = "locked_frames_hdr") {
                  BagSectionLabel("🔒 आगे के लेवल पर मिलने वाले फ्रेम (${lockedFrameTiers.size})")
                }
                items(lockedFrameTiers, key = { "locked_frame_${it.badgeLevel}" }) { tier ->
                  BagLockedRewardCard(
                    tier = tier,
                    rewardTypeLabel = "एनीमेशन फ्रेम",
                    previewImageUrl = levelConfigs[tier.badgeLevel]?.avatarFrameUrl.orEmpty(),
                  )
                }
              }
            }

            1 -> {
              item(key = "entry_quick_mode") {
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
                item(key = "entry_empty") {
                  BagEmptyCategoryCard(
                    icon = Icons.Filled.Movie,
                    title = "अनलॉक स्तरों पर अभी कोई एंट्री वीडियो नहीं है",
                    subtitle = "लेवल कार्ड्स में अपलोड किए गए सभी एंट्री वीडियो लेवल खुलते ही यहाँ बैग में आकर चलने के लिए तैयार रहेंगे।",
                  )
                }
              } else {
                items(unlockedEntryTiers, key = { "entry_${it.badgeLevel}" }) { tier ->
                  val isExplicitlyWorn = equippedEntryVideoLevel == tier.badgeLevel.toLong()
                  val isCurrentlyActive = activeEntryMatch?.first?.badgeLevel == tier.badgeLevel && equippedEntryVideoLevel != 0L
                  BagEntryVideoItemCard(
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
              if (lockedEntryTiers.isNotEmpty()) {
                item(key = "locked_entries_hdr") {
                  BagSectionLabel("🔒 आगे के लेवल पर मिलने वाले एंट्री वीडियो (${lockedEntryTiers.size})")
                }
                items(lockedEntryTiers, key = { "locked_entry_${it.badgeLevel}" }) { tier ->
                  BagLockedRewardCard(
                    tier = tier,
                    rewardTypeLabel = "रॉयल एंट्री वीडियो",
                    previewImageUrl = "",
                  )
                }
              }
            }

            2 -> {
              item(key = "typing_quick_mode") {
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
                item(key = "typing_empty") {
                  BagEmptyCategoryCard(
                    icon = Icons.Filled.AutoAwesome,
                    title = "पहली गोल्डन टाइपिंग पट्टी LV.30 पर मिलेगी",
                    subtitle = "LV.30, LV.60, LV.90 और LV.120 खुलने पर सभी चमकती गोल्डन टाइपिंग पट्टियाँ अपने आप बैग में आ जाएंगी।",
                  )
                }
              } else {
                items(unlockedTypingTiers, key = { "typing_${it.badgeLevel}" }) { tier ->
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
              if (lockedTypingTiers.isNotEmpty()) {
                item(key = "locked_typing_hdr") {
                  BagSectionLabel("🔒 आगे के लेवल पर मिलने वाली टाइपिंग पट्टी (${lockedTypingTiers.size})")
                }
                items(lockedTypingTiers, key = { "locked_typing_${it.badgeLevel}" }) { tier ->
                  BagLockedRewardCard(
                    tier = tier,
                    rewardTypeLabel = "गोल्डन टाइपिंग पट्टी",
                    previewImageUrl = "",
                  )
                }
              }
            }

            else -> {
              // Tab 3: Complete All-in-One Scrollable Collection (Frames + Entry Videos + Typing Pattis + Badges + Upcoming)
              if (totalUnlockedCount == 0) {
                item(key = "all_empty") {
                  BagEmptyCategoryCard(
                    icon = Icons.Filled.Backpack,
                    title = "बैग में अभी कोई आइटम अनलॉक नहीं है",
                    subtitle = "रूम में रॉकेट HP से लेवल बढ़ने पर या लेवल कार्ड्स में मीडिया जोड़ने पर सारे आइटम यहीं बैग में दिखेंगे।",
                  )
                }
              } else {
                if (unlockedFrameTiers.isNotEmpty()) {
                  item(key = "all_frames_hdr") {
                    BagSectionLabel("👑 एनीमेशन फ्रेम (${unlockedFrameTiers.size})")
                  }
                  items(unlockedFrameTiers, key = { "all_frame_${it.badgeLevel}" }) { tier ->
                    val frameUrl = levelConfigs[tier.badgeLevel]?.avatarFrameUrl.orEmpty()
                    val isExplicitlyWorn = equippedFrameLevel == tier.badgeLevel.toLong()
                    val isCurrentlyActive = activeFrameUrl == frameUrl && equippedFrameLevel != 0L
                    BagFrameItemCard(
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
                  item(key = "all_entries_hdr") {
                    BagSectionLabel("🎬 एंट्री वीडियो (${unlockedEntryTiers.size})")
                  }
                  items(unlockedEntryTiers, key = { "all_entry_${it.badgeLevel}" }) { tier ->
                    val isExplicitlyWorn = equippedEntryVideoLevel == tier.badgeLevel.toLong()
                    val isCurrentlyActive = activeEntryMatch?.first?.badgeLevel == tier.badgeLevel && equippedEntryVideoLevel != 0L
                    BagEntryVideoItemCard(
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
                  item(key = "all_typing_hdr") {
                    BagSectionLabel("💬 गोल्डन टाइपिंग पट्टी (${unlockedTypingTiers.size})")
                  }
                  items(unlockedTypingTiers, key = { "all_typing_${it.badgeLevel}" }) { tier ->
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
                  item(key = "all_badges_hdr") {
                    BagSectionLabel("🏅 अर्जित प्रोफ़ाइल बैज / ब्याज (${unlockedBadgeTiers.size})")
                  }
                  items(unlockedBadgeTiers, key = { "all_badge_${it.badgeLevel}" }) { tier ->
                    BagUnlockedBadgeCard(
                      tier = tier,
                      badgeUrl = levelConfigs[tier.badgeLevel]?.profileBadgeUrl.orEmpty(),
                    )
                  }
                }
              }
              val upcomingAll = (lockedFrameTiers + lockedEntryTiers + lockedTypingTiers)
                .distinctBy { it.badgeLevel }
                .sortedBy { it.badgeLevel }
              if (upcomingAll.isNotEmpty()) {
                item(key = "all_locked_hdr") {
                  BagSectionLabel("🔒 अगले लेवल खुलने पर मिलने वाले इनाम (${upcomingAll.size})")
                }
                items(upcomingAll, key = { "all_locked_${it.badgeLevel}" }) { tier ->
                  val parts = buildList {
                    if (levelConfigs[tier.badgeLevel]?.avatarFrameUrl?.isNotBlank() == true) add("फ्रेम")
                    if (levelConfigs[tier.badgeLevel]?.entryVideoUrl?.isNotBlank() == true) add("एंट्री वीडियो")
                    if (SwarUserIdentity.isTypingBoxTier(tier.badgeLevel)) add("टाइपिंग पट्टी")
                    if (levelConfigs[tier.badgeLevel]?.profileBadgeUrl?.isNotBlank() == true) add("बैज")
                  }.joinToString(" + ")
                  BagLockedRewardCard(
                    tier = tier,
                    rewardTypeLabel = parts.ifBlank { "लेवल इनाम" },
                    previewImageUrl = levelConfigs[tier.badgeLevel]?.avatarFrameUrl.orEmpty(),
                  )
                }
              }
            }
          }
        }

        // 5. Pinned Compact Footer CTA
        OutlinedButton(
          onClick = {
            onDismiss()
            onOpenLevelCards()
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .testTag("bag_open_level_cards_button"),
        ) {
          Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = SwarGold, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "सभी 120 लेवल कार्ड्स व सेटअप देखें",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge,
          )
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

@Composable
private fun BagFrameItemCard(
  tier: LevelTierSpec,
  frameUrl: String,
  sampleAvatarUrl: String,
  sampleDisplayName: String,
  isExplicitlyWorn: Boolean,
  isCurrentlyActive: Boolean,
  onWearOrRemove: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF1D173A),
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = if (isCurrentlyActive) 1.5.dp else 1.dp,
        color = if (isCurrentlyActive) SwarMint else tier.rimColor.copy(alpha = 0.45f),
        shape = RoundedCornerShape(16.dp),
      )
      .testTag("bag_frame_card_${tier.badgeLevel}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      FramedUserAvatar(
        url = sampleAvatarUrl,
        name = sampleDisplayName,
        avatarSize = 52.dp,
        frameUrl = frameUrl,
        borderColor = tier.rimColor,
        borderWidth = 2.dp,
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        OrnateWingedLevelCrest(
          tier = tier,
          displayText = tier.badgeLabel,
          badgeWidth = 96.dp,
          badgeHeight = 32.dp,
          isCompact = true,
        )
        Text(
          text = "${tier.titleHindi} एनीमेशन फ्रेम",
          style = MaterialTheme.typography.labelLarge,
          color = Color.White,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = if (isCurrentlyActive) "● अभी DP पर पहना हुआ है" else "अनलॉक ✓ • पहनने के लिए टैप करें",
          style = MaterialTheme.typography.labelSmall,
          color = if (isCurrentlyActive) SwarMint else Color(0xFFB5ACDA),
        )
      }
      Button(
        onClick = onWearOrRemove,
        colors = ButtonDefaults.buttonColors(
          containerColor = if (isExplicitlyWorn) SwarMint.copy(alpha = 0.2f) else SwarGold,
          contentColor = if (isExplicitlyWorn) SwarMint else Color(0xFF2B1800),
        ),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        modifier = Modifier
          .height(48.dp)
          .testTag("bag_wear_frame_${tier.badgeLevel}"),
      ) {
        if (isExplicitlyWorn) {
          Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("उतारें", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
        } else {
          Text("पहनें", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
        }
      }
    }
  }
}

@Composable
private fun BagEntryVideoItemCard(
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
        width = if (isCurrentlyActive || isPreviewing) 1.5.dp else 1.dp,
        color = if (isCurrentlyActive) SwarMint else SwarGold.copy(alpha = 0.55f),
        shape = RoundedCornerShape(16.dp),
      )
      .testTag("bag_entry_card_${tier.badgeLevel}"),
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
          text = "🎬 ${tier.badgeLabel} • ${tier.titleHindi} एंट्री वीडियो",
          style = MaterialTheme.typography.labelLarge,
          color = Color.White,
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

      RoyalGoldenEntryBanner(
        senderName = sampleDisplayName,
        senderAvatarUrl = sampleAvatarUrl,
        entryLevel = tier.badgeLevel,
        frameUrl = activeFrameUrl,
        compact = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onPlayPreview,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("bag_play_entry_${tier.badgeLevel}"),
        ) {
          Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = SwarCyan, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = if (isPreviewing) "चल रहा है" else "चलाकर देखें",
            color = SwarCyan,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
          )
        }
        Button(
          onClick = onWearAndPlay,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isExplicitlyWorn) SwarMint.copy(alpha = 0.2f) else SwarGold,
            contentColor = if (isExplicitlyWorn) SwarMint else Color(0xFF2B1800),
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("bag_wear_entry_${tier.badgeLevel}"),
        ) {
          Text(
            text = if (isExplicitlyWorn) "पहना है ✓ (बंद करें)" else "पहनें व चलाएं ▶",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
          text = "💬 ${SwarUserIdentity.typingBoxThemeTitle(bannerUrl)}",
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
        badgeTag = "LV.${tier.badgeLevel}",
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

@Composable
private fun BagUnlockedBadgeCard(
  tier: LevelTierSpec,
  badgeUrl: String,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color(0xFF1D173A),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, tier.rimColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
      .testTag("bag_badge_card_${tier.badgeLevel}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      AsyncImage(
        model = badgeUrl,
        contentDescription = "LV.${tier.badgeLevel} बैज",
        modifier = Modifier
          .size(44.dp)
          .clip(CircleShape)
          .border(1.5.dp, SwarGold, CircleShape),
        contentScale = ContentScale.Crop,
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${tier.badgeLabel} • ${tier.titleHindi} बैज",
          style = MaterialTheme.typography.labelLarge,
          color = Color.White,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "अनलॉक ✓ • आपकी प्रोफ़ाइल पर सक्रिय है",
          style = MaterialTheme.typography.labelSmall,
          color = SwarMint,
        )
      }
    }
  }
}

@Composable
private fun BagLockedRewardCard(
  tier: LevelTierSpec,
  rewardTypeLabel: String,
  previewImageUrl: String,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color(0xFF181330),
    modifier = Modifier
      .fillMaxWidth()
      .alpha(0.76f)
      .border(1.dp, Color(0xFF2E2654), RoundedCornerShape(14.dp))
      .testTag("bag_locked_card_${tier.badgeLevel}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(42.dp)
          .clip(CircleShape)
          .background(Color(0xFF251E46)),
        contentAlignment = Alignment.Center,
      ) {
        if (previewImageUrl.isNotBlank()) {
          AsyncImage(
            model = previewImageUrl,
            contentDescription = null,
            modifier = Modifier
              .fillMaxSize()
              .alpha(0.45f),
            contentScale = ContentScale.Crop,
          )
        }
        Icon(Icons.Filled.Lock, contentDescription = "लॉक्ड", tint = SwarGold, modifier = Modifier.size(18.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${tier.badgeLabel} • $rewardTypeLabel",
          style = MaterialTheme.typography.labelLarge,
          color = Color(0xFFE0DAF8),
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "LV.${tier.minLevel} खुलने पर यह आइटम बैग में अनलॉक होगा",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFA7A0CE),
        )
      }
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
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = Color(0xFFB1AAD8),
      )
    }
  }
}
