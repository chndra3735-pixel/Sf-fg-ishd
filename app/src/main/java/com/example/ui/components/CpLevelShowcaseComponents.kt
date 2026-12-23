package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as lazyColumnItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.util.EnhancedMediaImage
import com.example.data.model.CpLevelInfo
import com.example.data.model.CpLevelTierConfig
import com.example.data.model.CpLevelTierSpec
import com.example.data.model.CpRelationship
import com.example.data.model.EntryPattiCategory
import com.example.data.model.SwarUserIdentity
import com.example.ui.theme.SwarCoral
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarGold
import com.example.ui.theme.SwarMint
import kotlin.math.cos
import kotlin.math.sin

private val CP_COLLISION_STYLE_OPTIONS = listOf(
  "heart_clash" to "💞 दिल टकराव",
  "royal_hearts" to "👑 शाही मिलन",
  "flame_hearts" to "🔥 धमाका दिल",
  "starlight_hearts" to "✨ नक्षत्र मिलन",
)

@Composable
fun CpLevelCardsShowcaseDialog(
  currentUserId: String,
  activeCpLink: CpRelationship?,
  cpLevelConfigs: Map<Int, CpLevelTierConfig>,
  isAdminUser: Boolean,
  isUploadingMedia: Boolean,
  sampleAvatarUrl: String,
  sampleDisplayName: String,
  equippedCpFrameLevel: Long,
  equippedCpTypingLevel: Long,
  equippedCpEntryVideoLevel: Long,
  equippedCpCollisionLevel: Long,
  onEquipCpCosmetic: (frameLevel: Long?, typingLevel: Long?, entryVideoLevel: Long?, collisionLevel: Long?) -> Unit,
  onSaveCpTierConfig: (
    cpLevel: Int,
    entryVideoLink: String,
    entryVideoUri: Uri?,
    frameLink: String,
    frameUri: Uri?,
    typingBannerLink: String,
    typingBannerUri: Uri?,
    badgeLink: String,
    badgeUri: Uri?,
    seatCollisionLink: String,
    seatCollisionUri: Uri?,
    collisionStyle: String,
    rewardCoins: Long,
    onDone: () -> Unit,
  ) -> Unit,
  isEntryVideoMuted: Boolean = false,
  onToggleEntryVideoMuted: () -> Unit = {},
  unlockedOnly: Boolean = false,
  onOpenPartnerHub: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val tiers = SwarUserIdentity.cpLevelTiers
  val cpInfo = remember(activeCpLink?.cpXp, activeCpLink?.acceptedAtMs) {
    if (activeCpLink != null) {
      SwarUserIdentity.cpLevelInfoFor(activeCpLink.cpXp, activeCpLink.acceptedAtMs)
    } else {
      SwarUserIdentity.cpLevelInfoFor(0L, 0L)
    }
  }
  val activeUserCpLevel = if (activeCpLink != null) cpInfo.level else 0
  val activeMainTier = remember(tiers, activeUserCpLevel) {
    if (activeUserCpLevel > 0) tiers.lastOrNull { it.cpLevel <= activeUserCpLevel } else null
  }
  val partnerName = activeCpLink?.partnerNameFor(currentUserId).orEmpty().ifBlank { "पार्टनर" }
  val partnerAvatar = activeCpLink?.partnerAvatarFor(currentUserId).orEmpty()

  var selectedTab by remember { mutableIntStateOf(0) }
  var detailTier by remember { mutableStateOf<CpLevelTierSpec?>(null) }

  val shimmer = rememberInfiniteTransition(label = "cpCardsGridShimmer")
  val shimmerFraction by shimmer.animateFloat(
    initialValue = -0.35f,
    targetValue = 1.35f,
    animationSpec = infiniteRepeatable(tween(2500, easing = LinearEasing), RepeatMode.Restart),
    label = "cpGridSheen",
  )

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = Color(0xFF170D29),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .widthIn(max = 760.dp)
        .fillMaxHeight(0.90f)
        .border(1.3.dp, Brush.linearGradient(listOf(Color(0xFFFF4081), SwarGold, SwarCyan)), RoundedCornerShape(24.dp))
        .testTag(if (unlockedOnly) "love_house_unlocked_dialog" else "cp_level_cards_showcase_dialog"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Header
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
                .size(38.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFFE91E63), Color(0xFF9C27B0)))),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = if (unlockedOnly) Icons.Filled.Home else Icons.Filled.Favorite,
                contentDescription = if (unlockedOnly) "लव हाउस" else "CP स्तर",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
              )
            }
            Column {
              Text(
                text = if (unlockedOnly) {
                  if (activeMainTier != null) {
                    "लव हाउस • मुख्य कार्ड (${activeMainTier.badgeLabel})"
                  } else {
                    "लव हाउस • मुख्य CP कार्ड"
                  }
                } else {
                  "CP शाही स्तर कार्ड्स (Lv.1 ~ Lv.20)"
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (unlockedOnly || activeUserCpLevel >= 9) SwarGold else Color.White,
                fontWeight = FontWeight.ExtraBold,
              )
              Text(
                text = if (unlockedOnly) {
                  "सिर्फ़ आपका वर्तमान अनलॉक मुख्य कार्ड • हर नए स्तर पर नया मुख्य कार्ड दिखेगा"
                } else if (isAdminUser) {
                  "किसी भी कार्ड पर टैप करके दिल-टकराव, फ्रेम, एंट्री वीडियो व पट्टी अपलोड करें"
                } else {
                  "20 रॉयल कार्ड्स • जितना बड़ा लेवल, उतना ज़्यादा स्वर्णिम व भव्य लुक"
                },
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFE2BCE8),
              )
            }
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (onOpenPartnerHub != null) {
              OutlinedButton(
                onClick = onOpenPartnerHub,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("cp_open_partner_hub_button"),
              ) {
                Text(
                  text = "💞 जोड़ी / ID",
                  style = MaterialTheme.typography.labelSmall,
                  color = SwarGold,
                  fontWeight = FontWeight.ExtraBold,
                )
              }
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(Color(0xFF2B1848))
                .testTag("close_cp_level_cards_button"),
            ) {
              Icon(Icons.Filled.Close, contentDescription = "बंद करें", tint = Color.White)
            }
          }
        }

        // Hero Banner: Current CP Progress + Live Seat Heart-Collision Preview
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color(0xFF24133F),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, cpInfo.primaryColor.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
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
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (activeCpLink != null) {
                    "CP Lv.${cpInfo.level} / 20 • ${cpInfo.title}"
                  } else {
                    "CP Lv.1 ~ Lv.20 रोडमैप (जोड़ी बनाने पर खुलेगा)"
                  },
                  style = MaterialTheme.typography.titleSmall,
                  color = SwarGold,
                  fontWeight = FontWeight.ExtraBold,
                )
                Text(
                  text = if (activeCpLink != null) {
                    if (cpInfo.level >= SwarUserIdentity.MAX_CP_LEVEL) {
                      "सर्वोच्च CP Lv.20 प्राप्त! XP: ${SwarUserIdentity.formatIndianNumber(activeCpLink.cpXp)}"
                    } else {
                      "XP: ${SwarUserIdentity.formatIndianNumber(activeCpLink.cpXp)} • अगला स्तर: ${SwarUserIdentity.formatIndianNumber(cpInfo.remainingXp)} XP शेष"
                    }
                  } else {
                    "अधिकतम स्तर: CP Lv.20 (${SwarUserIdentity.formatIndianNumber(SwarUserIdentity.requiredXpForCpLevel(20))} XP)"
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFFDDC8F4),
                )
              }
              Surface(
                color = Color(0x33FF4081),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.border(1.dp, cpInfo.primaryColor.copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
              ) {
                Text(
                  text = if (activeCpLink != null) "💞 जोड़ी सक्रिय" else "LV.1-20",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }

            LinearProgressIndicator(
              progress = { if (activeCpLink != null) cpInfo.progress else 0f },
              modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
              color = cpInfo.primaryColor,
              trackColor = Color(0x33FFFFFF),
            )

            if (!unlockedOnly || activeMainTier == null) {
              val heroCollisionConfig = remember(activeUserCpLevel, cpLevelConfigs, equippedCpCollisionLevel) {
                SwarUserIdentity.resolvedCpCollisionConfig(
                  cpLevel = activeUserCpLevel.coerceAtLeast(1),
                  configs = cpLevelConfigs,
                  equippedLevel = equippedCpCollisionLevel,
                )
              }
              CpSeatCollisionPreviewStage(
                leftName = sampleDisplayName.ifBlank { "आप" },
                leftAvatarUrl = sampleAvatarUrl,
                rightName = partnerName,
                rightAvatarUrl = partnerAvatar,
                info = cpInfo,
                customCollisionUrl = heroCollisionConfig?.seatCollisionUrl.orEmpty(),
                collisionStyle = heroCollisionConfig?.collisionStyle.orEmpty().ifBlank { "heart_clash" },
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }

        if (unlockedOnly) {
          if (activeMainTier == null) {
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = Color(0xFF24133F),
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.2.dp, Color(0xFFFF4081).copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                .testTag("love_house_empty_card"),
            ) {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Icon(
                  imageVector = Icons.Filled.Home,
                  contentDescription = null,
                  tint = Color(0xFFFF4081),
                  modifier = Modifier.size(48.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                  text = "अभी कोई मुख्य CP कार्ड अनलॉक नहीं है",
                  style = MaterialTheme.typography.titleMedium,
                  color = SwarGold,
                  fontWeight = FontWeight.ExtraBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = "जैसे ही आप 10 अंकों की ID से CP जोड़ी बनाएंगे, आपका खुला हुआ वर्तमान मुख्य CP कार्ड यहाँ भव्य रूप में दिखाई देगा।",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFFDDC8F4),
                )
                if (onOpenPartnerHub != null) {
                  Spacer(modifier = Modifier.height(16.dp))
                  Button(
                    onClick = onOpenPartnerHub,
                    colors = ButtonDefaults.buttonColors(
                      containerColor = Color(0xFFE91E63),
                      contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("love_house_link_cp_button"),
                  ) {
                    Text("💞 अभी CP जोड़ी बनाएं / ID डालें", fontWeight = FontWeight.ExtraBold)
                  }
                }
              }
            }
          } else {
            LazyColumn(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("love_house_cards_list"),
              contentPadding = PaddingValues(bottom = 12.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              lazyColumnItems(listOf(activeMainTier), key = { it.cpLevel }) { tier ->
                val cfg = cpLevelConfigs[tier.cpLevel] ?: CpLevelTierConfig(
                  cpLevel = tier.cpLevel.toLong(),
                  collisionStyle = tier.defaultCollisionStyle,
                )
                LoveHouseFullUnlockedCard(
                  tier = tier,
                  config = cfg,
                  isCurrent = true,
                  isAdminUser = isAdminUser,
                  sampleAvatarUrl = sampleAvatarUrl,
                  sampleDisplayName = sampleDisplayName,
                  partnerName = partnerName,
                  partnerAvatarUrl = partnerAvatar,
                  equippedCpFrameLevel = equippedCpFrameLevel,
                  equippedCpTypingLevel = equippedCpTypingLevel,
                  equippedCpEntryVideoLevel = equippedCpEntryVideoLevel,
                  equippedCpCollisionLevel = equippedCpCollisionLevel,
                  isEntryVideoMuted = isEntryVideoMuted,
                  onToggleEntryVideoMuted = onToggleEntryVideoMuted,
                  onEquipCpCosmetic = onEquipCpCosmetic,
                  shimmerFraction = shimmerFraction,
                  onOpenDetails = { detailTier = tier },
                )
              }
            }
          }
        } else {
          // 2 Tabs: All 20 Cards | Equip Unlocked CP Style
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              onClick = { selectedTab = 0 },
              shape = RoundedCornerShape(12.dp),
              color = if (selectedTab == 0) Color(0xFFE91E63) else Color(0xFF271543),
              modifier = Modifier
                .weight(1f)
                .border(1.dp, if (selectedTab == 0) SwarGold else Color(0xFF472973), RoundedCornerShape(12.dp))
                .testTag("cp_level_cards_tab"),
            ) {
              Box(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "💞 20 CP कार्ड्स (1–20)",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White,
                  fontWeight = FontWeight.ExtraBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Surface(
              onClick = { selectedTab = 1 },
              shape = RoundedCornerShape(12.dp),
              color = if (selectedTab == 1) SwarCyan else Color(0xFF271543),
              modifier = Modifier
                .weight(1f)
                .border(1.dp, if (selectedTab == 1) SwarCyan else Color(0xFF472973), RoundedCornerShape(12.dp))
                .testTag("cp_level_style_tab"),
            ) {
              Box(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "✨ मेरा CP स्टाइल",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selectedTab == 1) Color(0xFF002233) else Color.White,
                  fontWeight = FontWeight.ExtraBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          if (selectedTab == 0) {
            LazyVerticalGrid(
              columns = GridCells.Adaptive(minSize = 152.dp),
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("cp_level_cards_grid"),
              contentPadding = PaddingValues(bottom = 8.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(tiers, key = { it.cpLevel }) { tier ->
                val cfg = cpLevelConfigs[tier.cpLevel] ?: CpLevelTierConfig(
                  cpLevel = tier.cpLevel.toLong(),
                  collisionStyle = tier.defaultCollisionStyle,
                )
                val isCurrent = activeUserCpLevel == tier.cpLevel
                val isUnlocked = activeUserCpLevel >= tier.cpLevel
                CpLevelCardTile(
                  tier = tier,
                  config = cfg,
                  isCurrent = isCurrent,
                  isUnlocked = isUnlocked,
                  isAdminUser = isAdminUser,
                  sampleAvatarUrl = sampleAvatarUrl,
                  sampleDisplayName = sampleDisplayName,
                  shimmerFraction = shimmerFraction,
                  onClick = { detailTier = tier },
                )
              }
            }
          } else {
            CpUnlockedStyleTab(
              activeUserCpLevel = activeUserCpLevel,
              cpLevelConfigs = cpLevelConfigs,
              sampleAvatarUrl = sampleAvatarUrl,
              sampleDisplayName = sampleDisplayName,
              equippedCpFrameLevel = equippedCpFrameLevel,
              equippedCpTypingLevel = equippedCpTypingLevel,
              equippedCpEntryVideoLevel = equippedCpEntryVideoLevel,
              equippedCpCollisionLevel = equippedCpCollisionLevel,
              onEquipCpCosmetic = onEquipCpCosmetic,
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            )
          }
        }
      }
    }
  }

  val activeDetail = detailTier
  if (activeDetail != null) {
    val cfg = cpLevelConfigs[activeDetail.cpLevel] ?: CpLevelTierConfig(
      cpLevel = activeDetail.cpLevel.toLong(),
      collisionStyle = activeDetail.defaultCollisionStyle,
    )
    CpLevelTierDetailConfiguratorDialog(
      tier = activeDetail,
      config = cfg,
      activeUserCpLevel = activeUserCpLevel,
      isAdminUser = isAdminUser,
      isUploadingMedia = isUploadingMedia,
      sampleAvatarUrl = sampleAvatarUrl,
      sampleDisplayName = sampleDisplayName,
      partnerName = partnerName,
      partnerAvatarUrl = partnerAvatar,
      equippedCpFrameLevel = equippedCpFrameLevel,
      equippedCpTypingLevel = equippedCpTypingLevel,
      equippedCpEntryVideoLevel = equippedCpEntryVideoLevel,
      equippedCpCollisionLevel = equippedCpCollisionLevel,
      onEquipCpCosmetic = onEquipCpCosmetic,
      onSaveCpTierConfig = onSaveCpTierConfig,
      isEntryVideoMuted = isEntryVideoMuted,
      onToggleEntryVideoMuted = onToggleEntryVideoMuted,
      onDismiss = { detailTier = null },
    )
  }
}

private data class CpRoyalCardVisuals(
  val stage: Int,
  val cardGradient: List<Color>,
  val borderGradient: List<Color>,
  val innerTrimColor: Color,
  val sheenTint: Color,
  val rankTagHindi: String,
)

private fun cpRoyalVisualsFor(cpLevel: Int): CpRoyalCardVisuals {
  val lvl = cpLevel.coerceIn(1, SwarUserIdentity.MAX_CP_LEVEL)
  return when {
    lvl >= 17 -> CpRoyalCardVisuals(
      stage = 5,
      cardGradient = listOf(Color(0xFF422909), Color(0xFF281506), Color(0xFF190C24)),
      borderGradient = listOf(Color(0xFFFFF4B8), Color(0xFFFFD54F), Color(0xFFFF9100), Color(0xFFFFF4B8)),
      innerTrimColor = Color(0xFFFFE57F),
      sheenTint = Color(0xFFFFF3B0),
      rankTagHindi = "सम्राट गोल्ड",
    )
    lvl >= 13 -> CpRoyalCardVisuals(
      stage = 4,
      cardGradient = listOf(Color(0xFF3E192E), Color(0xFF291124), Color(0xFF1A0B24)),
      borderGradient = listOf(Color(0xFFFFE082), Color(0xFFFF4D94), Color(0xFFFFB300), Color(0xFFFFE082)),
      innerTrimColor = Color(0xFFFFD54F),
      sheenTint = Color(0xFFFFD54F),
      rankTagHindi = "शाही स्वर्ण",
    )
    lvl >= 9 -> CpRoyalCardVisuals(
      stage = 3,
      cardGradient = listOf(Color(0xFF331B54), Color(0xFF22103E), Color(0xFF150A28)),
      borderGradient = listOf(Color(0xFFFFD54F), Color(0xFFB388FF), Color(0xFFFFD54F)),
      innerTrimColor = Color(0xFFEBD284),
      sheenTint = Color(0xFFFFE082),
      rankTagHindi = "रॉयल अमिथिस्ट",
    )
    lvl >= 5 -> CpRoyalCardVisuals(
      stage = 2,
      cardGradient = listOf(Color(0xFF241D52), Color(0xFF19123B), Color(0xFF120C29)),
      borderGradient = listOf(Color(0xFF40C4FF), Color(0xFFFF80AB), Color(0xFFFFD54F)),
      innerTrimColor = Color(0xFF7BE8FF),
      sheenTint = Color(0xFF80D8FF),
      rankTagHindi = "नीलम चमक",
    )
    else -> CpRoyalCardVisuals(
      stage = 1,
      cardGradient = listOf(Color(0xFF2E1747), Color(0xFF1E0E35), Color(0xFF140924)),
      borderGradient = listOf(Color(0xFFFF7EB6), Color(0xFFFFD54F), Color(0xFFFF7EB6)),
      innerTrimColor = Color(0xFFFFB3D1),
      sheenTint = Color(0xFFFFB3C7),
      rankTagHindi = "गुलाबी शुरुआत",
    )
  }
}

@Composable
private fun CpRoyalLevelCrest(
  tier: CpLevelTierSpec,
  shimmerFraction: Float,
  compact: Boolean = false,
) {
  val visuals = remember(tier.cpLevel) { cpRoyalVisualsFor(tier.cpLevel) }
  val progress = (tier.cpLevel - 1).coerceIn(0, 19) / 19f
  val shimmerBrush = Brush.linearGradient(
    colors = listOf(
      if (visuals.stage >= 4) Color(0xFFFFF8D6) else Color.White,
      SwarGold,
      if (visuals.stage >= 5) Color(0xFFFFE57F) else tier.secondaryColor,
      Color.White,
    ),
    start = Offset((shimmerFraction - 0.25f) * 240f, 0f),
    end = Offset((shimmerFraction + 0.25f) * 240f, 60f),
  )

  Box(
    modifier = Modifier
      .height(if (compact) 40.dp else 48.dp)
      .widthIn(min = if (compact) 118.dp else 148.dp),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.matchParentSize()) {
      val w = size.width
      val h = size.height
      val cy = h / 2f
      drawOval(
        brush = Brush.radialGradient(
          colors = listOf(
            visuals.sheenTint.copy(alpha = 0.24f + 0.34f * progress),
            if (visuals.stage >= 4) SwarGold.copy(alpha = 0.26f) else Color.Transparent,
            Color.Transparent,
          ),
          center = Offset(w / 2f, cy),
          radius = w * (0.42f + 0.14f * progress),
        ),
      )

      // Progressive sunburst rays starting from stage 3 (Lv.9+)
      if (visuals.stage >= 3) {
        val rayCount = if (visuals.stage >= 5) 12 else if (visuals.stage == 4) 8 else 6
        for (i in 0 until rayCount) {
          val deg = shimmerFraction * 120f + i * (360f / rayCount)
          val rad = Math.toRadians(deg.toDouble())
          val r1 = h * 0.22f
          val r2 = h * (0.46f + 0.10f * progress)
          drawLine(
            color = SwarGold.copy(alpha = 0.30f + 0.25f * progress),
            start = Offset(w / 2f + (cos(rad) * r1).toFloat(), cy + (sin(rad) * r1 * 0.65f).toFloat()),
            end = Offset(w / 2f + (cos(rad) * r2 * 1.4f).toFloat(), cy + (sin(rad) * r2 * 0.85f).toFloat()),
            strokeWidth = if (compact) 1.dp.toPx() else 1.4.dp.toPx(),
            cap = StrokeCap.Round,
          )
        }
      }

      // Twin ornate golden wings starting from stage 3 (Lv.9+), richer at Lv.13-20
      if (visuals.stage >= 3) {
        val wingBrush = Brush.linearGradient(
          colors = listOf(Color(0xFFFFF6C7), SwarGold, Color(0xFFD48800)),
          start = Offset(0f, 0f),
          end = Offset(w, h),
        )
        val leftWing = Path().apply {
          moveTo(w * 0.22f, cy - h * 0.16f)
          lineTo(w * 0.03f, h * 0.10f)
          lineTo(w * 0.10f, h * 0.38f)
          lineTo(w * 0.04f, h * 0.56f)
          lineTo(w * 0.23f, cy + h * 0.26f)
          close()
        }
        val rightWing = Path().apply {
          moveTo(w * 0.78f, cy - h * 0.16f)
          lineTo(w * 0.97f, h * 0.10f)
          lineTo(w * 0.90f, h * 0.38f)
          lineTo(w * 0.96f, h * 0.56f)
          lineTo(w * 0.77f, cy + h * 0.26f)
          close()
        }
        drawPath(leftWing, wingBrush)
        drawPath(rightWing, wingBrush)
        drawPath(leftWing, Color.White.copy(alpha = 0.5f), style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round))
        drawPath(rightWing, Color.White.copy(alpha = 0.5f), style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round))
      }
    }

    Surface(
      color = if (visuals.stage >= 4) Color(0xCC2C1704) else tier.primaryColor.copy(alpha = 0.26f),
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier
        .padding(horizontal = if (visuals.stage >= 3) 14.dp else 4.dp)
        .border(
          width = (1.1f + progress * 0.8f).dp,
          brush = if (visuals.stage >= 3) {
            Brush.horizontalGradient(listOf(SwarGold, Color(0xFFFFF3B0), Color(0xFFFF9100), SwarGold))
          } else {
            Brush.horizontalGradient(listOf(tier.primaryColor, tier.secondaryColor))
          },
          shape = RoundedCornerShape(14.dp),
        ),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = if (compact) 9.dp else 12.dp, vertical = if (compact) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Icon(
          imageVector = if (visuals.stage >= 4) Icons.Filled.WorkspacePremium else Icons.Filled.Favorite,
          contentDescription = null,
          tint = if (visuals.stage >= 3) SwarGold else tier.primaryColor,
          modifier = Modifier.size(if (compact) 14.dp else 16.dp),
        )
        Text(
          text = tier.badgeLabel,
          style = (if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall).copy(
            brush = if (visuals.stage >= 3) shimmerBrush else null,
            fontWeight = FontWeight.ExtraBold,
          ),
          color = if (visuals.stage >= 3) Color.Unspecified else Color.White,
        )
      }
    }
  }
}

