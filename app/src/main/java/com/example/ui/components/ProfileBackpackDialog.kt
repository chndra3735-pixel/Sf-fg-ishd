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
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Favorite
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
import com.example.ui.util.EnhancedMediaImage
import com.example.data.model.CpLevelTierConfig
import com.example.data.model.CpLevelTierSpec
import com.example.data.model.EntryPattiCategory
import com.example.data.model.LevelTierConfig
import com.example.data.model.LevelTierSpec
import com.example.data.model.SvipSystem
import com.example.data.model.SvipTierConfig
import com.example.data.model.SwarUserIdentity
import com.example.data.model.UserLevelInfo
import com.example.ui.theme.SwarCoral
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarGold
import com.example.ui.theme.SwarMint

private data class BagVideoSelection(
  val category: EntryPattiCategory,
  val level: Int,
  val url: String,
)

private fun sanitizeNoLevelPrefix(text: String): String {
  return text
    .replace(Regex("""\s*\([Ll][Vv]\.\d+\)"""), "")
    .replace(Regex("""\b[Ll][Vv]\.\d+\s*•?\s*"""), "")
    .trim()
}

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
  svipLevel: Int = 0,
  svipConfigs: Map<Int, SvipTierConfig> = emptyMap(),
  cpLevel: Int = 0,
  cpLevelConfigs: Map<Int, CpLevelTierConfig> = emptyMap(),
  cpPartnerName: String = "",
  equippedCpFrameLevel: Long = -1L,
  equippedCpTypingLevel: Long = -1L,
  equippedCpEntryVideoLevel: Long = -1L,
  onEquipCpCosmetic: (
    cpFrameLevel: Long?,
    cpTypingLevel: Long?,
    cpEntryVideoLevel: Long?,
    cpCollisionLevel: Long?,
  ) -> Unit = { _, _, _, _ -> },
  onDismiss: () -> Unit,
) {
  val safeSvip = svipLevel.coerceIn(0, SvipSystem.MAX_SVIP_LEVEL)
  val safeCp = cpLevel.coerceIn(0, SwarUserIdentity.MAX_CP_LEVEL)

  val unlockedTiers = remember(levelInfo.level) {
    SwarUserIdentity.unlockedTiersForLevel(levelInfo.level)
  }
  val unlockedSvipLevels = remember(safeSvip) {
    if (safeSvip > 0) (safeSvip downTo 1).toList() else emptyList()
  }
  val unlockedSvipFrameLevels = remember(unlockedSvipLevels, svipConfigs) {
    unlockedSvipLevels.filter { svipConfigs[it]?.avatarFrameUrl?.isNotBlank() == true }
  }
  val unlockedSvipBadgeLevels = remember(unlockedSvipLevels, svipConfigs) {
    unlockedSvipLevels.filter { svipConfigs[it]?.badgeUrl?.isNotBlank() == true }
  }
  val unlockedCpTiers = remember(safeCp) {
    if (safeCp > 0) SwarUserIdentity.unlockedCpTiersForLevel(safeCp).asReversed() else emptyList()
  }

  // Strictly ONLY unlocked items across ALL categories (zero locked items, zero "LV." strings)
  val unlockedRocketFrameEntries = remember(awardedRocketFrames) {
    (5 downTo 1).mapNotNull { lvl ->
      val url = awardedRocketFrames[lvl.toString()]?.trim().orEmpty()
      if (url.isNotBlank()) lvl to url else null
    }
  }
  val unlockedCpFrameTiers = remember(unlockedCpTiers, cpLevelConfigs) {
    unlockedCpTiers.filter { cpLevelConfigs[it.cpLevel]?.avatarFrameUrl?.isNotBlank() == true }
  }
  val unlockedFrameTiers = remember(unlockedTiers, levelConfigs) {
    unlockedTiers.filter { levelConfigs[it.badgeLevel]?.avatarFrameUrl?.isNotBlank() == true }.asReversed()
  }

  // Every user unlocks built-in Entry Patti for ALL unlocked Level tiers + SVIP + CP
  val unlockedLevelEntryTiers = remember(unlockedTiers) {
    unlockedTiers.asReversed()
  }
  // Every user unlocks built-in Golden Typing Patti for ALL unlocked Level tiers + SVIP + CP
  val unlockedLevelTypingTiers = remember(unlockedTiers) {
    unlockedTiers.asReversed()
  }

  val unlockedBadgeTiers = remember(unlockedTiers, levelConfigs) {
    unlockedTiers.filter { levelConfigs[it.badgeLevel]?.profileBadgeUrl?.isNotBlank() == true }.asReversed()
  }
  val unlockedCpBadgeTiers = remember(unlockedCpTiers, cpLevelConfigs) {
    unlockedCpTiers.filter { cpLevelConfigs[it.cpLevel]?.badgeUrl?.isNotBlank() == true }
  }

  val totalFrameCount = unlockedSvipFrameLevels.size + unlockedRocketFrameEntries.size + unlockedCpFrameTiers.size + unlockedFrameTiers.size
  val totalEntryCount = unlockedSvipLevels.size + unlockedCpTiers.size + unlockedLevelEntryTiers.size
  val totalTypingCount = unlockedSvipLevels.size + unlockedCpTiers.size + unlockedLevelTypingTiers.size
  val totalBadgeCount = unlockedSvipBadgeLevels.size + unlockedBadgeTiers.size + unlockedCpBadgeTiers.size
  val totalUnlockedCount = totalFrameCount + totalEntryCount + totalTypingCount + totalBadgeCount

  val activeRocketFrameUrl = remember(awardedRocketFrames, equippedRocketFrameLevel) {
    SwarUserIdentity.resolvedRocketFrameUrl(awardedRocketFrames, equippedRocketFrameLevel)
  }
  val activeFrameUrl = remember(
    levelInfo.level,
    levelConfigs,
    equippedFrameLevel,
    safeCp,
    cpLevelConfigs,
    equippedCpFrameLevel,
    awardedRocketFrames,
    equippedRocketFrameLevel,
    safeSvip,
    svipConfigs,
  ) {
    SwarUserIdentity.resolvedCombinedFrameUrl(
      baseLevel = levelInfo.level,
      levelConfigs = levelConfigs,
      equippedFrameLevel = equippedFrameLevel,
      cpLevel = safeCp,
      cpLevelConfigs = cpLevelConfigs,
      equippedCpFrameLevel = equippedCpFrameLevel,
      awardedRocketFrames = awardedRocketFrames,
      equippedRocketFrameLevel = equippedRocketFrameLevel,
      svipLevel = safeSvip,
      svipConfigs = svipConfigs,
    )
  }
  val activeSvipBadgeUrl = remember(safeSvip, svipConfigs) {
    SwarUserIdentity.resolvedSvipBadgeUrl(safeSvip, svipConfigs)
  }

  val activeTypingAppearance = remember(
    levelInfo.level,
    safeSvip,
    safeCp,
    levelConfigs,
    cpLevelConfigs,
    equippedTypingLevel,
    equippedCpTypingLevel,
  ) {
    SwarUserIdentity.resolvedUniversalTypingAppearance(
      senderLevel = levelInfo.level,
      svipLevel = safeSvip,
      cpLevel = safeCp,
      levelConfigs = levelConfigs,
      cpLevelConfigs = cpLevelConfigs,
      equippedTypingLevel = equippedTypingLevel,
      equippedCpTypingLevel = equippedCpTypingLevel,
    )
  }
  val activeTypingUrl = activeTypingAppearance.bannerUrl

  val isEntryEnabled = remember(equippedEntryVideoLevel, safeCp, equippedCpEntryVideoLevel) {
    SwarUserIdentity.isUniversalEntryPattiEnabled(
      equippedEntryVideoLevel = equippedEntryVideoLevel,
      cpLevel = safeCp,
      equippedCpEntryVideoLevel = equippedCpEntryVideoLevel,
    )
  }
  val activeEntryAppearance = remember(
    levelInfo.level,
    safeSvip,
    safeCp,
    cpPartnerName,
    equippedEntryVideoLevel,
    equippedCpEntryVideoLevel,
    cpLevelConfigs,
  ) {
    val hasCustomCpVid = safeCp > 0 && cpLevelConfigs[safeCp]?.entryVideoUrl?.isNotBlank() == true
    SwarUserIdentity.resolvedUniversalEntryAppearance(
      senderLevel = levelInfo.level,
      svipLevel = safeSvip,
      cpLevel = safeCp,
      partnerName = cpPartnerName,
      equippedEntryVideoLevel = equippedEntryVideoLevel,
      equippedCpEntryVideoLevel = equippedCpEntryVideoLevel,
      hasCustomCpVideo = hasCustomCpVid,
    )
  }

  val activeLevelEntryMatch = remember(levelInfo.level, levelConfigs, equippedEntryVideoLevel) {
    SwarUserIdentity.resolvedEntryVideo(levelInfo.level, levelConfigs, equippedEntryVideoLevel)
  }
  val activeCpEntryMatch = remember(safeCp, cpLevelConfigs, equippedCpEntryVideoLevel) {
    if (safeCp > 0 && equippedCpEntryVideoLevel != 0L) {
      SwarUserIdentity.resolvedCpEntryVideo(safeCp, cpLevelConfigs, equippedCpEntryVideoLevel)
    } else null
  }

  var selectedBagTab by remember { mutableIntStateOf(0) }
  var previewVideoSelection by remember(
    equippedEntryVideoLevel,
    equippedCpEntryVideoLevel,
    activeEntryAppearance.category,
    activeEntryAppearance.displayLevel,
    levelConfigs,
    cpLevelConfigs,
  ) {
    val initial: BagVideoSelection? = when {
      !isEntryEnabled -> null
      activeEntryAppearance.category == EntryPattiCategory.CP -> {
        val url = cpLevelConfigs[activeEntryAppearance.displayLevel]?.entryVideoUrl?.trim().orEmpty()
          .ifBlank { activeCpEntryMatch?.second.orEmpty() }
        if (url.isNotBlank()) BagVideoSelection(EntryPattiCategory.CP, activeEntryAppearance.displayLevel, url) else null
      }
      activeEntryAppearance.category == EntryPattiCategory.LEVEL -> {
        val explicitLvl = activeEntryAppearance.displayLevel
        val url = levelConfigs[explicitLvl]?.entryVideoUrl?.trim().orEmpty()
          .ifBlank {
            if (equippedEntryVideoLevel > 0L) "" else activeLevelEntryMatch?.second.orEmpty()
          }
        if (url.isNotBlank()) BagVideoSelection(EntryPattiCategory.LEVEL, explicitLvl, url) else null
      }
      else -> null
    }
    mutableStateOf(initial)
  }
  var showVideoStage by remember(equippedEntryVideoLevel, equippedCpEntryVideoLevel) {
    mutableStateOf(
      (equippedEntryVideoLevel > 0L && SwarUserIdentity.decodeSvipBagChoice(equippedEntryVideoLevel) == null && levelConfigs[equippedEntryVideoLevel.toInt()]?.entryVideoUrl?.isNotBlank() == true) ||
        (equippedCpEntryVideoLevel > 0L && cpLevelConfigs[equippedCpEntryVideoLevel.toInt()]?.entryVideoUrl?.isNotBlank() == true)
    )
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = Color(0xFF100C22),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .widthIn(max = 740.dp)
        .fillMaxHeight(0.92f)
        .border(1.4.dp, Brush.linearGradient(listOf(SwarGold.copy(alpha = 0.7f), Color(0xFF5D46B8), SwarCyan.copy(alpha = 0.6f))), RoundedCornerShape(24.dp))
        .testTag("profile_backpack_dialog"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // 1. Pinned Imperial Header (Zero level text shown inside Bag)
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
                .size(42.dp)
                .clip(CircleShape)
                .background(
                  Brush.linearGradient(listOf(Color(0xFFFFD54F), Color(0xFF8E54E9), Color(0xFF29B6F6)))
                )
                .border(1.2.dp, Color(0xFFFFF5CC), CircleShape),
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
                text = "कैटेगरी के हिसाब से एंट्री पट्टी, टाइपिंग पट्टी व फ्रेम चुनें — क्लिक करते ही सक्रिय ✓",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFC5BEEE),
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

        // 2. Pinned Live Showcase Stage (Frames + Live Entry Patti / Video + Live Typing Patti)
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color(0xFF1A1438),
          modifier = Modifier
            .fillMaxWidth()
            .border(
              width = 1.2.dp,
              brush = Brush.horizontalGradient(
                listOf(SwarGold.copy(alpha = 0.65f), Color(0xFFFF7EB6).copy(alpha = 0.55f), SwarCyan.copy(alpha = 0.65f))
              ),
              shape = RoundedCornerShape(18.dp),
            )
            .testTag("bag_live_showcase_stage"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FramedUserAvatar(
                url = sampleAvatarUrl,
                name = sampleDisplayName,
                avatarSize = 40.dp,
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
                  Text(
                    text = sampleDisplayName.ifBlank { "मेरा शाही स्टाइल" },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  if (safeSvip > 0) {
                    SvipBadgePill(
                      svipLevel = safeSvip,
                      badgeUrl = activeSvipBadgeUrl,
                    )
                  }
                }
                val hasActiveFrame = activeFrameUrl.isNotBlank() &&
                  (activeRocketFrameUrl.isNotBlank() || equippedFrameLevel != 0L || (safeCp > 0 && equippedCpFrameLevel != 0L))
                val activeEntryStatusLabel = when {
                  !isEntryEnabled -> "एंट्री: बंद"
                  activeEntryAppearance.category == EntryPattiCategory.SVIP -> "एंट्री: SVIP ${activeEntryAppearance.displayLevel} ✓"
                  activeEntryAppearance.category == EntryPattiCategory.CP -> "एंट्री: क जोड़ी ✓"
                  else -> "एंट्री: शाही सक्रिय ✓"
                }
                val activeTypingStatusLabel = when {
                  activeTypingUrl.isBlank() -> "पट्टी: सादा"
                  SwarUserIdentity.builtinSvipTypingLevelFromUrl(activeTypingUrl) != null ->
                    "पट्टी: SVIP ${SwarUserIdentity.builtinSvipTypingLevelFromUrl(activeTypingUrl)} ✓"
                  SwarUserIdentity.builtinCpTypingLevelFromUrl(activeTypingUrl) != null -> "पट्टी: क जोड़ी ✓"
                  else -> "पट्टी: गोल्डन सक्रिय ✓"
                }
                Text(
                  text = buildString {
                    append(if (!hasActiveFrame) "फ्रेम: सादा" else "फ्रेम: सक्रिय ✓")
                    append(" • ")
                    append(activeEntryStatusLabel)
                    append(" • ")
                    append(activeTypingStatusLabel)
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
                  previewVideoSelection = null
                  showVideoStage = false
                  onEquipCosmetic(0L, 0L, 0L)
                  if (safeCp > 0) onEquipCpCosmetic(0L, 0L, 0L, null)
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

            // Always-Visible Compact Entry Patti Live Stage (No click/tab required)
            val activePreviewSelection = previewVideoSelection
            val showEntryLiveBanner = isEntryEnabled
            AnimatedVisibility(
              visible = showEntryLiveBanner,
              enter = fadeIn() + expandVertically(),
              exit = fadeOut() + shrinkVertically(),
            ) {
              Box(modifier = Modifier.testTag("bag_live_entry_stage")) {
                if (showVideoStage && activePreviewSelection != null && activePreviewSelection.url.isNotBlank()) {
                  LevelEntryVideoPreviewBox(
                    videoSource = activePreviewSelection.url,
                    entryLevel = activePreviewSelection.level,
                    senderName = sampleDisplayName,
                    senderAvatarUrl = sampleAvatarUrl,
                    frameUrl = activeFrameUrl,
                    isMuted = isEntryVideoMuted,
                    onToggleMute = onToggleEntryVideoMuted,
                    showLevelCrest = false,
                    entryCategory = activePreviewSelection.category,
                    svipLevel = if (activePreviewSelection.category == EntryPattiCategory.SVIP) activePreviewSelection.level else 0,
                    cpLevel = if (activePreviewSelection.category == EntryPattiCategory.CP) activePreviewSelection.level else 0,
                    partnerName = cpPartnerName,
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
                      text = "वीडियो छुपाएं ✕",
                      color = Color.White,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                  }
                } else {
                  RoyalGoldenEntryBanner(
                    senderName = sampleDisplayName.ifBlank { "शाही सदस्य" },
                    senderAvatarUrl = sampleAvatarUrl,
                    entryLevel = activeEntryAppearance.displayLevel,
                    frameUrl = activeFrameUrl,
                    compact = true,
                    showLevelCrest = false,
                    entryCategory = activeEntryAppearance.category,
                    svipLevel = activeEntryAppearance.svipLevel,
                    cpLevel = activeEntryAppearance.cpLevel,
                    userBaseLevel = activeEntryAppearance.userBaseLevel,
                    partnerName = activeEntryAppearance.partnerName,
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
              }
            }

            // Always-Visible Compact Typing Patti Live Stage (No click/tab required)
            AnimatedVisibility(
              visible = activeTypingUrl.isNotBlank(),
              enter = fadeIn() + expandVertically(),
              exit = fadeOut() + shrinkVertically(),
            ) {
              Box(modifier = Modifier.testTag("bag_live_typing_stage")) {
                TypingBannerChatBubble(
                  senderName = sampleDisplayName.ifBlank { "Swar" },
                  messageText = "पहनी हुई गोल्डन टाइपिंग पट्टी लाइव चल रही है ✨",
                  badgeTag = "★",
                  bannerUrl = activeTypingUrl,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }
        }

        // 3. Category Tabs (Frames, Entry Patti, Typing Patti, All Categories)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          BagCategoryTabPill(
            title = "👑 फ्रेम ($totalFrameCount)",
            selected = selectedBagTab == 0,
            accentColor = SwarGold,
            onClick = { selectedBagTab = 0 },
            modifier = Modifier
              .weight(1f)
              .testTag("bag_tab_frames"),
          )
          BagCategoryTabPill(
            title = "🎬 एंट्री ($totalEntryCount)",
            selected = selectedBagTab == 1,
            accentColor = SwarCyan,
            onClick = { selectedBagTab = 1 },
            modifier = Modifier
              .weight(1f)
              .testTag("bag_tab_entries"),
          )
          BagCategoryTabPill(
            title = "💬 पट्टी ($totalTypingCount)",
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

        // 4. Category-Wise Items Grid (All Unlocked Categories, One-Tap Wear/Switch)
        LazyVerticalGrid(
          columns = GridCells.Fixed(3),
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .testTag("bag_items_lazy_list"),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = PaddingValues(bottom = 10.dp),
        ) {
          when (selectedBagTab) {
            0 -> {
              item(key = "frame_quick_mode", span = { GridItemSpan(3) }) {
                BagQuickModeRow(
                  plainLabel = "सादा (कोई फ्रेम नहीं)",
                  isPlainSelected = equippedFrameLevel == 0L && equippedRocketFrameLevel == 0L && (safeCp <= 0 || equippedCpFrameLevel == 0L),
                  onPlainClick = {
                    if (equippedRocketFrameLevel > 0L) onEquipRocketFrame(0L)
                    onEquipCosmetic(0L, null, null)
                    if (safeCp > 0) onEquipCpCosmetic(0L, null, null, null)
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
              if (totalFrameCount == 0) {
                item(key = "frame_empty", span = { GridItemSpan(3) }) {
                  BagEmptyCategoryCard(
                    icon = Icons.Filled.Style,
                    title = "बैग में अभी कोई फ्रेम नहीं है",
                    subtitle = "नए रॉकेट, क (CP) व स्तर फ्रेम मिलने पर वे सभी कैटेगरी के हिसाब से यहाँ दिखेंगे।",
                  )
                }
              } else {
                if (unlockedSvipFrameLevels.isNotEmpty()) {
                  item(key = "svip_frames_hdr", span = { GridItemSpan(3) }) {
                    BagCategoryBannerHeader(
                      title = "👑 SVIP रॉयल फ्रेम (${unlockedSvipFrameLevels.size})",
                      accent = Color(0xFFFFD54F),
                    )
                  }
                  items(unlockedSvipFrameLevels, key = { "svip_frame_$it" }) { svipLvl ->
                    val frameUrl = svipConfigs[svipLvl]?.avatarFrameUrl?.trim().orEmpty()
                    val encodedChoice = SwarUserIdentity.encodeSvipBagChoice(svipLvl)
                    val isWorn = activeRocketFrameUrl.isBlank() &&
                      (safeCp <= 0 || equippedCpFrameLevel <= 0L) &&
                      equippedFrameLevel == encodedChoice
                    val isActive = activeRocketFrameUrl.isBlank() && activeFrameUrl == frameUrl && frameUrl.isNotBlank()
                    BagSvipFrameGridTile(
                      svipLevel = svipLvl,
                      frameUrl = frameUrl,
                      sampleAvatarUrl = sampleAvatarUrl,
                      sampleDisplayName = sampleDisplayName,
                      isExplicitlyWorn = isWorn,
                      isCurrentlyActive = isActive,
                      onWearOrRemove = {
                        if (isWorn) onEquipCosmetic(0L, null, null)
                        else onEquipCosmetic(encodedChoice, null, null)
                      },
                    )
                  }
                }
                if (unlockedRocketFrameEntries.isNotEmpty()) {
                  item(key = "rocket_frames_hdr", span = { GridItemSpan(3) }) {
                    BagCategoryBannerHeader(
                      title = "🚀 रॉकेट विजेता कैटेगरी (${unlockedRocketFrameEntries.size})",
                      accent = SwarGold,
                    )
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
                if (unlockedCpFrameTiers.isNotEmpty()) {
                  item(key = "cp_frames_hdr", span = { GridItemSpan(3) }) {
                    BagCategoryBannerHeader(
                      title = "💞 क (CP) कपल फ्रेम (${unlockedCpFrameTiers.size})",
                      accent = Color(0xFFFF7EB6),
                    )
                  }
                  items(unlockedCpFrameTiers, key = { "cp_frame_${it.cpLevel}" }) { cpSpec ->
                    val frameUrl = cpLevelConfigs[cpSpec.cpLevel]?.avatarFrameUrl.orEmpty()
                    val isWorn = activeRocketFrameUrl.isBlank() && equippedCpFrameLevel == cpSpec.cpLevel.toLong()
                    val isActive = activeRocketFrameUrl.isBlank() && activeFrameUrl == frameUrl && frameUrl.isNotBlank()
                    BagCpFrameGridTile(
                      cpSpec = cpSpec,
                      frameUrl = frameUrl,
                      sampleAvatarUrl = sampleAvatarUrl,
                      sampleDisplayName = sampleDisplayName,
                      isExplicitlyWorn = isWorn,
                      isCurrentlyActive = isActive,
                      onWearOrRemove = {
                        if (isWorn) {
                          onEquipCpCosmetic(0L, null, null, null)
                        } else {
                          onEquipCpCosmetic(cpSpec.cpLevel.toLong(), null, null, null)
                        }
                      },
                    )
                  }
                }
                if (unlockedFrameTiers.isNotEmpty()) {
                  item(key = "level_frames_hdr", span = { GridItemSpan(3) }) {
                    BagCategoryBannerHeader(
                      title = "👑 स्तर एनीमेशन फ्रेम (${unlockedFrameTiers.size})",
                      accent = SwarCyan,
                    )
                  }
                  items(unlockedFrameTiers, key = { "frame_${it.badgeLevel}" }) { tier ->
                    val frameUrl = levelConfigs[tier.badgeLevel]?.avatarFrameUrl.orEmpty()
                    val isExplicitlyWorn = activeRocketFrameUrl.isBlank() &&
                      (safeCp <= 0 || equippedCpFrameLevel <= 0L) &&
                      equippedFrameLevel == tier.badgeLevel.toLong()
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
            }

            1 -> {
              item(key = "entry_quick_mode", span = { GridItemSpan(3) }) {
                BagQuickModeRow(
                  plainLabel = "बंद (सादा प्रवेश)",
                  isPlainSelected = !isEntryEnabled,
                  onPlainClick = {
                    previewVideoSelection = null
                    showVideoStage = false
                    onEquipCosmetic(null, null, 0L)
                    if (safeCp > 0) onEquipCpCosmetic(null, null, 0L, null)
                  },
                  plainTag = "bag_entry_plain_btn",
                  autoLabel = "ऑटो (सर्वोच्च)",
                  isAutoSelected = isEntryEnabled && equippedEntryVideoLevel < 0L && (safeCp <= 0 || equippedCpEntryVideoLevel < 0L),
                  onAutoClick = {
                    onEquipCosmetic(null, null, -1L)
                    val topVid = SwarUserIdentity.highestUnlockedEntryVideo(levelInfo.level, levelConfigs)
                    if (topVid != null) {
                      previewVideoSelection = BagVideoSelection(EntryPattiCategory.LEVEL, topVid.first.badgeLevel, topVid.second)
                      showVideoStage = true
                    } else {
                      previewVideoSelection = null
                      showVideoStage = false
                    }
                  },
                  autoTag = "bag_entry_auto_btn",
                )
              }

              // Category 1: SVIP Entry Pattis
              if (unlockedSvipLevels.isNotEmpty()) {
                item(key = "entry_svip_hdr", span = { GridItemSpan(3) }) {
                  BagCategoryBannerHeader(
                    title = "👑 SVIP डायमंड शाही एंट्री पट्टी (${unlockedSvipLevels.size})",
                    accent = Color(0xFFFFD54F),
                  )
                }
                items(
                  items = unlockedSvipLevels,
                  key = { "svip_entry_$it" },
                  span = { GridItemSpan(3) },
                ) { svipLvl ->
                  val svipSpec = SvipSystem.tierForLevel(svipLvl)
                  val encodedChoice = SwarUserIdentity.encodeSvipBagChoice(svipLvl)
                  val isExplicitlyWorn = (safeCp <= 0 || equippedCpEntryVideoLevel <= 0L) &&
                    equippedEntryVideoLevel == encodedChoice
                  val isActive = isEntryEnabled &&
                    activeEntryAppearance.category == EntryPattiCategory.SVIP &&
                    activeEntryAppearance.displayLevel == svipLvl
                  BagUniversalEntryShowcaseCard(
                    title = "SVIP $svipLvl • ${svipSpec.titleHindi}",
                    categoryBadge = "VIP शाही मॉडल",
                    accentColor = svipSpec.shieldPrimary,
                    sampleAvatarUrl = sampleAvatarUrl,
                    sampleDisplayName = sampleDisplayName,
                    activeFrameUrl = activeFrameUrl,
                    entryCategory = EntryPattiCategory.SVIP,
                    entryLevel = svipLvl,
                    svipLevel = svipLvl,
                    cpLevel = 0,
                    userBaseLevel = levelInfo.level,
                    partnerName = "",
                    hasVideo = false,
                    isExplicitlyWorn = isExplicitlyWorn,
                    isCurrentlyActive = isActive,
                    cardTag = "bag_svip_entry_card_$svipLvl",
                    wearTag = "bag_wear_svip_entry_$svipLvl",
                    playTag = null,
                    onPlayPreview = null,
                    onWearOrRemove = {
                      previewVideoSelection = null
                      showVideoStage = false
                      if (isExplicitlyWorn) {
                        onEquipCosmetic(null, null, 0L)
                      } else {
                        onEquipCosmetic(null, null, encodedChoice)
                      }
                    },
                  )
                }
              }

              // Category 2: CP ("क") Entry Pattis
              if (unlockedCpTiers.isNotEmpty()) {
                item(key = "entry_cp_hdr", span = { GridItemSpan(3) }) {
                  BagCategoryBannerHeader(
                    title = "💞 क (CP) कपल प्रेम एंट्री पट्टी (${unlockedCpTiers.size})",
                    accent = Color(0xFFFF7EB6),
                  )
                }
                items(
                  items = unlockedCpTiers,
                  key = { "cp_entry_${it.cpLevel}" },
                  span = { GridItemSpan(3) },
                ) { cpSpec ->
                  val vidUrl = cpLevelConfigs[cpSpec.cpLevel]?.entryVideoUrl?.trim().orEmpty()
                  val isExplicitlyWorn = equippedCpEntryVideoLevel == cpSpec.cpLevel.toLong()
                  val isActive = isEntryEnabled &&
                    activeEntryAppearance.category == EntryPattiCategory.CP &&
                    activeEntryAppearance.displayLevel == cpSpec.cpLevel
                  BagUniversalEntryShowcaseCard(
                    title = "क जोड़ी • ${cpSpec.titleHindi}",
                    categoryBadge = "कपल एंट्री मॉडल",
                    accentColor = cpSpec.primaryColor,
                    sampleAvatarUrl = sampleAvatarUrl,
                    sampleDisplayName = sampleDisplayName,
                    activeFrameUrl = activeFrameUrl,
                    entryCategory = EntryPattiCategory.CP,
                    entryLevel = cpSpec.cpLevel,
                    svipLevel = 0,
                    cpLevel = cpSpec.cpLevel,
                    userBaseLevel = levelInfo.level,
                    partnerName = cpPartnerName,
                    hasVideo = vidUrl.isNotBlank(),
                    isExplicitlyWorn = isExplicitlyWorn,
                    isCurrentlyActive = isActive,
                    cardTag = "bag_cp_entry_card_${cpSpec.cpLevel}",
                    wearTag = "bag_wear_cp_entry_${cpSpec.cpLevel}",
                    playTag = if (vidUrl.isNotBlank()) "bag_play_cp_entry_${cpSpec.cpLevel}" else null,
                    onPlayPreview = if (vidUrl.isNotBlank()) {
                      {
                        previewVideoSelection = BagVideoSelection(EntryPattiCategory.CP, cpSpec.cpLevel, vidUrl)
                        showVideoStage = true
                      }
                    } else null,
                    onWearOrRemove = {
                      if (isExplicitlyWorn) {
                        if (previewVideoSelection?.category == EntryPattiCategory.CP && previewVideoSelection?.level == cpSpec.cpLevel) {
                          previewVideoSelection = null
                          showVideoStage = false
                        }
                        onEquipCpCosmetic(null, null, 0L, null)
                      } else {
                        if (vidUrl.isNotBlank()) {
                          previewVideoSelection = BagVideoSelection(EntryPattiCategory.CP, cpSpec.cpLevel, vidUrl)
                          showVideoStage = true
                        } else {
                          previewVideoSelection = null
                          showVideoStage = false
                        }
                        onEquipCpCosmetic(null, null, cpSpec.cpLevel.toLong(), null)
                      }
                    },
                  )
                }
              }

              // Category 3: Level 1..120 Built-In + Uploaded Entry Pattis
              item(key = "entry_level_hdr", span = { GridItemSpan(3) }) {
                BagCategoryBannerHeader(
                  title = "⚡ स्तर शाही एंट्री पट्टी (${unlockedLevelEntryTiers.size})",
                  accent = SwarCyan,
                )
              }
              items(
                items = unlockedLevelEntryTiers,
                key = { "entry_${it.badgeLevel}" },
                span = { GridItemSpan(3) },
              ) { tier ->
                val vidUrl = levelConfigs[tier.badgeLevel]?.entryVideoUrl?.trim().orEmpty()
                val isExplicitlyWorn = (safeCp <= 0 || equippedCpEntryVideoLevel <= 0L) &&
                  equippedEntryVideoLevel == tier.badgeLevel.toLong()
                val isActive = isEntryEnabled &&
                  activeEntryAppearance.category == EntryPattiCategory.LEVEL &&
                  (activeEntryAppearance.displayLevel == tier.badgeLevel ||
                    (equippedEntryVideoLevel < 0L && activeLevelEntryMatch?.first?.badgeLevel == tier.badgeLevel))
                BagUniversalEntryShowcaseCard(
                  title = "${tier.titleHindi} एंट्री पट्टी",
                  categoryBadge = if (vidUrl.isNotBlank()) "वीडियो + शाही पट्टी" else "शाही स्तर मॉडल",
                  accentColor = tier.rimColor,
                  sampleAvatarUrl = sampleAvatarUrl,
                  sampleDisplayName = sampleDisplayName,
                  activeFrameUrl = activeFrameUrl,
                  entryCategory = EntryPattiCategory.LEVEL,
                  entryLevel = tier.badgeLevel,
                  svipLevel = 0,
                  cpLevel = 0,
                  userBaseLevel = tier.badgeLevel,
                  partnerName = "",
                  hasVideo = vidUrl.isNotBlank(),
                  isExplicitlyWorn = isExplicitlyWorn,
                  isCurrentlyActive = isActive,
                  cardTag = "bag_entry_card_${tier.badgeLevel}",
                  wearTag = "bag_wear_entry_${tier.badgeLevel}",
                  playTag = if (vidUrl.isNotBlank()) "bag_play_entry_${tier.badgeLevel}" else null,
                  onPlayPreview = if (vidUrl.isNotBlank()) {
                    {
                      previewVideoSelection = BagVideoSelection(EntryPattiCategory.LEVEL, tier.badgeLevel, vidUrl)
                      showVideoStage = true
                    }
                  } else null,
                  onWearOrRemove = {
                    if (isExplicitlyWorn) {
                      if (previewVideoSelection?.category == EntryPattiCategory.LEVEL && previewVideoSelection?.level == tier.badgeLevel) {
                        previewVideoSelection = null
                        showVideoStage = false
                      }
                      onEquipCosmetic(null, null, 0L)
                    } else {
                      if (vidUrl.isNotBlank()) {
                        previewVideoSelection = BagVideoSelection(EntryPattiCategory.LEVEL, tier.badgeLevel, vidUrl)
                        showVideoStage = true
                      } else {
                        previewVideoSelection = null
                        showVideoStage = false
                      }
                      onEquipCosmetic(null, null, tier.badgeLevel.toLong())
                    }
                  },
                )
              }
            }

            2 -> {
              item(key = "typing_quick_mode", span = { GridItemSpan(3) }) {
                BagQuickModeRow(
                  plainLabel = "सादा चैट बबल",
                  isPlainSelected = activeTypingUrl.isBlank(),
                  onPlainClick = {
                    onEquipCosmetic(null, 0L, null)
                    if (safeCp > 0) onEquipCpCosmetic(null, 0L, null, null)
                  },
                  plainTag = "bag_typing_plain_btn",
                  autoLabel = "ऑटो (सर्वोच्च)",
                  isAutoSelected = equippedTypingLevel < 0L && (safeCp <= 0 || equippedCpTypingLevel < 0L),
                  onAutoClick = { onEquipCosmetic(null, -1L, null) },
                  autoTag = "bag_typing_auto_btn",
                )
              }

              // Category 1: SVIP Typing Pattis
              if (unlockedSvipLevels.isNotEmpty()) {
                item(key = "typing_svip_hdr", span = { GridItemSpan(3) }) {
                  BagCategoryBannerHeader(
                    title = "👑 SVIP गोल्डन टाइपिंग पट्टी (${unlockedSvipLevels.size})",
                    accent = Color(0xFFFFD54F),
                  )
                }
                items(
                  items = unlockedSvipLevels,
                  key = { "svip_typing_$it" },
                  span = { GridItemSpan(3) },
                ) { svipLvl ->
                  val bannerUrl = SwarUserIdentity.builtinSvipTypingBannerUrl(svipLvl)
                  val encodedChoice = SwarUserIdentity.encodeSvipBagChoice(svipLvl)
                  val isExplicitlyWorn = (safeCp <= 0 || equippedCpTypingLevel <= 0L) &&
                    equippedTypingLevel == encodedChoice
                  val isCurrentlyActive = activeTypingUrl == bannerUrl
                  BagTypingBannerCard(
                    title = sanitizeNoLevelPrefix(SwarUserIdentity.typingBoxThemeTitle(bannerUrl)),
                    categoryLabel = "SVIP शाही बॉक्स",
                    bannerUrl = bannerUrl,
                    sampleDisplayName = sampleDisplayName,
                    isExplicitlyWorn = isExplicitlyWorn,
                    isCurrentlyActive = isCurrentlyActive,
                    cardTag = "bag_svip_typing_card_$svipLvl",
                    wearTag = "bag_wear_svip_typing_$svipLvl",
                    onWearOrRemove = {
                      if (isExplicitlyWorn) {
                        onEquipCosmetic(null, 0L, null)
                      } else {
                        onEquipCosmetic(null, encodedChoice, null)
                      }
                    },
                  )
                }
              }

              // Category 2: CP ("क") Typing Pattis
              if (unlockedCpTiers.isNotEmpty()) {
                item(key = "typing_cp_hdr", span = { GridItemSpan(3) }) {
                  BagCategoryBannerHeader(
                    title = "💞 क (CP) गोल्डन टाइपिंग पट्टी (${unlockedCpTiers.size})",
                    accent = Color(0xFFFF7EB6),
                  )
                }
                items(
                  items = unlockedCpTiers,
                  key = { "cp_typing_${it.cpLevel}" },
                  span = { GridItemSpan(3) },
                ) { cpSpec ->
                  val customUrl = cpLevelConfigs[cpSpec.cpLevel]?.typingBannerUrl?.trim().orEmpty()
                  val bannerUrl = customUrl.ifBlank { SwarUserIdentity.builtinCpTypingBannerUrl(cpSpec.cpLevel) }
                  val isExplicitlyWorn = equippedCpTypingLevel == cpSpec.cpLevel.toLong()
                  val isCurrentlyActive = activeTypingUrl == bannerUrl
                  BagTypingBannerCard(
                    title = "क जोड़ी • ${cpSpec.titleHindi}",
                    categoryLabel = "कपल गोल्डन बॉक्स",
                    bannerUrl = bannerUrl,
                    sampleDisplayName = sampleDisplayName,
                    isExplicitlyWorn = isExplicitlyWorn,
                    isCurrentlyActive = isCurrentlyActive,
                    cardTag = "bag_cp_typing_card_${cpSpec.cpLevel}",
                    wearTag = "bag_wear_cp_typing_${cpSpec.cpLevel}",
                    onWearOrRemove = {
                      if (isExplicitlyWorn) {
                        onEquipCpCosmetic(null, 0L, null, null)
                      } else {
                        onEquipCpCosmetic(null, cpSpec.cpLevel.toLong(), null, null)
                      }
                    },
                  )
                }
              }

              // Category 3: All Unlocked Level Typing Pattis
              item(key = "typing_level_hdr", span = { GridItemSpan(3) }) {
                BagCategoryBannerHeader(
                  title = "⚡ स्तर गोल्डन टाइपिंग पट्टी (${unlockedLevelTypingTiers.size})",
                  accent = SwarMint,
                )
              }
              items(
                items = unlockedLevelTypingTiers,
                key = { "typing_${it.badgeLevel}" },
                span = { GridItemSpan(3) },
              ) { tier ->
                val bannerUrl = SwarUserIdentity.effectiveBagLevelTypingBannerUrl(tier.badgeLevel, levelConfigs)
                val isExplicitlyWorn = (safeCp <= 0 || equippedCpTypingLevel <= 0L) &&
                  equippedTypingLevel == tier.badgeLevel.toLong()
                val isCurrentlyActive = activeTypingUrl == bannerUrl && activeTypingUrl.isNotBlank()
                BagTypingBannerCard(
                  title = "${tier.titleHindi} गोल्डन बॉक्स",
                  categoryLabel = "स्तर प्रीमियम बॉक्स",
                  bannerUrl = bannerUrl,
                  sampleDisplayName = sampleDisplayName,
                  isExplicitlyWorn = isExplicitlyWorn,
                  isCurrentlyActive = isCurrentlyActive,
                  cardTag = "bag_typing_card_${tier.badgeLevel}",
                  wearTag = "bag_wear_typing_${tier.badgeLevel}",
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

            else -> {
              // Tab 3: ALL categories neatly separated
              if (unlockedRocketFrameEntries.isNotEmpty()) {
                item(key = "all_rocket_frames_hdr", span = { GridItemSpan(3) }) {
                  BagCategoryBannerHeader("🚀 रॉकेट विजेता फ्रेम (${unlockedRocketFrameEntries.size})", SwarGold)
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
              if (unlockedSvipFrameLevels.isNotEmpty()) {
                item(key = "all_svip_frames_hdr", span = { GridItemSpan(3) }) {
                  BagCategoryBannerHeader("👑 SVIP रॉयल फ्रेम (${unlockedSvipFrameLevels.size})", Color(0xFFFFD54F))
                }
                items(unlockedSvipFrameLevels, key = { "all_svip_frame_$it" }) { svipLvl ->
                  val frameUrl = svipConfigs[svipLvl]?.avatarFrameUrl?.trim().orEmpty()
                  val encodedChoice = SwarUserIdentity.encodeSvipBagChoice(svipLvl)
                  val isWorn = activeRocketFrameUrl.isBlank() &&
                    (safeCp <= 0 || equippedCpFrameLevel <= 0L) &&
                    equippedFrameLevel == encodedChoice
                  val isActive = activeRocketFrameUrl.isBlank() && activeFrameUrl == frameUrl && frameUrl.isNotBlank()
                  BagSvipFrameGridTile(
                    svipLevel = svipLvl,
                    frameUrl = frameUrl,
                    sampleAvatarUrl = sampleAvatarUrl,
                    sampleDisplayName = sampleDisplayName,
                    isExplicitlyWorn = isWorn,
                    isCurrentlyActive = isActive,
                    onWearOrRemove = {
                      if (isWorn) onEquipCosmetic(0L, null, null)
                      else onEquipCosmetic(encodedChoice, null, null)
                    },
                  )
                }
              }
              if (unlockedCpFrameTiers.isNotEmpty()) {
                item(key = "all_cp_frames_hdr", span = { GridItemSpan(3) }) {
                  BagCategoryBannerHeader("💞 क (CP) फ्रेम (${unlockedCpFrameTiers.size})", Color(0xFFFF7EB6))
                }
                items(unlockedCpFrameTiers, key = { "all_cp_frame_${it.cpLevel}" }) { cpSpec ->
                  val frameUrl = cpLevelConfigs[cpSpec.cpLevel]?.avatarFrameUrl.orEmpty()
                  val isWorn = activeRocketFrameUrl.isBlank() && equippedCpFrameLevel == cpSpec.cpLevel.toLong()
                  val isActive = activeRocketFrameUrl.isBlank() && activeFrameUrl == frameUrl && frameUrl.isNotBlank()
                  BagCpFrameGridTile(
                    cpSpec = cpSpec,
                    frameUrl = frameUrl,
                    sampleAvatarUrl = sampleAvatarUrl,
                    sampleDisplayName = sampleDisplayName,
                    isExplicitlyWorn = isWorn,
                    isCurrentlyActive = isActive,
                    onWearOrRemove = {
                      if (isWorn) onEquipCpCosmetic(0L, null, null, null)
                      else onEquipCpCosmetic(cpSpec.cpLevel.toLong(), null, null, null)
                    },
                  )
                }
              }
              if (unlockedFrameTiers.isNotEmpty()) {
                item(key = "all_frames_hdr", span = { GridItemSpan(3) }) {
                  BagCategoryBannerHeader("👑 स्तर एनीमेशन फ्रेम (${unlockedFrameTiers.size})", SwarCyan)
                }
                items(unlockedFrameTiers, key = { "all_frame_${it.badgeLevel}" }) { tier ->
                  val frameUrl = levelConfigs[tier.badgeLevel]?.avatarFrameUrl.orEmpty()
                  val isExplicitlyWorn = activeRocketFrameUrl.isBlank() &&
                    (safeCp <= 0 || equippedCpFrameLevel <= 0L) &&
                    equippedFrameLevel == tier.badgeLevel.toLong()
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
              if (unlockedSvipLevels.isNotEmpty()) {
                item(key = "all_svip_entries_hdr", span = { GridItemSpan(3) }) {
                  BagCategoryBannerHeader("👑 SVIP शाही एंट्री पट्टी (${unlockedSvipLevels.size})", Color(0xFFFFD54F))
                }
                items(unlockedSvipLevels, key = { "all_svip_entry_$it" }, span = { GridItemSpan(3) }) { svipLvl ->
                  val svipSpec = SvipSystem.tierForLevel(svipLvl)
                  val encodedChoice = SwarUserIdentity.encodeSvipBagChoice(svipLvl)
                  val isExplicitlyWorn = (safeCp <= 0 || equippedCpEntryVideoLevel <= 0L) && equippedEntryVideoLevel == encodedChoice
                  BagUniversalEntryShowcaseCard(
                    title = "SVIP $svipLvl • ${svipSpec.titleHindi}",
                    categoryBadge = "VIP शाही मॉडल",
                    accentColor = svipSpec.shieldPrimary,
                    sampleAvatarUrl = sampleAvatarUrl,
                    sampleDisplayName = sampleDisplayName,
                    activeFrameUrl = activeFrameUrl,
                    entryCategory = EntryPattiCategory.SVIP,
                    entryLevel = svipLvl,
                    svipLevel = svipLvl,
                    cpLevel = 0,
                    userBaseLevel = levelInfo.level,
                    partnerName = "",
                    hasVideo = false,
                    isExplicitlyWorn = isExplicitlyWorn,
                    isCurrentlyActive = isEntryEnabled && activeEntryAppearance.category == EntryPattiCategory.SVIP && activeEntryAppearance.displayLevel == svipLvl,
                    cardTag = "bag_all_svip_entry_card_$svipLvl",
                    wearTag = "bag_all_wear_svip_entry_$svipLvl",
                    playTag = null,
                    onPlayPreview = null,
                    onWearOrRemove = {
                      previewVideoSelection = null
                      showVideoStage = false
                      if (isExplicitlyWorn) onEquipCosmetic(null, null, 0L)
                      else onEquipCosmetic(null, null, encodedChoice)
                    },
                  )
                }
              }
              if (unlockedCpTiers.isNotEmpty()) {
                item(key = "all_cp_entries_hdr", span = { GridItemSpan(3) }) {
                  BagCategoryBannerHeader("💞 क (CP) प्रेम एंट्री पट्टी (${unlockedCpTiers.size})", Color(0xFFFF7EB6))
                }
                items(unlockedCpTiers, key = { "all_cp_entry_${it.cpLevel}" }, span = { GridItemSpan(3) }) { cpSpec ->
                  val vidUrl = cpLevelConfigs[cpSpec.cpLevel]?.entryVideoUrl?.trim().orEmpty()
                  val isExplicitlyWorn = equippedCpEntryVideoLevel == cpSpec.cpLevel.toLong()
                  BagUniversalEntryShowcaseCard(
                    title = "क जोड़ी • ${cpSpec.titleHindi}",
                    categoryBadge = "कपल एंट्री मॉडल",
                    accentColor = cpSpec.primaryColor,
                    sampleAvatarUrl = sampleAvatarUrl,
                    sampleDisplayName = sampleDisplayName,
                    activeFrameUrl = activeFrameUrl,
                    entryCategory = EntryPattiCategory.CP,
                    entryLevel = cpSpec.cpLevel,
                    svipLevel = 0,
                    cpLevel = cpSpec.cpLevel,
                    userBaseLevel = levelInfo.level,
                    partnerName = cpPartnerName,
                    hasVideo = vidUrl.isNotBlank(),
                    isExplicitlyWorn = isExplicitlyWorn,
                    isCurrentlyActive = isEntryEnabled && activeEntryAppearance.category == EntryPattiCategory.CP && activeEntryAppearance.displayLevel == cpSpec.cpLevel,
                    cardTag = "bag_all_cp_entry_card_${cpSpec.cpLevel}",
                    wearTag = "bag_all_wear_cp_entry_${cpSpec.cpLevel}",
                    playTag = null,
                    onPlayPreview = null,
                    onWearOrRemove = {
                      if (isExplicitlyWorn) onEquipCpCosmetic(null, null, 0L, null)
                      else {
                        if (vidUrl.isNotBlank()) {
                          previewVideoSelection = BagVideoSelection(EntryPattiCategory.CP, cpSpec.cpLevel, vidUrl)
                          showVideoStage = true
                        }
                        onEquipCpCosmetic(null, null, cpSpec.cpLevel.toLong(), null)
                      }
                    },
                  )
                }
              }
              item(key = "all_level_entries_hdr", span = { GridItemSpan(3) }) {
                BagCategoryBannerHeader("⚡ स्तर शाही एंट्री पट्टी (${unlockedLevelEntryTiers.size})", SwarCyan)
              }
              items(unlockedLevelEntryTiers, key = { "all_entry_${it.badgeLevel}" }, span = { GridItemSpan(3) }) { tier ->
                val vidUrl = levelConfigs[tier.badgeLevel]?.entryVideoUrl?.trim().orEmpty()
                val isExplicitlyWorn = (safeCp <= 0 || equippedCpEntryVideoLevel <= 0L) && equippedEntryVideoLevel == tier.badgeLevel.toLong()
                BagUniversalEntryShowcaseCard(
                  title = "${tier.titleHindi} एंट्री पट्टी",
                  categoryBadge = if (vidUrl.isNotBlank()) "वीडियो + शाही पट्टी" else "शाही स्तर मॉडल",
                  accentColor = tier.rimColor,
                  sampleAvatarUrl = sampleAvatarUrl,
                  sampleDisplayName = sampleDisplayName,
                  activeFrameUrl = activeFrameUrl,
                  entryCategory = EntryPattiCategory.LEVEL,
                  entryLevel = tier.badgeLevel,
                  svipLevel = 0,
                  cpLevel = 0,
                  userBaseLevel = tier.badgeLevel,
                  partnerName = "",
                  hasVideo = vidUrl.isNotBlank(),
                  isExplicitlyWorn = isExplicitlyWorn,
                  isCurrentlyActive = isEntryEnabled && activeEntryAppearance.category == EntryPattiCategory.LEVEL && activeEntryAppearance.displayLevel == tier.badgeLevel,
                  cardTag = "bag_all_entry_card_${tier.badgeLevel}",
                  wearTag = "bag_all_wear_entry_${tier.badgeLevel}",
                  playTag = null,
                  onPlayPreview = null,
                  onWearOrRemove = {
                    if (isExplicitlyWorn) onEquipCosmetic(null, null, 0L)
                    else {
                      if (vidUrl.isNotBlank()) {
                        previewVideoSelection = BagVideoSelection(EntryPattiCategory.LEVEL, tier.badgeLevel, vidUrl)
                        showVideoStage = true
                      }
                      onEquipCosmetic(null, null, tier.badgeLevel.toLong())
                    }
                  },
                )
              }
              item(key = "all_typing_hdr", span = { GridItemSpan(3) }) {
                BagCategoryBannerHeader("💬 गोल्डन टाइपिंग पट्टी ($totalTypingCount)", SwarMint)
              }
              items(unlockedSvipLevels, key = { "all_svip_typing_$it" }, span = { GridItemSpan(3) }) { svipLvl ->
                val bannerUrl = SwarUserIdentity.builtinSvipTypingBannerUrl(svipLvl)
                val encodedChoice = SwarUserIdentity.encodeSvipBagChoice(svipLvl)
                val isExplicitlyWorn = (safeCp <= 0 || equippedCpTypingLevel <= 0L) && equippedTypingLevel == encodedChoice
                BagTypingBannerCard(
                  title = sanitizeNoLevelPrefix(SwarUserIdentity.typingBoxThemeTitle(bannerUrl)),
                  categoryLabel = "SVIP शाही बॉक्स",
                  bannerUrl = bannerUrl,
                  sampleDisplayName = sampleDisplayName,
                  isExplicitlyWorn = isExplicitlyWorn,
                  isCurrentlyActive = activeTypingUrl == bannerUrl,
                  cardTag = "bag_all_svip_typing_card_$svipLvl",
                  wearTag = "bag_all_wear_svip_typing_$svipLvl",
                  onWearOrRemove = {
                    if (isExplicitlyWorn) onEquipCosmetic(null, 0L, null)
                    else onEquipCosmetic(null, encodedChoice, null)
                  },
                )
              }
              items(unlockedCpTiers, key = { "all_cp_typing_${it.cpLevel}" }, span = { GridItemSpan(3) }) { cpSpec ->
                val customUrl = cpLevelConfigs[cpSpec.cpLevel]?.typingBannerUrl?.trim().orEmpty()
                val bannerUrl = customUrl.ifBlank { SwarUserIdentity.builtinCpTypingBannerUrl(cpSpec.cpLevel) }
                val isExplicitlyWorn = equippedCpTypingLevel == cpSpec.cpLevel.toLong()
                BagTypingBannerCard(
                  title = "क जोड़ी • ${cpSpec.titleHindi}",
                  categoryLabel = "कपल गोल्डन बॉक्स",
                  bannerUrl = bannerUrl,
                  sampleDisplayName = sampleDisplayName,
                  isExplicitlyWorn = isExplicitlyWorn,
                  isCurrentlyActive = activeTypingUrl == bannerUrl,
                  cardTag = "bag_all_cp_typing_card_${cpSpec.cpLevel}",
                  wearTag = "bag_all_wear_cp_typing_${cpSpec.cpLevel}",
                  onWearOrRemove = {
                    if (isExplicitlyWorn) onEquipCpCosmetic(null, 0L, null, null)
                    else onEquipCpCosmetic(null, cpSpec.cpLevel.toLong(), null, null)
                  },
                )
              }
              items(unlockedLevelTypingTiers, key = { "all_typing_${it.badgeLevel}" }, span = { GridItemSpan(3) }) { tier ->
                val bannerUrl = SwarUserIdentity.effectiveBagLevelTypingBannerUrl(tier.badgeLevel, levelConfigs)
                val isExplicitlyWorn = (safeCp <= 0 || equippedCpTypingLevel <= 0L) && equippedTypingLevel == tier.badgeLevel.toLong()
                BagTypingBannerCard(
                  title = "${tier.titleHindi} गोल्डन बॉक्स",
                  categoryLabel = "स्तर प्रीमियम बॉक्स",
                  bannerUrl = bannerUrl,
                  sampleDisplayName = sampleDisplayName,
                  isExplicitlyWorn = isExplicitlyWorn,
                  isCurrentlyActive = activeTypingUrl == bannerUrl && activeTypingUrl.isNotBlank(),
                  cardTag = "bag_all_typing_card_${tier.badgeLevel}",
                  wearTag = "bag_all_wear_typing_${tier.badgeLevel}",
                  onWearOrRemove = {
                    if (isExplicitlyWorn) onEquipCosmetic(null, 0L, null)
                    else onEquipCosmetic(null, tier.badgeLevel.toLong(), null)
                  },
                )
              }
              if (unlockedSvipBadgeLevels.isNotEmpty() || unlockedBadgeTiers.isNotEmpty() || unlockedCpBadgeTiers.isNotEmpty()) {
                item(key = "all_badges_hdr", span = { GridItemSpan(3) }) {
                  BagCategoryBannerHeader("🏅 अर्जित प्रोफ़ाइल बैज ($totalBadgeCount)", SwarGold)
                }
                items(unlockedSvipBadgeLevels, key = { "all_svip_badge_$it" }) { svipLvl ->
                  BagUnlockedSvipBadgeTile(
                    svipLevel = svipLvl,
                    badgeUrl = svipConfigs[svipLvl]?.badgeUrl?.trim().orEmpty(),
                  )
                }
                items(unlockedBadgeTiers, key = { "all_badge_${it.badgeLevel}" }) { tier ->
                  BagUnlockedBadgeTile(
                    tier = tier,
                    badgeUrl = levelConfigs[tier.badgeLevel]?.profileBadgeUrl.orEmpty(),
                  )
                }
                items(unlockedCpBadgeTiers, key = { "all_cp_badge_${it.cpLevel}" }) { cpSpec ->
                  BagUnlockedCpBadgeTile(
                    cpSpec = cpSpec,
                    badgeUrl = cpLevelConfigs[cpSpec.cpLevel]?.badgeUrl.orEmpty(),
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

@Composable
private fun BagCategoryBannerHeader(
  title: String,
  accent: Color,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = accent.copy(alpha = 0.14f),
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 4.dp, bottom = 2.dp)
      .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelLarge,
      color = accent,
      fontWeight = FontWeight.ExtraBold,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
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
      .height(44.dp)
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
 * Revolutionary Full-Width Entry Patti Showcase Card inside the Bag:
 * displays the live 3D winged RoyalGoldenEntryBanner right inside every unlocked card across SVIP, CP, and Level,
 * with 1-tap instant equip/switch!
 */
@Composable
private fun BagUniversalEntryShowcaseCard(
  title: String,
  categoryBadge: String,
  accentColor: Color,
  sampleAvatarUrl: String,
  sampleDisplayName: String,
  activeFrameUrl: String,
  entryCategory: EntryPattiCategory,
  entryLevel: Int,
  svipLevel: Int,
  cpLevel: Int,
  userBaseLevel: Int,
  partnerName: String,
  hasVideo: Boolean,
  isExplicitlyWorn: Boolean,
  isCurrentlyActive: Boolean,
  cardTag: String,
  wearTag: String,
  playTag: String?,
  onPlayPreview: (() -> Unit)?,
  onWearOrRemove: () -> Unit,
) {
  Surface(
    onClick = onWearOrRemove,
    shape = RoundedCornerShape(18.dp),
    color = if (isCurrentlyActive) Color(0xFF1F1942) else Color(0xFF171232),
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = if (isCurrentlyActive) 1.8.dp else 1.dp,
        color = if (isCurrentlyActive) SwarMint else accentColor.copy(alpha = 0.55f),
        shape = RoundedCornerShape(18.dp),
      )
      .testTag(cardTag),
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
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = if (isCurrentlyActive) SwarMint.copy(alpha = 0.22f) else accentColor.copy(alpha = 0.16f),
        ) {
          Text(
            text = if (isCurrentlyActive) "पहनी हुई ✓" else categoryBadge,
            style = MaterialTheme.typography.labelSmall,
            color = if (isCurrentlyActive) SwarMint else accentColor,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }

      RoyalGoldenEntryBanner(
        senderName = sampleDisplayName.ifBlank { "शाही सदस्य" },
        senderAvatarUrl = sampleAvatarUrl,
        entryLevel = entryLevel,
        frameUrl = activeFrameUrl,
        compact = true,
        showLevelCrest = false,
        entryCategory = entryCategory,
        svipLevel = svipLevel,
        cpLevel = cpLevel,
        userBaseLevel = userBaseLevel,
        partnerName = partnerName,
        modifier = Modifier.fillMaxWidth(),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (hasVideo && onPlayPreview != null && playTag != null) {
          OutlinedButton(
            onClick = onPlayPreview,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier
              .height(48.dp)
              .testTag(playTag),
          ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "वीडियो प्रीव्यू देखें", tint = SwarCyan, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("वीडियो", color = SwarCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        }
        Button(
          onClick = onWearOrRemove,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isExplicitlyWorn) SwarMint.copy(alpha = 0.24f) else accentColor,
            contentColor = if (isExplicitlyWorn) SwarMint else Color(0xFF1F1200),
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag(wearTag),
        ) {
          if (isExplicitlyWorn) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("सक्रिय ✓ • उतारें", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
          } else {
            Text(
              text = if (isCurrentlyActive) "इसे पक्का पहनें ✓" else "यह एंट्री पट्टी पहनें ✓",
              fontWeight = FontWeight.ExtraBold,
              fontSize = 13.sp,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun BagTypingBannerCard(
  title: String,
  categoryLabel: String,
  bannerUrl: String,
  sampleDisplayName: String,
  isExplicitlyWorn: Boolean,
  isCurrentlyActive: Boolean,
  cardTag: String,
  wearTag: String,
  onWearOrRemove: () -> Unit,
) {
  val cleanTitle = remember(title) { sanitizeNoLevelPrefix(title) }
  Surface(
    onClick = onWearOrRemove,
    shape = RoundedCornerShape(18.dp),
    color = if (isCurrentlyActive) Color(0xFF1F1942) else Color(0xFF171232),
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = if (isCurrentlyActive) 1.7.dp else 1.dp,
        color = if (isCurrentlyActive) SwarMint else SwarGold.copy(alpha = 0.55f),
        shape = RoundedCornerShape(18.dp),
      )
      .testTag(cardTag),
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
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = if (isCurrentlyActive) SwarMint.copy(alpha = 0.22f) else SwarGold.copy(alpha = 0.14f),
        ) {
          Text(
            text = if (isCurrentlyActive) "पहनी हुई ✓" else categoryLabel,
            style = MaterialTheme.typography.labelSmall,
            color = if (isCurrentlyActive) SwarMint else SwarGold,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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
          containerColor = if (isExplicitlyWorn) SwarMint.copy(alpha = 0.22f) else SwarGold,
          contentColor = if (isExplicitlyWorn) SwarMint else Color(0xFF2B1800),
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag(wearTag),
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
          EnhancedMediaImage(
            model = frameUrl,
            contentDescription = "${tier.titleHindi} फ्रेम",
            modifier = Modifier.fillMaxSize(),
            alignment = Alignment.Center,
            contentScale = ContentScale.Fit,
            autoFitFrame = true,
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
private fun BagCpFrameGridTile(
  cpSpec: CpLevelTierSpec,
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
    color = Color(0xFF241436),
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = if (isCurrentlyActive) 1.6.dp else 1.dp,
        color = if (isCurrentlyActive) SwarMint else cpSpec.primaryColor.copy(alpha = 0.6f),
        shape = RoundedCornerShape(16.dp),
      )
      .testTag("bag_cp_frame_card_${cpSpec.cpLevel}"),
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
          borderColor = cpSpec.primaryColor,
          borderWidth = 1.5.dp,
        )
        if (frameUrl.isNotBlank()) {
          EnhancedMediaImage(
            model = frameUrl,
            contentDescription = "क ${cpSpec.titleHindi} फ्रेम",
            modifier = Modifier.fillMaxSize(),
            alignment = Alignment.Center,
            contentScale = ContentScale.Fit,
            autoFitFrame = true,
          )
        }
      }

      Text(
        text = "💞 ${cpSpec.titleHindi}",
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
          containerColor = if (isExplicitlyWorn) SwarMint.copy(alpha = 0.22f) else cpSpec.primaryColor,
          contentColor = if (isExplicitlyWorn) SwarMint else Color.White,
        ),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(36.dp)
          .testTag("bag_wear_cp_frame_${cpSpec.cpLevel}"),
      ) {
        Text(
          text = if (isExplicitlyWorn) "पहना ✓" else "पहनें",
          fontWeight = FontWeight.ExtraBold,
          fontSize = 11.sp,
          maxLines = 1,
        )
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
          EnhancedMediaImage(
            model = frameUrl,
            contentDescription = "रॉकेट ${spec.titleHindi} फ्रेम",
            modifier = Modifier.fillMaxSize(),
            alignment = Alignment.Center,
            contentScale = ContentScale.Fit,
            autoFitFrame = true,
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
      EnhancedMediaImage(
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
private fun BagUnlockedCpBadgeTile(
  cpSpec: CpLevelTierSpec,
  badgeUrl: String,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF241436),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, cpSpec.primaryColor.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
      .testTag("bag_cp_badge_card_${cpSpec.cpLevel}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      EnhancedMediaImage(
        model = badgeUrl,
        contentDescription = "क ${cpSpec.titleHindi} बैज",
        modifier = Modifier
          .size(62.dp)
          .clip(CircleShape)
          .border(1.5.dp, cpSpec.primaryColor, CircleShape),
        contentScale = ContentScale.Fit,
      )
      Text(
        text = "💞 ${cpSpec.titleHindi}",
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
private fun BagSvipFrameGridTile(
  svipLevel: Int,
  frameUrl: String,
  sampleAvatarUrl: String,
  sampleDisplayName: String,
  isExplicitlyWorn: Boolean,
  isCurrentlyActive: Boolean,
  onWearOrRemove: () -> Unit,
) {
  val spec = remember(svipLevel) { SvipSystem.tierForLevel(svipLevel) }
  Surface(
    onClick = onWearOrRemove,
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF211744),
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = if (isCurrentlyActive) 1.6.dp else 1.dp,
        color = if (isCurrentlyActive) SwarMint else spec.rimColor.copy(alpha = 0.65f),
        shape = RoundedCornerShape(16.dp),
      )
      .testTag("bag_svip_frame_card_$svipLevel"),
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
          borderColor = spec.rimColor,
          borderWidth = 1.5.dp,
        )
        if (frameUrl.isNotBlank()) {
          EnhancedMediaImage(
            model = frameUrl,
            contentDescription = "SVIP $svipLevel फ्रेम",
            modifier = Modifier.fillMaxSize(),
            alignment = Alignment.Center,
            contentScale = ContentScale.Fit,
            autoFitFrame = true,
          )
        }
      }

      Text(
        text = "👑 SVIP $svipLevel",
        style = MaterialTheme.typography.labelSmall,
        color = spec.rimColor,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )

      Button(
        onClick = onWearOrRemove,
        colors = ButtonDefaults.buttonColors(
          containerColor = if (isExplicitlyWorn) SwarMint.copy(alpha = 0.22f) else spec.rimColor,
          contentColor = if (isExplicitlyWorn) SwarMint else Color(0xFF2B1800),
        ),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(36.dp)
          .testTag("bag_wear_svip_frame_$svipLevel"),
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
private fun BagUnlockedSvipBadgeTile(
  svipLevel: Int,
  badgeUrl: String,
) {
  val spec = remember(svipLevel) { SvipSystem.tierForLevel(svipLevel) }
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF211744),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, spec.rimColor.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
      .testTag("bag_svip_badge_card_$svipLevel"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      EnhancedMediaImage(
        model = badgeUrl,
        contentDescription = "SVIP $svipLevel ब्याज",
        modifier = Modifier
          .size(62.dp)
          .clip(CircleShape)
          .border(1.5.dp, spec.rimColor, CircleShape),
        contentScale = ContentScale.Crop,
      )
      Text(
        text = "👑 SVIP $svipLevel ब्याज",
        style = MaterialTheme.typography.labelSmall,
        color = spec.rimColor,
        fontWeight = FontWeight.ExtraBold,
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
