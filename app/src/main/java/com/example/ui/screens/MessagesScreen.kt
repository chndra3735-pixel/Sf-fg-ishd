package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.BlockedUserRecord
import com.example.data.model.Conversation
import com.example.data.model.CpLevelTierConfig
import com.example.data.model.CpRelationship
import com.example.data.model.DirectMessage
import com.example.data.model.LevelTierConfig
import com.example.data.model.SvipSystem
import com.example.data.model.SwarUserIdentity
import com.example.data.model.UserProfile
import com.example.ui.components.BlockedUsersListDialog
import com.example.ui.components.TypingBannerChatBubble
import com.example.ui.components.UserAvatar
import com.example.ui.theme.SwarCoral
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarDeepNight
import com.example.ui.theme.SwarMint
import com.example.ui.viewmodel.UiState

@Composable
fun MessagesScreen(
  conversationsState: UiState<List<Conversation>>,
  activeConversationId: String?,
  directMessages: List<DirectMessage>,
  currentUserId: String,
  onOpenConversation: (String) -> Unit,
  onCloseConversation: () -> Unit,
  onSendDirectMessage: (Conversation, String) -> Unit,
  isUploadingMedia: Boolean = false,
  onSendDirectImage: (Conversation, Uri) -> Unit = { _, _ -> },
  blockedUserIds: Set<String> = emptySet(),
  blockedByUserIds: Set<String> = emptySet(),
  blockedUsers: List<BlockedUserRecord> = emptyList(),
  onUnblockUser: (uid: String, displayName: String) -> Unit = { _, _ -> },
  ownProfile: UserProfile? = null,
  userProfiles: Map<String, UserProfile> = emptyMap(),
  acceptedCpLinks: List<CpRelationship> = emptyList(),
  levelConfigs: Map<Int, LevelTierConfig> = emptyMap(),
  cpLevelConfigs: Map<Int, CpLevelTierConfig> = emptyMap(),
  onRequestUserProfile: (String) -> Unit = {},
) {
  val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
  val activeConversation = conversations.firstOrNull { it.id == activeConversationId }
  var showBlockedUsersDialog by remember { mutableStateOf(false) }

  if (activeConversation != null) {
    val otherUid = activeConversation.participantUids.firstOrNull { it != currentUserId }.orEmpty()
    val otherName = activeConversation.participantNames[otherUid].orEmpty().ifBlank { "Swar Friend" }
    DirectChatThreadView(
      conversation = activeConversation,
      messages = directMessages,
      currentUserId = currentUserId,
      ownProfile = ownProfile,
      userProfiles = userProfiles,
      acceptedCpLinks = acceptedCpLinks,
      levelConfigs = levelConfigs,
      cpLevelConfigs = cpLevelConfigs,
      onRequestUserProfile = onRequestUserProfile,
      isUploadingMedia = isUploadingMedia,
      isBlockedByMe = otherUid in blockedUserIds,
      isBlockedByOther = otherUid in blockedByUserIds,
      onUnblock = { onUnblockUser(otherUid, otherName) },
      onBack = onCloseConversation,
      onSend = { text -> onSendDirectMessage(activeConversation, text) },
      onSendImage = { uri -> onSendDirectImage(activeConversation, uri) },
    )
    return
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "रीयल-टाइम संदेश",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "वॉइस रूम दोस्तों के साथ सीधे टेक्स्ट चैट करें",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      OutlinedButton(
        onClick = { showBlockedUsersDialog = true },
        border = BorderStroke(1.dp, SwarCoral.copy(alpha = 0.55f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = SwarCoral),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("messages_blocked_users_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Block,
          contentDescription = "ब्लॉक लिस्ट",
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = "ब्लॉक (${blockedUsers.size})",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
        )
      }
    }

    when (conversationsState) {
      is UiState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = SwarCyan)
        }
      }
      is UiState.Error -> {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          Text(conversationsState.message, color = MaterialTheme.colorScheme.error)
        }
      }
      is UiState.Success -> {
        if (conversations.isEmpty()) {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Chat,
              contentDescription = null,
              tint = SwarCyan,
              modifier = Modifier.size(56.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text = "कोई निजी बातचीत नहीं है",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "किसी भी वॉइस रूम में होस्ट या सीट के सदस्य पर टैप करके तुरंत रीयल-टाइम चैट शुरू करें।",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          LazyColumn(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            items(conversations, key = { it.id }) { convo ->
              val otherUid = convo.participantUids.firstOrNull { it != currentUserId }.orEmpty()
              val otherName = convo.participantNames[otherUid].orEmpty().ifBlank { "Swar Friend" }
              val otherAvatar = convo.participantAvatars[otherUid].orEmpty()

              Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onOpenConversation(convo.id) },
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  UserAvatar(
                    url = otherAvatar,
                    name = otherName,
                    size = 48.dp,
                    borderColor = SwarCyan,
                    borderWidth = 1.5.dp,
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        text = otherName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                      )
                      if (otherUid in blockedUserIds || otherUid in blockedByUserIds) {
                        Surface(
                          color = SwarCoral.copy(alpha = 0.14f),
                          shape = RoundedCornerShape(8.dp),
                        ) {
                          Text(
                            text = if (otherUid in blockedUserIds) "ब्लॉक किया" else "ब्लॉक्ड",
                            style = MaterialTheme.typography.labelSmall,
                            color = SwarCoral,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                          )
                        }
                      }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                      text = convo.lastMessage,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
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

  if (showBlockedUsersDialog) {
    BlockedUsersListDialog(
      blockedUsers = blockedUsers,
      onUnblock = onUnblockUser,
      onDismiss = { showBlockedUsersDialog = false },
    )
  }
}

@Composable
private fun DirectChatThreadView(
  conversation: Conversation,
  messages: List<DirectMessage>,
  currentUserId: String,
  ownProfile: UserProfile?,
  userProfiles: Map<String, UserProfile>,
  acceptedCpLinks: List<CpRelationship>,
  levelConfigs: Map<Int, LevelTierConfig>,
  cpLevelConfigs: Map<Int, CpLevelTierConfig>,
  onRequestUserProfile: (String) -> Unit,
  isUploadingMedia: Boolean,
  isBlockedByMe: Boolean,
  isBlockedByOther: Boolean,
  onUnblock: () -> Unit,
  onBack: () -> Unit,
  onSend: (String) -> Unit,
  onSendImage: (Uri) -> Unit,
) {
  BackHandler(onBack = onBack)

  val otherUid = conversation.participantUids.firstOrNull { it != currentUserId }.orEmpty()
  val otherName = conversation.participantNames[otherUid].orEmpty().ifBlank { "Swar Friend" }
  val otherAvatar = conversation.participantAvatars[otherUid].orEmpty()
  var inputText by remember { mutableStateOf("") }
  val listState = rememberLazyListState()

  LaunchedEffect(otherUid) {
    if (otherUid.isNotBlank() && otherUid != currentUserId && otherUid !in userProfiles) {
      onRequestUserProfile(otherUid)
    }
  }

  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = { uri -> uri?.let(onSendImage) },
  )

  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  val resolveProfileForSender: (String) -> UserProfile? = { uid ->
    if (uid == currentUserId) {
      ownProfile ?: userProfiles[currentUserId]
    } else {
      userProfiles[uid]
    }
  }

  val ownResolvedProfile = resolveProfileForSender(currentUserId)
  val ownHp = SwarUserIdentity.effectiveHpForProfile(ownResolvedProfile)
  val ownLevel = SwarUserIdentity.levelForCoins(ownHp).level
  val ownSvipLevel = SvipSystem.statusForProfile(ownResolvedProfile).activeLevel
  val ownCpRel = SwarUserIdentity.findAcceptedCpForUser(currentUserId, acceptedCpLinks)
  val ownCpLevel = ownCpRel?.let { SwarUserIdentity.cpLevelInfoFor(it.cpXp, it.acceptedAtMs).level } ?: 0
  val ownAppearance = remember(
    ownLevel,
    ownSvipLevel,
    ownCpLevel,
    levelConfigs,
    cpLevelConfigs,
    ownResolvedProfile?.equippedTypingLevel,
    ownResolvedProfile?.equippedCpTypingLevel,
  ) {
    SwarUserIdentity.resolvedUniversalTypingAppearance(
      senderLevel = ownLevel,
      svipLevel = ownSvipLevel,
      cpLevel = ownCpLevel,
      levelConfigs = levelConfigs,
      cpLevelConfigs = cpLevelConfigs,
      equippedTypingLevel = ownResolvedProfile?.equippedTypingLevel ?: -1L,
      equippedCpTypingLevel = ownResolvedProfile?.equippedCpTypingLevel ?: -1L,
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .imePadding(),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 2.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
        }
        UserAvatar(url = otherAvatar, name = otherName, size = 38.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(text = otherName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            text = "रीयल-टाइम चैट",
            style = MaterialTheme.typography.labelSmall,
            color = SwarCyan,
          )
        }
      }
    }

    LazyColumn(
      state = listState,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(messages, key = { it.id.ifBlank { "${it.senderUid}_${it.text.hashCode()}" } }) { msg ->
        if (msg.senderUid.isNotBlank() && msg.senderUid != currentUserId && msg.senderUid !in userProfiles) {
          LaunchedEffect(msg.senderUid) {
            onRequestUserProfile(msg.senderUid)
          }
        }
        val isMine = msg.senderUid == currentUserId
        val senderProfile = resolveProfileForSender(msg.senderUid)
        val senderHp = SwarUserIdentity.effectiveHpForProfile(senderProfile)
        val senderLevel = SwarUserIdentity.levelForCoins(senderHp).level
        val senderSvipLevel = SvipSystem.statusForProfile(senderProfile).activeLevel
        val senderCpRel = SwarUserIdentity.findAcceptedCpForUser(msg.senderUid, acceptedCpLinks)
        val senderCpLevel = senderCpRel?.let { SwarUserIdentity.cpLevelInfoFor(it.cpXp, it.acceptedAtMs).level } ?: 0
        val senderAppearance = SwarUserIdentity.resolvedUniversalTypingAppearance(
          senderLevel = senderLevel,
          svipLevel = senderSvipLevel,
          cpLevel = senderCpLevel,
          levelConfigs = levelConfigs,
          cpLevelConfigs = cpLevelConfigs,
          equippedTypingLevel = senderProfile?.equippedTypingLevel ?: -1L,
          equippedCpTypingLevel = senderProfile?.equippedCpTypingLevel ?: -1L,
        )
        val senderBadgeTag = when {
          senderSvipLevel > 0 -> "SVIP$senderSvipLevel • LV.$senderLevel"
          senderCpLevel > 0 -> "CP Lv.$senderCpLevel • LV.$senderLevel"
          else -> "LV.$senderLevel"
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        ) {
          TypingBannerChatBubble(
            senderName = msg.senderName,
            messageText = msg.text,
            badgeTag = senderBadgeTag,
            bannerUrl = senderAppearance.bannerUrl,
            senderLevel = senderAppearance.senderLevel,
            svipLevel = senderAppearance.svipLevel,
            cpLevel = senderAppearance.cpLevel,
            mediaUrl = msg.mediaUrl,
            isOutgoing = isMine,
            showSenderPrefix = false,
            modifier = Modifier
              .widthIn(max = 290.dp)
              .testTag("dm_message_typing_banner_${msg.id}"),
          )
        }
      }
    }

    if (isBlockedByMe || isBlockedByOther) {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("dm_blocked_banner"),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Block,
            contentDescription = "ब्लॉक स्थिति",
            tint = SwarCoral,
            modifier = Modifier.size(22.dp),
          )
          Text(
            text = if (isBlockedByMe) {
              "आपने इस यूज़र को ब्लॉक किया है। मैसेज भेजने के लिए अनब्लॉक करें।"
            } else {
              "इस यूज़र ने आपको ब्लॉक किया है। आप यहाँ मैसेज या फ़ोटो नहीं भेज सकते।"
            },
            style = MaterialTheme.typography.bodySmall,
            color = SwarCoral,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
          )
          if (isBlockedByMe) {
            OutlinedButton(
              onClick = onUnblock,
              border = BorderStroke(1.dp, SwarMint.copy(alpha = 0.8f)),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("dm_unblock_button"),
            ) {
              Text("अनब्लॉक करें", color = Color(0xFF0A8754), fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    } else {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surface),
      ) {
        if (ownAppearance.bannerUrl.isNotBlank()) {
          val ownBadgeTag = when {
            ownSvipLevel > 0 -> "SVIP$ownSvipLevel • LV.$ownLevel"
            ownCpLevel > 0 -> "CP Lv.$ownCpLevel • LV.$ownLevel"
            else -> "LV.$ownLevel"
          }
          TypingBannerChatBubble(
            senderName = ownResolvedProfile?.displayName?.ifBlank { "आप" } ?: "आप",
            messageText = inputText.ifBlank { "${ownAppearance.rankTitle} ✨" },
            badgeTag = ownBadgeTag,
            bannerUrl = ownAppearance.bannerUrl,
            senderLevel = ownAppearance.senderLevel,
            svipLevel = ownAppearance.svipLevel,
            cpLevel = ownAppearance.cpLevel,
            isOutgoing = true,
            showSenderPrefix = false,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 6.dp)
              .testTag("dm_live_typing_preview"),
          )
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = {
              photoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            enabled = !isUploadingMedia,
            modifier = Modifier
              .size(48.dp)
              .testTag("dm_pick_image_button"),
          ) {
            if (isUploadingMedia) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = SwarCyan)
            } else {
              Icon(
                imageVector = Icons.Filled.PhotoLibrary,
                contentDescription = "DP / फ़ोटो भेजें",
                tint = Color(0xFF006CB5),
              )
            }
          }
          OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it.take(1000) },
            placeholder = { Text("संदेश लिखें...") },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("dm_input"),
          )
          Spacer(modifier = Modifier.width(8.dp))
          IconButton(
            onClick = {
              if (inputText.isNotBlank()) {
                onSend(inputText)
                inputText = ""
              }
            },
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(SwarCyan)
              .testTag("dm_send_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "भेजें", tint = SwarDeepNight)
          }
        }
      }
    }
  }
}