@Composable
private fun LoveHouseFullUnlockedCard(
  tier: CpLevelTierSpec,
  config: CpLevelTierConfig,
  isCurrent: Boolean,
  isAdminUser: Boolean,
  sampleAvatarUrl: String,
  sampleDisplayName: String,
  partnerName: String,
  partnerAvatarUrl: String,
  equippedCpFrameLevel: Long,
  equippedCpTypingLevel: Long,
  equippedCpEntryVideoLevel: Long,
  equippedCpCollisionLevel: Long,
  isEntryVideoMuted: Boolean,
  onToggleEntryVideoMuted: () -> Unit,
  onEquipCpCosmetic: (Long?, Long?, Long?, Long?) -> Unit,
  shimmerFraction: Float,
  onOpenDetails: () -> Unit,
) {
  val cardInfo = remember(tier) {
    SwarUserIdentity.cpLevelInfoFor(tier.requiredXp, System.currentTimeMillis())
  }
  val visuals = remember(tier.cpLevel) { cpRoyalVisualsFor(tier.cpLevel) }
  val collisionStyle = config.collisionStyle.ifBlank { tier.defaultCollisionStyle }
  val tierLong = tier.cpLevel.toLong()
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = Color.Transparent,
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(22.dp))
      .background(Brush.verticalGradient(visuals.cardGradient))
      .border(
        width = (1.6f + (tier.cpLevel / 20f) * 1.1f).dp,
        brush = Brush.horizontalGradient(visuals.borderGradient),
        shape = RoundedCornerShape(22.dp),
      )
      .testTag("love_house_full_card_${tier.cpLevel}"),
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val bandW = size.width * 0.42f
        val startX = (size.width + bandW) * shimmerFraction - bandW
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(
              Color.Transparent,
              visuals.sheenTint.copy(alpha = 0.08f + (tier.cpLevel / 20f) * 0.14f),
              Color.Transparent,
            ),
            start = Offset(startX, 0f),
            end = Offset(startX + bandW, size.height),
          )
        )
        if (visuals.stage >= 3) {
          val pad = 8.dp.toPx()
          drawRect(
            color = visuals.innerTrimColor.copy(alpha = 0.25f + (tier.cpLevel / 20f) * 0.25f),
            topLeft = Offset(pad, pad),
            size = Size(size.width - pad * 2, size.height - pad * 2),
            style = Stroke(width = 0.9.dp.toPx()),
          )
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Top Card Header: Royal Winged/Golden Crest + Hindi Title + Status + Detail Button
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
          ) {
            CpRoyalLevelCrest(tier = tier, shimmerFraction = shimmerFraction, compact = true)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = tier.titleHindi,
                style = MaterialTheme.typography.titleSmall,
                color = SwarGold,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (isCurrent) "मुख्य सक्रिय कार्ड • ${visuals.rankTagHindi}" else "अनलॉक ✓ • ${tier.requiredXp} XP",
                style = MaterialTheme.typography.labelSmall,
                color = if (visuals.stage >= 4) Color(0xFFFFE57F) else SwarMint,
                fontWeight = FontWeight.Bold,
              )
            }
          }
          OutlinedButton(
            onClick = onOpenDetails,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("love_house_card_detail_${tier.cpLevel}"),
          ) {
            Text(
              text = if (isAdminUser) "एडमिन / एडिट" else "पूरा देखें",
              style = MaterialTheme.typography.labelSmall,
              color = SwarGold,
              fontWeight = FontWeight.Bold,
            )
          }
        }

      // Live Adjacent-Seat Heart Collision Stage
      CpSeatCollisionPreviewStage(
        leftName = sampleDisplayName.ifBlank { "आप" },
        leftAvatarUrl = sampleAvatarUrl,
        rightName = partnerName,
        rightAvatarUrl = partnerAvatarUrl,
        info = cardInfo,
        customCollisionUrl = config.seatCollisionUrl,
        collisionStyle = collisionStyle,
        modifier = Modifier.fillMaxWidth(),
      )

      // Full Frame + Badge + Bonus Coins Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          FramedUserAvatar(
            url = sampleAvatarUrl,
            name = sampleDisplayName,
            avatarSize = 60.dp,
            frameUrl = config.avatarFrameUrl,
            borderColor = tier.primaryColor,
            borderWidth = 2.dp,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = if (config.avatarFrameUrl.isNotBlank()) "CP फ्रेम ✓" else "डिफ़ॉल्ट फ्रेम",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
          )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          if (config.badgeUrl.isNotBlank()) {
            EnhancedMediaImage(
              model = config.badgeUrl,
              contentDescription = "CP बैज",
              modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .border(1.5.dp, SwarGold, CircleShape),
              contentScale = ContentScale.Crop,
            )
          } else {
            Box(
              modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(Color(0xFF2B174D))
                .border(1.dp, tier.secondaryColor, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = SwarGold, modifier = Modifier.size(28.dp))
            }
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text("CP बैज", style = MaterialTheme.typography.labelSmall, color = Color.White)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            modifier = Modifier
              .size(54.dp)
              .clip(CircleShape)
              .background(SwarGold.copy(alpha = 0.16f))
              .border(1.5.dp, SwarGold, CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = SwarGold, modifier = Modifier.size(26.dp))
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = if (config.rewardCoins > 0L) "+${SwarUserIdentity.formatIndianNumber(config.rewardCoins)} कॉइन" else "${SwarUserIdentity.formatIndianNumber(tier.requiredXp)} XP",
            style = MaterialTheme.typography.labelSmall,
            color = SwarGold,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      val effectiveTypingBanner = config.typingBannerUrl.trim().ifBlank {
        SwarUserIdentity.builtinCpTypingBannerUrl(tier.cpLevel)
      }
      TypingBannerChatBubble(
        senderName = sampleDisplayName.ifBlank { "Swar" },
        messageText = "${tier.titleHindi} • लव हाउस कार्ड 💞",
        badgeTag = tier.badgeLabel,
        bannerUrl = effectiveTypingBanner,
        cpLevel = tier.cpLevel,
        modifier = Modifier.fillMaxWidth(),
      )

      if (config.entryVideoUrl.isNotBlank()) {
        LevelEntryVideoPreviewBox(
          videoSource = config.entryVideoUrl,
          entryLevel = tier.cpLevel,
          senderName = sampleDisplayName,
          senderAvatarUrl = sampleAvatarUrl,
          frameUrl = config.avatarFrameUrl,
          isMuted = isEntryVideoMuted,
          onToggleMute = onToggleEntryVideoMuted,
          entryCategory = EntryPattiCategory.CP,
          cpLevel = tier.cpLevel,
          partnerName = partnerName,
        )
      } else {
        RoyalGoldenEntryBanner(
          senderName = sampleDisplayName.ifBlank { "Swar" },
          senderAvatarUrl = sampleAvatarUrl,
          entryLevel = tier.cpLevel,
          frameUrl = config.avatarFrameUrl,
          compact = true,
          entryCategory = EntryPattiCategory.CP,
          cpLevel = tier.cpLevel,
          partnerName = partnerName,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("love_house_entry_patti_preview_${tier.cpLevel}"),
        )
      }

      // Direct Equip Actions
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = { onEquipCpCosmetic(null, null, null, if (equippedCpCollisionLevel == tierLong) 0L else tierLong) },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("love_house_equip_collision_${tier.cpLevel}"),
        ) {
          Text(
            text = if (equippedCpCollisionLevel == tierLong) "दिल टकराव सक्रिय ✓" else "दिल टकराव लगाएं",
            fontSize = 11.sp,
            color = SwarMint,
            fontWeight = FontWeight.Bold,
          )
        }
        if (config.avatarFrameUrl.isNotBlank()) {
          OutlinedButton(
            onClick = { onEquipCpCosmetic(if (equippedCpFrameLevel == tierLong) 0L else tierLong, null, null, null) },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("love_house_equip_frame_${tier.cpLevel}"),
          ) {
            Text(
              text = if (equippedCpFrameLevel == tierLong) "फ्रेम पहना ✓" else "फ्रेम पहनें",
              fontSize = 11.sp,
              color = SwarGold,
              fontWeight = FontWeight.Bold,
            )
          }
        }
        OutlinedButton(
          onClick = { onEquipCpCosmetic(null, if (equippedCpTypingLevel == tierLong) 0L else tierLong, null, null) },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("love_house_equip_typing_${tier.cpLevel}"),
        ) {
          Text(
            text = if (equippedCpTypingLevel == tierLong) "पट्टी सक्रिय ✓" else "पट्टी लगाएं",
            fontSize = 11.sp,
            color = SwarCyan,
            fontWeight = FontWeight.Bold,
          )
        }
        if (config.entryVideoUrl.isNotBlank()) {
          OutlinedButton(
            onClick = { onEquipCpCosmetic(null, null, if (equippedCpEntryVideoLevel == tierLong) 0L else tierLong, null) },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("love_house_equip_entry_${tier.cpLevel}"),
          ) {
            Text(
              text = if (equippedCpEntryVideoLevel == tierLong) "एंट्री सक्रिय ✓" else "एंट्री चुनें",
              fontSize = 11.sp,
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
      }
    }
  }
}

