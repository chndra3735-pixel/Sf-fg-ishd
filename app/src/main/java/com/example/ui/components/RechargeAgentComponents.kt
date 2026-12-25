package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.AdminCoinGrantSummary
import com.example.data.model.RechargeAgentRecord
import com.example.data.model.SwarUserIdentity
import com.example.data.model.WalletRechargePack
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarDeepNight
import com.example.ui.theme.SwarGold
import com.example.ui.theme.SwarViolet

/**
 * Super Admin card inside AdminUserAuditDialog to grant or revoke
 * **recharge-only** access for another user by their 10-digit numeric ID.
 */
@Composable
internal fun AdminRechargeAgentsCard(
  agents: List<RechargeAgentRecord>,
  isUpdating: Boolean,
  onGrantAgentById: (String) -> Unit,
  onRevokeAgent: (String) -> Unit,
) {
  var agentIdInput by remember { mutableStateOf("") }
  val cleanId = agentIdInput.filter { it.isDigit() }.take(10)
  val isValidId = cleanId.length == 10

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = Color.White),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.2.dp, Color(0xFF00A8E8).copy(alpha = 0.55f), RoundedCornerShape(16.dp))
      .testTag("admin_recharge_agents_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = Color(0xFF00A8E8).copy(alpha = 0.16f),
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.AdminPanelSettings,
              contentDescription = null,
              tint = Color(0xFF0077B6),
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "रिचार्ज एजेंट एक्सेस (सिर्फ रिचार्ज)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF14182E),
          )
          Text(
            text = "किसी भी 10 अंकों की ID को केवल रिचार्ज करने का अधिकार दें। ऑडिट/ब्लॉक/सेटिंग एक्सेस नहीं मिलेगा।",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF5D667D),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = cleanId,
          onValueChange = { raw -> agentIdInput = raw.filter { it.isDigit() }.take(10) },
          label = { Text("10 अंकों की यूज़र ID") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier
            .weight(1f)
            .testTag("admin_recharge_agent_id_input"),
        )
        Button(
          onClick = {
            if (isValidId) {
              onGrantAgentById(cleanId)
              agentIdInput = ""
            }
          },
          enabled = isValidId && !isUpdating,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF0077B6),
            contentColor = Color.White,
          ),
          modifier = Modifier
            .height(52.dp)
            .testTag("admin_grant_recharge_agent_button"),
        ) {
          if (isUpdating) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = Color.White,
            )
          } else {
            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("जोड़ें", fontWeight = FontWeight.Bold)
          }
        }
      }

      if (agents.isEmpty()) {
        Text(
          text = "अभी कोई रिचार्ज एजेंट नहीं जोड़ा गया है।",
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFF7B849B),
        )
      } else {
        HorizontalDivider(color = Color(0xFFE6ECF5))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          agents.forEach { agent ->
            val cleanName = SwarUserIdentity.sanitizePublicDisplayName(agent.displayName, "Swar User")
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color(0xFFF3F8FD),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_recharge_agent_row_${agent.numericId}"),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                if (agent.avatarUrl.isNotBlank()) {
                  AsyncImage(
                    model = agent.avatarUrl,
                    contentDescription = cleanName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                      .size(36.dp)
                      .clip(CircleShape),
                  )
                } else {
                  Box(
                    modifier = Modifier
                      .size(36.dp)
                      .clip(CircleShape)
                      .background(Brush.linearGradient(listOf(SwarCyan, SwarViolet))),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = cleanName.take(1).uppercase(),
                      color = Color.White,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = cleanName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF14182E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "ID: ${agent.numericId} • केवल रिचार्ज",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF0077B6),
                  )
                }
                IconButton(
                  onClick = { onRevokeAgent(agent.agentUid) },
                  enabled = !isUpdating,
                  modifier = Modifier.testTag("admin_revoke_agent_${agent.numericId}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.PersonRemove,
                    contentDescription = "एजेंट एक्सेस हटाएं",
                    tint = Color(0xFFD63649),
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

/**
 * Restricted Recharge-Only dialog for delegated agents.
 * Contains ONLY 10-digit ID lookup, Coin top-up, ₹ SVIP recharge, and quick recharge packs.
 * No audit logs, user blocking, resets, level edits, or app configuration panels are shown.
 */
@Composable
fun RechargeAgentOnlyDialog(
  isGrantingCoins: Boolean,
  isRecordingSvipRecharge: Boolean,
  lastCoinGrantSummary: AdminCoinGrantSummary?,
  onLookupCoinTargetById: (String) -> Unit,
  onGrantCoinsById: (String, String) -> Unit,
  onRecordSvipRechargeById: (numericId: String, amountInrText: String, bonusCoinsText: String) -> Unit,
  onAdminRechargeWalletPack: (numericId: String, pack: WalletRechargePack) -> Unit,
  onDismiss: () -> Unit,
) {
  var coinIdInput by remember { mutableStateOf("") }
  var coinAmountInput by remember { mutableStateOf("") }
  var rechargePacksTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxSize()
        .testTag("recharge_agent_only_dialog"),
      color = Color(0xFFF3F6FB),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(SwarDeepNight, Color(0xFF1D2C5E))))
            .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(SwarGold.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.AccountBalanceWallet,
              contentDescription = null,
              tint = SwarGold,
              modifier = Modifier.size(22.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "रिचार्ज एजेंट पैनल",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = Color.White,
            )
            Text(
              text = "केवल कोइंस व SVIP रिचार्ज सेवा",
              style = MaterialTheme.typography.labelSmall,
              color = SwarCyan,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("recharge_agent_close_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "बंद करें",
              tint = Color.White,
            )
          }
        }

        Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFE1F3FF),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "आप केवल अन्य यूज़र्स की 10 अंकों की ID पर कोइंस और ₹ SVIP रिचार्ज कर सकते हैं।",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFF005B99),
              fontWeight = FontWeight.Medium,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            )
          }

          AdminCoinTopUpCard(
            coinIdInput = coinIdInput,
            onCoinIdChange = { raw -> coinIdInput = raw.filter { it.isDigit() }.take(10) },
            coinAmountInput = coinAmountInput,
            onCoinAmountChange = { raw -> coinAmountInput = raw.filter { it.isDigit() }.take(12) },
            matchedUserName = null,
            isGrantingCoins = isGrantingCoins,
            lastCoinGrantSummary = lastCoinGrantSummary,
            onLookupById = { onLookupCoinTargetById(coinIdInput) },
            onGrantCoins = { onGrantCoinsById(coinIdInput, coinAmountInput) },
            isUpdatingLevel = false,
            lastLevelUpdateSummary = null,
            onSetLevel = {},
            isRecordingSvipRecharge = isRecordingSvipRecharge,
            onRecordSvipRecharge = { amountInrText ->
              onRecordSvipRechargeById(coinIdInput, amountInrText, coinAmountInput)
            },
            onOpenRechargePacks = {
              val clean = coinIdInput.filter { it.isDigit() }
              if (clean.length == 10) {
                if (lastCoinGrantSummary?.numericId != clean) {
                  onLookupCoinTargetById(clean)
                }
                rechargePacksTarget = clean to (lastCoinGrantSummary?.takeIf { it.numericId == clean }?.displayName.orEmpty())
              }
            },
            showLevelControl = false,
          )
        }
      }
    }
  }

  val target = rechargePacksTarget
  if (target != null) {
    val targetId = target.first
    val liveSummary = lastCoinGrantSummary?.takeIf { it.numericId == targetId }
    val resolvedName = liveSummary?.displayName?.ifBlank { target.second } ?: target.second.ifBlank { "यूज़र" }
    GoogleWalletRechargeDialog(
      currentCoins = liveSummary?.newBalance ?: 0L,
      userNumericId = targetId,
      isAdminDirectCreditMode = true,
      targetUserLabel = "$resolvedName (ID: $targetId)",
      isProcessing = isGrantingCoins || isRecordingSvipRecharge,
      onSelectPack = { pack ->
        onAdminRechargeWalletPack(targetId, pack)
      },
      onDismiss = { rechargePacksTarget = null },
    )
  }
}
