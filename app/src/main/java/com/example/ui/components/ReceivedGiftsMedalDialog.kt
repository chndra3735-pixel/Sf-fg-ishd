package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import com.example.data.model.GiftCatalogItem
import com.example.data.model.GiftEvent
import com.example.data.model.ReceivedGiftMedalSummary
import com.example.data.model.SwarCatalogDefaults
import com.example.data.model.SwarUserIdentity
import com.example.data.repository.AuditDateLocationHelper
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarDeepNight
import com.example.ui.theme.SwarGold
import com.example.ui.theme.SwarStageIndigo

@Composable
fun ReceivedGiftsMedalDialog(
  recipientName: String,
  receivedGifts: List<GiftEvent>,
  giftCatalog: List<GiftCatalogItem> = emptyList(),
  onDismiss: () -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var selectedGiftKeyFilter by remember { mutableStateOf<String?>(null) }

  val summaries = remember(receivedGifts, giftCatalog) {
    SwarCatalogDefaults.aggregateReceivedGiftMedals(
      events = receivedGifts,
      giftCatalog = giftCatalog,
    )
  }
  val catalogById = remember(giftCatalog) {
    giftCatalog.filter { it.id.isNotBlank() }.associateBy { it.id }
  }
  val totalQuantity = remember(receivedGifts) {
    receivedGifts.sumOf { it.quantity.coerceAtLeast(1L) }
  }
  val uniqueSendersCount = remember(receivedGifts) {
    receivedGifts.mapNotNull { it.senderUid.trim().ifBlank { it.senderName.trim() }.ifBlank { null } }
      .distinct()
      .size
  }

  val filteredHistory = remember(receivedGifts, selectedGiftKeyFilter) {
    val keyFilter = selectedGiftKeyFilter
    if (keyFilter.isNullOrBlank()) {
      receivedGifts
    } else {
      receivedGifts.filter { ev ->
        val evKey = ev.giftId.trim().takeIf { it.isNotBlank() && it != "builtin_gift" }
          ?: "${ev.giftName.trim().ifBlank { "गिफ्ट" }}::${ev.giftEmoji.trim()}"
        evKey == keyFilter
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = Color(0xFF120C28),
      tonalElevation = 8.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 22.dp)
        .widthIn(max = 520.dp)
        .heightIn(max = 680.dp)
        .border(1.2.dp, SwarGold.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
        .testTag("received_gifts_medal_dialog"),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Golden Hero Header
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              Brush.horizontalGradient(
                listOf(SwarDeepNight, SwarStageIndigo, Color(0xFF3F236E))
              )
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = SwarGold.copy(alpha = 0.18f),
                modifier = Modifier
                  .size(40.dp)
                  .border(1.dp, SwarGold.copy(alpha = 0.65f), CircleShape),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.MilitaryTech,
                    contentDescription = "पदक",
                    tint = SwarGold,
                    modifier = Modifier.size(24.dp),
                  )
                }
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${recipientName.ifBlank { "मेरे" }} • गिफ्ट पदक",
                  style = MaterialTheme.typography.titleMedium,
                  color = Color.White,
                  fontWeight = FontWeight.ExtraBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "प्राप्त हुए सभी गिफ्ट्स और भेजने वालों की सूची",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFFE3D8FF),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(
                onClick = onDismiss,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("medal_dialog_close_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "बंद करें",
                  tint = Color.White,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              MedalStatPill(
                label = "कुल गिफ्ट",
                value = SwarUserIdentity.formatIndianNumber(totalQuantity),
                accent = SwarGold,
                modifier = Modifier
                  .weight(1f)
                  .testTag("medal_total_gifts_pill"),
              )
              MedalStatPill(
                label = "पदक प्रकार",
                value = "${summaries.size}",
                accent = SwarCyan,
                modifier = Modifier
                  .weight(1f)
                  .testTag("medal_unique_gifts_pill"),
              )
              MedalStatPill(
                label = "भेजने वाले",
                value = "$uniqueSendersCount",
                accent = Color(0xFFFF80AB),
                modifier = Modifier
                  .weight(1f)
                  .testTag("medal_senders_count_pill"),
              )
            }
          }
        }

        TabRow(
          selectedTabIndex = selectedTab,
          containerColor = Color(0xFF1A1236),
          contentColor = SwarGold,
        ) {
          Tab(
            selected = selectedTab == 0,
            onClick = {
              selectedTab = 0
              selectedGiftKeyFilter = null
            },
            text = {
              Text(
                text = "गिफ्ट पदक (${summaries.size})",
                fontWeight = FontWeight.Bold,
                maxLines = 1,
              )
            },
            modifier = Modifier.testTag("medal_tab_collection"),
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = {
              Text(
                text = "किसने भेजा (${receivedGifts.size})",
                fontWeight = FontWeight.Bold,
                maxLines = 1,
              )
            },
            modifier = Modifier.testTag("medal_tab_history"),
          )
        }

        if (receivedGifts.isEmpty()) {
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(24.dp)
              .testTag("medal_empty_state"),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = SwarGold.copy(alpha = 0.14f),
                modifier = Modifier.size(64.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.MilitaryTech,
                    contentDescription = null,
                    tint = SwarGold,
                    modifier = Modifier.size(36.dp),
                  )
                }
              }
              Text(
                text = "अभी तक कोई गिफ्ट प्राप्त नहीं हुआ है",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
              )
              Text(
                text = "जब कोई दूसरा यूज़र लाइव रूम में आपको गिफ्ट भेजेगा, तो वह सभी गिफ्ट इस पदक क्षेत्र में जुड़कर दिखेंगे।",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFB7AED6),
                textAlign = TextAlign.Center,
              )
            }
          }
        } else if (selectedTab == 0) {
          LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .testTag("medal_gifts_grid"),
          ) {
            items(summaries, key = { it.key }) { item ->
              MedalGiftSummaryCard(
                summary = item,
                onClick = {
                  selectedGiftKeyFilter = item.key
                  selectedTab = 1
                },
              )
            }
          }
        } else {
          Column(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
          ) {
            val activeFilter = selectedGiftKeyFilter
            if (!activeFilter.isNullOrBlank()) {
              val matchingName = summaries.firstOrNull { it.key == activeFilter }?.giftName.orEmpty()
              Surface(
                color = SwarGold.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 8.dp)
                  .clickable { selectedGiftKeyFilter = null }
                  .testTag("medal_clear_filter_chip"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = "फ़िल्टर: ${matchingName.ifBlank { "चयनित गिफ्ट" }} (${filteredHistory.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = SwarGold,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = "सभी दिखाएं ✕",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }

            LazyColumn(
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("medal_history_list"),
            ) {
              items(filteredHistory, key = { it.id.ifBlank { "${it.senderUid}_${it.giftId}_${it.createdAt}" } }) { event ->
                val catItem = catalogById[event.giftId]
                val thumbUrl = catItem?.thumbnailUrl?.trim()?.takeIf { it.isNotBlank() }
                  ?: catItem?.takeIf { it.mediaType == "image" && it.mediaUrl.isNotBlank() }?.mediaUrl?.trim()
                  ?: event.takeIf { it.giftMediaType == "image" && it.giftMediaUrl.isNotBlank() }?.giftMediaUrl?.trim()
                  ?: ""
                MedalGiftHistoryRow(
                  event = event,
                  resolvedThumbUrl = thumbUrl,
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
private fun MedalStatPill(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = Color.White.copy(alpha = 0.08f),
    modifier = modifier.border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(12.dp)),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        color = accent,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = Color(0xFFD6CFF2),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun MedalGiftSummaryCard(
  summary: ReceivedGiftMedalSummary,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF1E163D),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, SwarGold.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
      .clip(RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
      .testTag("medal_gift_card_${summary.key}"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(8.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Box(
          modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Color(0xFF2B2054))
            .border(1.2.dp, SwarGold.copy(alpha = 0.5f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          if (summary.giftMediaUrl.isNotBlank()) {
            AsyncImage(
              model = summary.giftMediaUrl,
              contentDescription = summary.giftName,
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape),
            )
          } else {
            Text(summary.giftEmoji.ifBlank { "🎁" }, fontSize = 28.sp)
          }
        }
        Text(
          text = summary.giftName,
          style = MaterialTheme.typography.labelMedium,
          color = Color.White,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
        )
        Text(
          text = if (summary.senderCount > 1) {
            "${summary.latestSenderName} +${summary.senderCount - 1}"
          } else {
            summary.latestSenderName
          },
          style = MaterialTheme.typography.labelSmall,
          fontSize = 10.sp,
          color = Color(0xFFBFE7FF),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (summary.unitCoinCost > 0L) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            CoinEmblem(sizeDp = 12)
            Text(
              text = SwarUserIdentity.formatIndianNumber(summary.unitCoinCost),
              style = MaterialTheme.typography.labelSmall,
              fontSize = 10.sp,
              color = SwarGold,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(999.dp),
        color = SwarGold,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .testTag("medal_gift_count_${summary.key}"),
      ) {
        Text(
          text = "x${summary.totalQuantity}",
          style = MaterialTheme.typography.labelSmall,
          fontSize = 10.sp,
          color = Color(0xFF281600),
          fontWeight = FontWeight.ExtraBold,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }
  }
}

@Composable
private fun MedalGiftHistoryRow(
  event: GiftEvent,
  resolvedThumbUrl: String,
) {
  val timeLabel = event.createdAt?.toDate()?.time?.let {
    AuditDateLocationHelper.formatTimeDisplay(it)
  }.orEmpty()
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color(0xFF1D153A),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, Color(0xFF342764), RoundedCornerShape(14.dp))
      .testTag("medal_history_item_${event.id}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      UserAvatar(
        url = event.senderAvatarUrl,
        name = event.senderName.ifBlank { "Swar User" },
        size = 42.dp,
        borderColor = SwarGold,
        borderWidth = 1.2.dp,
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = "${event.senderName.ifBlank { "यूज़र" }} ने भेजा",
          style = MaterialTheme.typography.titleSmall,
          color = Color.White,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = buildString {
            append(event.giftName.ifBlank { "गिफ्ट" })
            append(" x${event.quantity.coerceAtLeast(1L)}")
            if (event.roomTitle.isNotBlank()) {
              append(" • ${event.roomTitle}")
            }
          },
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFCFBFFF),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (timeLabel.isNotBlank()) {
          Text(
            text = timeLabel,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = Color(0xFF9488BA),
          )
        }
      }
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color(0xFF2B2054))
            .border(1.dp, SwarGold.copy(alpha = 0.45f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          if (resolvedThumbUrl.isNotBlank()) {
            AsyncImage(
              model = resolvedThumbUrl,
              contentDescription = event.giftName,
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape),
            )
          } else {
            Text(event.giftEmoji.ifBlank { "🎁" }, fontSize = 20.sp)
          }
        }
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = SwarGold.copy(alpha = 0.2f),
        ) {
          Text(
            text = "x${event.quantity.coerceAtLeast(1L)}",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = SwarGold,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
          )
        }
      }
    }
  }
}