@Composable
private fun CpSeatCollisionPreviewStage(
  leftName: String,
  leftAvatarUrl: String,
  rightName: String,
  rightAvatarUrl: String,
  info: CpLevelInfo,
  customCollisionUrl: String,
  collisionStyle: String,
  modifier: Modifier = Modifier,
) {
  val theme = remember(info.level, info.auraTier, collisionStyle) {
    cpCollisionThemeFor(info = info, collisionStyle = collisionStyle)
  }
  val borderBrush = when (theme.stage) {
    5 -> Brush.horizontalGradient(listOf(Color(0xFFFFF8D6), theme.colorA, theme.colorB, theme.colorA, Color(0xFFFFF8D6)))
    4 -> Brush.horizontalGradient(listOf(theme.rimGoldColor, theme.colorA, theme.colorB, theme.rimGoldColor))
    3 -> Brush.horizontalGradient(listOf(theme.rimGoldColor, theme.colorA, theme.colorB))
    else -> Brush.horizontalGradient(listOf(theme.colorA.copy(alpha = 0.72f), theme.colorB.copy(alpha = 0.72f)))
  }

  Surface(
    color = Color.Transparent,
    shape = RoundedCornerShape(16.dp),
    shadowElevation = if (theme.stage >= 4) 6.dp else 0.dp,
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .background(Brush.horizontalGradient(theme.auraBgColors))
      .border(
        width = if (theme.stage >= 4) 1.6.dp else 1.1.dp,
        brush = borderBrush,
        shape = RoundedCornerShape(16.dp),
      ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(if (theme.stage >= 3) 108.dp else 96.dp)
        .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
      AdjacentCpSeatBridgeCanvas(
        info = info,
        startCenterFractionX = 0.22f,
        endCenterFractionX = 0.78f,
        customCollisionUrl = customCollisionUrl,
        collisionStyle = collisionStyle,
        modifier = Modifier.matchParentSize(),
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.Center),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
          UserAvatar(
            url = leftAvatarUrl,
            name = leftName,
            size = 44.dp,
            borderColor = theme.colorA,
            borderWidth = if (theme.stage >= 4) 2.5.dp else 2.dp,
          )
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = leftName,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(64.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
          UserAvatar(
            url = rightAvatarUrl,
            name = rightName,
            size = 44.dp,
            borderColor = theme.colorB,
            borderWidth = if (theme.stage >= 4) 2.5.dp else 2.dp,
          )
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = rightName,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      AdjacentCpFloatingCrest(
        info = info,
        tag = "cp_preview_heart_collision_crest",
        modifier = Modifier.align(Alignment.TopCenter),
      )
      Surface(
        color = Color(0xAA120822),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .border(0.7.dp, theme.rimGoldColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
          .testTag("cp_preview_collision_effect_label"),
      ) {
        Text(
          text = "✨ ${theme.effectLabelHindi}",
          fontSize = 9.sp,
          fontWeight = FontWeight.Bold,
          color = if (theme.stage >= 4) Color(0xFFFFF3B0) else Color(0xFFEBDFFF),
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun CpLevelCardTile(
  tier: CpLevelTierSpec,
  config: CpLevelTierConfig,
  isCurrent: Boolean,
  isUnlocked: Boolean,
  isAdminUser: Boolean,
  sampleAvatarUrl: String,
  sampleDisplayName: String,
  shimmerFraction: Float,
  onClick: () -> Unit,
) {
  val visuals = remember(tier.cpLevel) { cpRoyalVisualsFor(tier.cpLevel) }
  val prestigeRatio = (tier.cpLevel - 1).coerceIn(0, 19) / 19f
  val borderBrush = when {
    isCurrent -> Brush.horizontalGradient(listOf(Color(0xFFFFF4B8), SwarGold, Color(0xFFFF4081), SwarGold, Color(0xFFFFF4B8)))
    isUnlocked -> Brush.horizontalGradient(visuals.borderGradient)
    visuals.stage >= 3 -> Brush.horizontalGradient(visuals.borderGradient.map { it.copy(alpha = 0.65f) })
    else -> Brush.horizontalGradient(listOf(Color(0xFF47316E), Color(0xFF634194)))
  }
  val titleBrush = Brush.linearGradient(
    colors = listOf(SwarGold, Color(0xFFFFF6C7), Color(0xFFFFB300), SwarGold),
    start = Offset((shimmerFraction - 0.25f) * 200f, 0f),
    end = Offset((shimmerFraction + 0.25f) * 200f, 40f),
  )

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = Color.Transparent,
    modifier = Modifier
      .fillMaxWidth()
      .height(220.dp)
      .clip(RoundedCornerShape(20.dp))
      .background(Brush.verticalGradient(visuals.cardGradient))
      .border(
        width = when {
          isCurrent -> 2.3.dp
          visuals.stage >= 4 -> 1.8.dp
          visuals.stage >= 3 -> 1.5.dp
          else -> 1.2.dp
        },
        brush = borderBrush,
        shape = RoundedCornerShape(20.dp),
      )
      .clickable(onClick = onClick)
      .testTag("cp_level_card_${tier.cpLevel}"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(10.dp),
    ) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val bandW = size.width * (0.34f + prestigeRatio * 0.14f)
        val startX = (size.width + bandW) * shimmerFraction - bandW
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(
              Color.Transparent,
              visuals.sheenTint.copy(alpha = 0.12f + prestigeRatio * 0.22f),
              Color.Transparent,
            ),
            start = Offset(startX, 0f),
            end = Offset(startX + bandW, size.height),
          )
        )
        // Inner golden filigree frame & corner diamond stars that grow richer with CP level
        if (visuals.stage >= 2) {
          val inset = 2.dp.toPx()
          drawRect(
            color = visuals.innerTrimColor.copy(alpha = 0.22f + prestigeRatio * 0.34f),
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height - inset * 2),
            style = Stroke(width = (0.7f + prestigeRatio * 0.6f).dp.toPx()),
          )
        }
        if (visuals.stage >= 3) {
          val cornerColor = SwarGold.copy(alpha = 0.55f + prestigeRatio * 0.45f)
          val r = (2.2f + prestigeRatio * 1.4f).dp.toPx()
          drawCircle(cornerColor, radius = r, center = Offset(8.dp.toPx(), 8.dp.toPx()))
          drawCircle(cornerColor, radius = r, center = Offset(8.dp.toPx(), size.height - 8.dp.toPx()))
          drawCircle(cornerColor, radius = r, center = Offset(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()))
        }
      }

      // Top-left prestige crown tag on high royal tiers + Status icon top right
      if (visuals.stage >= 4) {
        Surface(
          color = SwarGold.copy(alpha = 0.20f),
          shape = RoundedCornerShape(7.dp),
          modifier = Modifier
            .align(Alignment.TopStart)
            .border(0.7.dp, SwarGold.copy(alpha = 0.6f), RoundedCornerShape(7.dp)),
        ) {
          Text(
            text = if (visuals.stage == 5) "👑 सम्राट" else "✨ स्वर्ण",
            fontSize = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFFFFF3B0),
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
          )
        }
      }

      Box(modifier = Modifier.align(Alignment.TopEnd)) {
        if (isCurrent) {
          Surface(color = SwarGold, shape = RoundedCornerShape(8.dp)) {
            Text(
              text = "सक्रिय",
              fontSize = 9.sp,
              fontWeight = FontWeight.ExtraBold,
              color = Color(0xFF3A1E00),
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        } else if (isUnlocked) {
          Icon(Icons.Filled.CheckCircle, contentDescription = "अनलॉक", tint = SwarMint, modifier = Modifier.size(16.dp))
        } else {
          Icon(Icons.Filled.Lock, contentDescription = "लॉक्ड", tint = Color(0xFF9F8CC2), modifier = Modifier.size(14.dp))
        }
      }

      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        CpRoyalLevelCrest(tier = tier, shimmerFraction = shimmerFraction, compact = true)

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = tier.titleHindi,
            style = MaterialTheme.typography.labelMedium.copy(
              brush = if (visuals.stage >= 3) titleBrush else null,
              fontWeight = FontWeight.ExtraBold,
            ),
            color = if (visuals.stage >= 3) Color.Unspecified else SwarGold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = if (tier.requiredXp == 0L) "शुरुआती स्तर" else "${SwarUserIdentity.formatIndianNumber(tier.requiredXp)} XP • ${visuals.rankTagHindi}",
            style = MaterialTheme.typography.labelSmall,
            color = if (visuals.stage >= 4) Color(0xFFFFE57F) else Color(0xFFCBB9EA),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        // Asset badges row inside card
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (config.seatCollisionUrl.isNotBlank()) {
            SmallCpTagChip("💞 टकराव", Color(0xFFE91E63))
          } else {
            SmallCpTagChip("💞 हार्ट", tier.primaryColor)
          }
          if (config.entryVideoUrl.isNotBlank()) {
            Spacer(modifier = Modifier.width(4.dp))
            SmallCpTagChip("🎬 एंट्री", SwarCyan)
          }
          if (config.typingBannerUrl.isNotBlank()) {
            Spacer(modifier = Modifier.width(4.dp))
            SmallCpTagChip("💬 पट्टी", SwarGold)
          }
        }

        // Bottom live strip (DP frame + Collision image + Setup/Open cue)
        Surface(
          color = if (visuals.stage >= 4) Color(0x881B0F02) else Color(0x660F0820),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(
              width = 0.9.dp,
              color = if (visuals.stage >= 3) SwarGold.copy(alpha = 0.55f) else tier.primaryColor.copy(alpha = 0.4f),
              shape = RoundedCornerShape(12.dp),
            ),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            FramedUserAvatar(
              url = sampleAvatarUrl,
              name = sampleDisplayName,
              avatarSize = 24.dp,
              frameUrl = config.avatarFrameUrl,
              borderColor = if (visuals.stage >= 3) SwarGold else tier.primaryColor,
              borderWidth = 1.2.dp,
            )
            if (config.seatCollisionUrl.isNotBlank()) {
              EnhancedMediaImage(
                model = config.seatCollisionUrl,
                contentDescription = "सीट टकराव एनीमेशन",
                modifier = Modifier
                  .size(24.dp)
                  .clip(CircleShape)
                  .border(1.dp, SwarGold, CircleShape),
                contentScale = ContentScale.Crop,
              )
            } else if (config.badgeUrl.isNotBlank()) {
              EnhancedMediaImage(
                model = config.badgeUrl,
                contentDescription = "CP बैज",
                modifier = Modifier
                  .size(24.dp)
                  .clip(CircleShape)
                  .border(1.dp, SwarGold, CircleShape),
                contentScale = ContentScale.Crop,
              )
            } else {
              Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = null,
                tint = if (visuals.stage >= 4) SwarGold else Color(0xFFFF4081),
                modifier = Modifier.size(18.dp),
              )
            }
            Surface(
              color = if (isAdminUser) Color(0xFF3D2469) else if (visuals.stage >= 4) Color(0xFF6B4200) else tier.primaryColor.copy(alpha = 0.24f),
              shape = RoundedCornerShape(8.dp),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Icon(
                  imageVector = if (isAdminUser) Icons.Filled.Settings else Icons.Filled.AutoAwesome,
                  contentDescription = null,
                  tint = if (isAdminUser) SwarCyan else SwarGold,
                  modifier = Modifier.size(11.dp),
                )
                Text(
                  text = if (isAdminUser) "अपलोड" else "खोलें",
                  fontSize = 10.sp,
                  color = Color.White,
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

@Composable
private fun SmallCpTagChip(label: String, accent: Color) {
  Surface(
    color = accent.copy(alpha = 0.2f),
    shape = RoundedCornerShape(6.dp),
    modifier = Modifier.border(0.6.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp)),
  ) {
    Text(
      text = label,
      fontSize = 8.sp,
      color = Color.White,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
      maxLines = 1,
    )
  }
}

@Composable
private fun CpUnlockedStyleTab(
  activeUserCpLevel: Int,
  cpLevelConfigs: Map<Int, CpLevelTierConfig>,
  sampleAvatarUrl: String,
  sampleDisplayName: String,
  equippedCpFrameLevel: Long,
  equippedCpTypingLevel: Long,
  equippedCpEntryVideoLevel: Long,
  equippedCpCollisionLevel: Long,
  onEquipCpCosmetic: (Long?, Long?, Long?, Long?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val unlocked = remember(activeUserCpLevel) {
    SwarUserIdentity.unlockedCpTiersForLevel(activeUserCpLevel)
  }
  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(bottom = 8.dp)
      .testTag("cp_style_customizer_panel"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = Color(0xFF23133D),
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, SwarGold.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (activeUserCpLevel > 0) "अनलॉक CP स्टाइल (Lv.1 ~ Lv.$activeUserCpLevel)" else "CP जोड़ी बनने पर स्टाइल अनलॉक होगा",
            style = MaterialTheme.typography.labelLarge,
            color = SwarGold,
            fontWeight = FontWeight.ExtraBold,
          )
          OutlinedButton(
            onClick = { onEquipCpCosmetic(0L, 0L, 0L, 0L) },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
              .height(36.dp)
              .testTag("cp_style_clear_all_button"),
          ) {
            Text("सादा करें", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
          }
        }
        val activeFrame = SwarUserIdentity.resolvedCpFrameUrl(activeUserCpLevel, cpLevelConfigs, equippedCpFrameLevel)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          FramedUserAvatar(
            url = sampleAvatarUrl,
            name = sampleDisplayName,
            avatarSize = 54.dp,
            frameUrl = activeFrame,
            borderColor = Color(0xFFFF4081),
            borderWidth = 2.dp,
          )
          Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("फ्रेम: ${cpChoiceLabel(equippedCpFrameLevel)}", style = MaterialTheme.typography.labelSmall, color = Color.White)
            Text("दिल-टकराव: ${cpChoiceLabel(equippedCpCollisionLevel)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF9EC2))
            Text("टाइपिंग पट्टी: ${cpChoiceLabel(equippedCpTypingLevel)}", style = MaterialTheme.typography.labelSmall, color = SwarGold)
            Text("एंट्री वीडियो: ${cpChoiceLabel(equippedCpEntryVideoLevel)}", style = MaterialTheme.typography.labelSmall, color = SwarCyan)
          }
        }
        val activeCpTyping = if (activeUserCpLevel > 0) {
          SwarUserIdentity.resolvedCpTypingBannerUrl(activeUserCpLevel, cpLevelConfigs, equippedCpTypingLevel)
        } else ""
        if (activeCpTyping.isNotBlank()) {
          TypingBannerChatBubble(
            senderName = sampleDisplayName.ifBlank { "Swar" },
            messageText = "CP Lv.$activeUserCpLevel गोल्डन टाइपिंग पट्टी सक्रिय ✨",
            badgeTag = "CP Lv.$activeUserCpLevel",
            bannerUrl = activeCpTyping,
            cpLevel = activeUserCpLevel,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        if (activeUserCpLevel > 0) {
          RoyalGoldenEntryBanner(
            senderName = sampleDisplayName.ifBlank { "Swar" },
            senderAvatarUrl = sampleAvatarUrl,
            entryLevel = activeUserCpLevel,
            frameUrl = activeFrame,
            compact = true,
            entryCategory = EntryPattiCategory.CP,
            cpLevel = activeUserCpLevel,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("cp_style_entry_patti_preview"),
          )
        }
      }
    }

    CpPickerGroup(
      title = "💞 सीट दिल-टकराव एनीमेशन (बाजू-बाजू सीट)",
      unlocked = unlocked,
      equippedLevel = equippedCpCollisionLevel,
      hasItem = { lvl -> cpLevelConfigs[lvl]?.seatCollisionUrl?.isNotBlank() == true || lvl >= 1 },
      tagPrefix = "cp_equip_collision",
      onSelect = { lvl -> onEquipCpCosmetic(null, null, null, lvl) },
    )
    CpPickerGroup(
      title = "👑 CP DP फ्रेम",
      unlocked = unlocked,
      equippedLevel = equippedCpFrameLevel,
      hasItem = { lvl -> cpLevelConfigs[lvl]?.avatarFrameUrl?.isNotBlank() == true },
      tagPrefix = "cp_equip_frame",
      onSelect = { lvl -> onEquipCpCosmetic(lvl, null, null, null) },
    )
    CpPickerGroup(
      title = "💬 CP गोल्डन टाइपिंग बॉक्स (Lv.1~Lv.20)",
      unlocked = unlocked,
      equippedLevel = equippedCpTypingLevel,
      hasItem = { lvl -> cpLevelConfigs[lvl]?.typingBannerUrl?.isNotBlank() == true || lvl >= 1 },
      tagPrefix = "cp_equip_typing",
      onSelect = { lvl -> onEquipCpCosmetic(null, lvl, null, null) },
    )
    CpPickerGroup(
      title = "🎬 CP एंट्री वीडियो",
      unlocked = unlocked,
      equippedLevel = equippedCpEntryVideoLevel,
      hasItem = { lvl -> cpLevelConfigs[lvl]?.entryVideoUrl?.isNotBlank() == true },
      tagPrefix = "cp_equip_entry",
      onSelect = { lvl -> onEquipCpCosmetic(null, null, lvl, null) },
    )
  }
}

private fun cpChoiceLabel(choice: Long): String = when {
  choice == 0L -> "सादा / बंद"
  choice > 0L -> "CP Lv.$choice ✓"
  else -> "ऑटो (उच्चतम)"
}

@Composable
private fun CpPickerGroup(
  title: String,
  unlocked: List<CpLevelTierSpec>,
  equippedLevel: Long,
  hasItem: (Int) -> Boolean,
  tagPrefix: String,
  onSelect: (Long) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color(0xFF1E1136),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, Color(0xFF3E2968), RoundedCornerShape(14.dp)),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Filled.Style, contentDescription = null, tint = SwarGold, modifier = Modifier.size(16.dp))
        Text(title, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = equippedLevel == 0L,
          onClick = { onSelect(0L) },
          label = { Text("सादा", fontSize = 11.sp) },
          modifier = Modifier.weight(1f).testTag("${tagPrefix}_0"),
        )
        FilterChip(
          selected = equippedLevel < 0L,
          onClick = { onSelect(-1L) },
          label = { Text("ऑटो", fontSize = 11.sp) },
          modifier = Modifier.weight(1f).testTag("${tagPrefix}_auto"),
        )
      }
      val matching = unlocked.filter { hasItem(it.cpLevel) }
      if (matching.isEmpty()) {
        Text(
          text = "इस श्रेणी में अभी कस्टम आइटम अपलोड नहीं है।",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFA796CC),
        )
      } else {
        matching.chunked(4).forEach { rowItems ->
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            rowItems.forEach { t ->
              FilterChip(
                selected = equippedLevel == t.cpLevel.toLong(),
                onClick = { onSelect(t.cpLevel.toLong()) },
                label = { Text("Lv.${t.cpLevel}", fontSize = 11.sp, maxLines = 1) },
                modifier = Modifier.weight(1f).testTag("${tagPrefix}_${t.cpLevel}"),
              )
            }
            repeat(4 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
          }
        }
      }
    }
  }
}

@Composable
fun CpLevelTierDetailConfiguratorDialog(
  tier: CpLevelTierSpec,
  config: CpLevelTierConfig,
  activeUserCpLevel: Int,
  isAdminUser: Boolean,
  isUploadingMedia: Boolean,
  sampleAvatarUrl: String,
  sampleDisplayName: String,
  partnerName: String,
  partnerAvatarUrl: String,
  equippedCpFrameLevel: Long,
  equippedCpTypingLevel: Long,
  equippedCpEntryVideoLevel: Long,
  equippedCpCollisionLevel: Long,
  onEquipCpCosmetic: (Long?, Long?, Long?, Long?) -> Unit,
  onSaveCpTierConfig: (
    cpLevel: Int,
    entryVideoLink: String,
    entryVideoUri: Uri?,
    frameLink: String,
    frameUri: Uri?,
    typingBannerLink: String,
    typingBannerUri: Uri?,
    badgeLink: String,
    badgeUri: Uri?,
    seatCollisionLink: String,
    seatCollisionUri: Uri?,
    collisionStyle: String,
    rewardCoins: Long,
    onDone: () -> Unit,
  ) -> Unit,
  isEntryVideoMuted: Boolean = false,
  onToggleEntryVideoMuted: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val isUnlocked = activeUserCpLevel >= tier.cpLevel
  var entryVideoLink by remember(tier.cpLevel, config.entryVideoUrl) { mutableStateOf(config.entryVideoUrl) }
  var entryVideoUri by remember(tier.cpLevel) { mutableStateOf<Uri?>(null) }

  var frameLink by remember(tier.cpLevel, config.avatarFrameUrl) { mutableStateOf(config.avatarFrameUrl) }
  var frameUri by remember(tier.cpLevel) { mutableStateOf<Uri?>(null) }

  var typingBannerLink by remember(tier.cpLevel, config.typingBannerUrl) { mutableStateOf(config.typingBannerUrl) }
  var typingBannerUri by remember(tier.cpLevel) { mutableStateOf<Uri?>(null) }

  var badgeLink by remember(tier.cpLevel, config.badgeUrl) { mutableStateOf(config.badgeUrl) }
  var badgeUri by remember(tier.cpLevel) { mutableStateOf<Uri?>(null) }

  var seatCollisionLink by remember(tier.cpLevel, config.seatCollisionUrl) { mutableStateOf(config.seatCollisionUrl) }
  var seatCollisionUri by remember(tier.cpLevel) { mutableStateOf<Uri?>(null) }

  var collisionStyle by remember(tier.cpLevel, config.collisionStyle) {
    mutableStateOf(config.collisionStyle.ifBlank { tier.defaultCollisionStyle })
  }
  var coinsInput by remember(tier.cpLevel, config.rewardCoins) {
    mutableStateOf(if (config.rewardCoins > 0L) config.rewardCoins.toString() else "")
  }

  val entryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) entryVideoUri = uri
  }
  val framePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) frameUri = uri
  }
  val typingPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) typingBannerUri = uri
  }
  val badgePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) badgeUri = uri
  }
  val collisionPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) seatCollisionUri = uri
  }

  val previewFrame = frameUri?.toString() ?: frameLink.trim()
  val previewBadge = badgeUri?.toString() ?: badgeLink.trim()
  val previewTyping = typingBannerUri?.toString() ?: typingBannerLink.trim()
  val previewVideo = entryVideoUri?.toString() ?: entryVideoLink.trim()
  val previewCollision = seatCollisionUri?.toString() ?: seatCollisionLink.trim()
  val parsedCoins = coinsInput.trim().toLongOrNull()?.coerceIn(0L, 999999L) ?: 0L

  val previewInfo = remember(tier) {
    SwarUserIdentity.cpLevelInfoFor(tier.requiredXp, System.currentTimeMillis())
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = Color(0xFF150C28),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .widthIn(max = 680.dp)
        .border(1.5.dp, Brush.linearGradient(listOf(tier.primaryColor, tier.secondaryColor)), RoundedCornerShape(24.dp))
        .testTag("cp_level_tier_detail_dialog"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${tier.badgeLabel} • ${tier.titleHindi}",
              style = MaterialTheme.typography.titleMedium,
              color = SwarGold,
              fontWeight = FontWeight.ExtraBold,
            )
            Text(
              text = if (isUnlocked) "अनलॉक ✓ • आवश्यक XP: ${SwarUserIdentity.formatIndianNumber(tier.requiredXp)}" else "लॉक्ड • अनलॉक लक्ष्य: ${SwarUserIdentity.formatIndianNumber(tier.requiredXp)} XP",
              style = MaterialTheme.typography.labelSmall,
              color = if (isUnlocked) SwarMint else Color(0xFFD5C4EC),
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .background(Color(0xFF2B1848))
              .testTag("close_cp_tier_detail_button"),
          ) {
            Icon(Icons.Filled.Close, contentDescription = "बंद करें", tint = Color.White)
          }
        }

        // Live Adjacent Seat Heart-Collision Preview
        Text(
          text = "💞 बाजू-बाजू सीट पर दिल-दिल टकराव लाइव प्रीव्यू:",
          style = MaterialTheme.typography.labelMedium,
          color = Color(0xFFFF80AB),
          fontWeight = FontWeight.Bold,
        )
        CpSeatCollisionPreviewStage(
          leftName = sampleDisplayName.ifBlank { "आप" },
          leftAvatarUrl = sampleAvatarUrl,
          rightName = partnerName,
          rightAvatarUrl = partnerAvatarUrl,
          info = previewInfo,
          customCollisionUrl = previewCollision,
          collisionStyle = collisionStyle,
          modifier = Modifier.fillMaxWidth(),
        )

        // Frame, Badge & Coins live strip
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
            FramedUserAvatar(
              url = sampleAvatarUrl,
              name = sampleDisplayName,
              avatarSize = 56.dp,
              frameUrl = previewFrame,
              borderColor = tier.primaryColor,
              borderWidth = 2.dp,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text("CP फ्रेम", style = MaterialTheme.typography.labelSmall, color = Color.White)
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
            if (previewBadge.isNotBlank()) {
              EnhancedMediaImage(
                model = previewBadge,
                contentDescription = "CP बैज",
                modifier = Modifier.size(50.dp).clip(CircleShape).border(1.5.dp, SwarGold, CircleShape),
                contentScale = ContentScale.Crop,
              )
            } else {
              Box(
                modifier = Modifier.size(50.dp).clip(CircleShape).background(Color(0xFF28164A)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = SwarGold, modifier = Modifier.size(26.dp))
              }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("CP बैज", style = MaterialTheme.typography.labelSmall, color = Color.White)
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
            Box(
              modifier = Modifier.size(50.dp).clip(CircleShape).background(SwarGold.copy(alpha = 0.16f)).border(1.5.dp, SwarGold, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = SwarGold, modifier = Modifier.size(26.dp))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(if (parsedCoins > 0L) "+$parsedCoins कॉइन" else "कॉइन 0", style = MaterialTheme.typography.labelSmall, color = SwarGold)
          }
        }

        val effectivePreviewTyping = previewTyping.ifBlank {
          SwarUserIdentity.builtinCpTypingBannerUrl(tier.cpLevel)
        }
        TypingBannerChatBubble(
          senderName = sampleDisplayName.ifBlank { "Swar" },
          messageText = "हमारी CP जोड़ी ${tier.badgeLabel} पर पहुँच गई! 💞",
          badgeTag = tier.badgeLabel,
          bannerUrl = effectivePreviewTyping,
          cpLevel = tier.cpLevel,
          modifier = Modifier.fillMaxWidth(),
        )

        if (previewVideo.isNotBlank()) {
          LevelEntryVideoPreviewBox(
            videoSource = previewVideo,
            entryLevel = tier.cpLevel,
            senderName = sampleDisplayName,
            senderAvatarUrl = sampleAvatarUrl,
            frameUrl = previewFrame,
            isMuted = isEntryVideoMuted,
            onToggleMute = onToggleEntryVideoMuted,
            entryCategory = EntryPattiCategory.CP,
            cpLevel = tier.cpLevel,
            partnerName = partnerName,
          )
        } else {
          Text(
            text = "💞 क • CP ${tier.badgeLabel} एंट्री पट्टी (लाइव प्रीव्यू):",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFFF9EC7),
            fontWeight = FontWeight.Bold,
          )
          RoyalGoldenEntryBanner(
            senderName = sampleDisplayName.ifBlank { "Swar" },
            senderAvatarUrl = sampleAvatarUrl,
            entryLevel = tier.cpLevel,
            frameUrl = previewFrame,
            compact = true,
            entryCategory = EntryPattiCategory.CP,
            cpLevel = tier.cpLevel,
            partnerName = partnerName,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("cp_card_entry_patti_preview_${tier.cpLevel}"),
          )
        }

        // User Equip Row for unlocked CP Level
        if (isUnlocked) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            val tierLong = tier.cpLevel.toLong()
            OutlinedButton(
              onClick = { onEquipCpCosmetic(null, null, null, if (equippedCpCollisionLevel == tierLong) 0L else tierLong) },
              modifier = Modifier.height(42.dp).testTag("equip_cp_collision_${tier.cpLevel}"),
            ) {
              Text(
                text = if (equippedCpCollisionLevel == tierLong) "दिल टकराव सक्रिय ✓" else "दिल टकराव लगाएं",
                fontSize = 11.sp,
                color = SwarMint,
                fontWeight = FontWeight.Bold,
              )
            }
            if (previewFrame.isNotBlank()) {
              OutlinedButton(
                onClick = { onEquipCpCosmetic(if (equippedCpFrameLevel == tierLong) 0L else tierLong, null, null, null) },
                modifier = Modifier.height(42.dp).testTag("equip_cp_frame_${tier.cpLevel}"),
              ) {
                Text(
                  text = if (equippedCpFrameLevel == tierLong) "फ्रेम पहना ✓" else "फ्रेम पहनें",
                  fontSize = 11.sp,
                  color = SwarGold,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
            OutlinedButton(
              onClick = { onEquipCpCosmetic(null, if (equippedCpTypingLevel == tierLong) 0L else tierLong, null, null) },
              modifier = Modifier.height(42.dp).testTag("equip_cp_typing_${tier.cpLevel}"),
            ) {
              Text(
                text = if (equippedCpTypingLevel == tierLong) "पट्टी सक्रिय ✓" else "पट्टी लगाएं",
                fontSize = 11.sp,
                color = SwarCyan,
                fontWeight = FontWeight.Bold,
              )
            }
            if (previewVideo.isNotBlank()) {
              OutlinedButton(
                onClick = { onEquipCpCosmetic(null, null, if (equippedCpEntryVideoLevel == tierLong) 0L else tierLong, null) },
                modifier = Modifier.height(42.dp).testTag("equip_cp_entry_${tier.cpLevel}"),
              ) {
                Text(
                  text = if (equippedCpEntryVideoLevel == tierLong) "एंट्री सक्रिय ✓" else "एंट्री चुनें",
                  fontSize = 11.sp,
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }

        // Admin Configurator: All 6 Uploads + Seat Heart-Collision Style Selector
        if (isAdminUser) {
          Text(
            text = "CP कार्ड सेटअप (दिल-टकराव + फ्रेम + एंट्री वीडियो + पट्टी + बैज)",
            style = MaterialTheme.typography.labelLarge,
            color = SwarGold,
            fontWeight = FontWeight.ExtraBold,
          )

          // Built-in Heart Collision Style chips
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            CP_COLLISION_STYLE_OPTIONS.forEach { (key, label) ->
              FilterChip(
                selected = collisionStyle == key,
                onClick = { collisionStyle = key },
                label = { Text(label, fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = Color(0xFFE91E63),
                  selectedLabelColor = Color.White,
                ),
                modifier = Modifier.testTag("cp_collision_style_$key"),
              )
            }
          }

          // 1. Seat Heart Collision Animation Upload (GIF / PNG / WebP)
          CpAssetUploadRow(
            value = seatCollisionLink,
            onValueChange = { seatCollisionLink = it },
            label = "सीट दिल-दिल टकराव एनीमेशन (GIF/PNG लिंक)",
            placeholder = "बाजू-बाजू सीट टकराव लिंक या अपलोड",
            uploadLabel = if (seatCollisionUri != null) "टकराव चुना ✓" else "टकराव अपलोड",
            icon = Icons.Filled.Favorite,
            accent = Color(0xFFFF4081),
            inputTag = "cp_tier_collision_input",
            buttonTag = "pick_cp_tier_collision_button",
            onPickClick = {
              collisionPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
          )

          // 2. CP Entry Video
          CpAssetUploadRow(
            value = entryVideoLink,
            onValueChange = { entryVideoLink = it },
            label = "CP एंट्री वीडियो लिंक",
            placeholder = "MP4 / Instagram / Pin",
            uploadLabel = if (entryVideoUri != null) "वीडियो चुना ✓" else "वीडियो अपलोड",
            icon = Icons.Filled.Movie,
            accent = SwarCyan,
            inputTag = "cp_tier_entry_video_input",
            buttonTag = "pick_cp_tier_entry_video_button",
            onPickClick = {
              entryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            },
          )

          // 3. CP DP Frame
          CpAssetUploadRow(
            value = frameLink,
            onValueChange = { frameLink = it },
            label = "CP DP फ्रेम लिंक",
            placeholder = "GIF / PNG / WebP",
            uploadLabel = if (frameUri != null) "फ्रेम चुना ✓" else "फ्रेम अपलोड",
            icon = Icons.Filled.AutoAwesome,
            accent = SwarGold,
            inputTag = "cp_tier_frame_input",
            buttonTag = "pick_cp_tier_frame_button",
            onPickClick = {
              framePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
          )

          // 4. CP Typing Banner
          CpAssetUploadRow(
            value = typingBannerLink,
            onValueChange = { typingBannerLink = it },
            label = "CP टाइपिंग पट्टी लिंक",
            placeholder = "GIF / PNG / WebP",
            uploadLabel = if (typingBannerUri != null) "पट्टी चुनी ✓" else "पट्टी अपलोड",
            icon = Icons.AutoMirrored.Filled.Message,
            accent = SwarGold,
            inputTag = "cp_tier_typing_banner_input",
            buttonTag = "pick_cp_tier_typing_banner_button",
            onPickClick = {
              typingPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
          )

          // 5. CP Badge & Coins Row
          CpAssetUploadRow(
            value = badgeLink,
            onValueChange = { badgeLink = it },
            label = "CP बैज / पदक लिंक",
            placeholder = "GIF / PNG लिंक",
            uploadLabel = if (badgeUri != null) "बैज चुना ✓" else "बैज अपलोड",
            icon = Icons.Filled.Link,
            accent = SwarMint,
            inputTag = "cp_tier_badge_input",
            buttonTag = "pick_cp_tier_badge_button",
            onPickClick = {
              badgePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
          )

          OutlinedTextField(
            value = coinsInput,
            onValueChange = { raw -> coinsInput = raw.filter { it.isDigit() }.take(6) },
            label = { Text("CP स्तर बोनस कॉइंस") },
            placeholder = { Text("जैसे 2000") },
            leadingIcon = { Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = SwarGold) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
              focusedBorderColor = SwarCyan,
              unfocusedBorderColor = Color(0xFF473E78),
              focusedLabelColor = SwarCyan,
              unfocusedLabelColor = Color(0xFFB5ACDE),
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("cp_tier_coins_input"),
          )

          Button(
            onClick = {
              onSaveCpTierConfig(
                tier.cpLevel,
                entryVideoLink,
                entryVideoUri,
                frameLink,
                frameUri,
                typingBannerLink,
                typingBannerUri,
                badgeLink,
                badgeUri,
                seatCollisionLink,
                seatCollisionUri,
                collisionStyle,
                parsedCoins,
                onDismiss,
              )
            },
            enabled = !isUploadingMedia,
            colors = ButtonDefaults.buttonColors(containerColor = SwarCoral, contentColor = Color.White),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(50.dp)
              .testTag("save_cp_level_config_button"),
          ) {
            if (isUploadingMedia) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
              Spacer(modifier = Modifier.width(8.dp))
              Text("अपलोड व सेव हो रहा है...", fontWeight = FontWeight.Bold)
            } else {
              Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("सेव व लाइव करें (CP Lv.${tier.cpLevel}) ✓", fontWeight = FontWeight.ExtraBold)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CpAssetUploadRow(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  placeholder: String,
  uploadLabel: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  accent: Color,
  inputTag: String,
  buttonTag: String,
  onPickClick: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    OutlinedTextField(
      value = value,
      onValueChange = onValueChange,
      label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
      placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
      leadingIcon = { Icon(icon, contentDescription = null, tint = accent) },
      singleLine = true,
      colors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = SwarCyan,
        unfocusedBorderColor = Color(0xFF473E78),
        focusedLabelColor = SwarCyan,
        unfocusedLabelColor = Color(0xFFB5ACDE),
      ),
      modifier = Modifier
        .weight(1f)
        .testTag(inputTag),
    )
    OutlinedButton(
      onClick = onPickClick,
      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
      modifier = Modifier
        .height(52.dp)
        .testTag(buttonTag),
    ) {
      Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
      Spacer(modifier = Modifier.width(4.dp))
      Text(uploadLabel, color = Color.White, fontSize = 11.sp, maxLines = 1)
    }
  }
}
