package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.WalletPackArtworkTier
import com.example.data.model.WalletRechargeCatalog
import com.example.data.model.WalletRechargePack

@Composable
fun GoogleWalletRechargeDialog(
  currentCoins: Long,
  userNumericId: String = "",
  isAdminDirectCreditMode: Boolean = false,
  targetUserLabel: String = "",
  isProcessing: Boolean = false,
  onSelectPack: (WalletRechargePack) -> Unit = {},
  onDismiss: () -> Unit,
  isUploadingScreenshot: Boolean = false,
  lastUploadedScreenshotUrl: String = "",
  onUploadPaymentScreenshot: ((Uri, WalletRechargePack?) -> Unit)? = null,
) {
  val context = LocalContext.current
  var infoPack by remember { mutableStateOf<WalletRechargePack?>(null) }
  var pendingCustomerPack by remember { mutableStateOf<WalletRechargePack?>(null) }
  var pendingPackForPicker by remember { mutableStateOf<WalletRechargePack?>(null) }
  var lastCreditedPack by remember { mutableStateOf<WalletRechargePack?>(null) }

  val screenshotPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = { uri ->
      val chosenPack = pendingPackForPicker
      pendingPackForPicker = null
      if (uri != null) {
        onUploadPaymentScreenshot?.invoke(uri, chosenPack)
      }
    },
  )

  val launchScreenshotPicker: (WalletRechargePack?) -> Unit = { pack ->
    pendingPackForPicker = pack
    screenshotPickerLauncher.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
    )
  }

  val copyIdAction: (String) -> Unit = { idToCopy ->
    if (idToCopy.isNotBlank()) {
      val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
      cm?.setPrimaryClip(ClipData.newPlainText("SwarRoom ID", idToCopy))
      Toast.makeText(context, "ID कॉपी हो गई: $idToCopy", Toast.LENGTH_SHORT).show()
    }
  }

  val handlePackClick: (WalletRechargePack) -> Unit = { pack ->
    if (isAdminDirectCreditMode) {
      lastCreditedPack = pack
      onSelectPack(pack)
    } else {
      pendingCustomerPack = pack
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.White)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("google_wallet_recharge_dialog"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 600.dp)
          .align(Alignment.TopCenter),
      ) {
        // Top Header Bar: Back chevron on left, centered "गूगल बटुआ"
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 6.dp),
        ) {
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .align(Alignment.CenterStart)
              .minimumInteractiveComponentSize()
              .testTag("google_wallet_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
              contentDescription = "वापस जाएं",
              tint = Color(0xFF1F232C),
              modifier = Modifier.size(30.dp),
            )
          }

          Text(
            text = "गूगल बटुआ",
            style = MaterialTheme.typography.titleLarge,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1A1D26),
            modifier = Modifier.align(Alignment.Center),
          )
        }

        Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (isAdminDirectCreditMode) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFFEEF6FF),
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFFBBD9FF), RoundedCornerShape(14.dp))
                .testTag("google_wallet_admin_target_banner"),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "एडमिन रिचार्ज मोड",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF0A4DA2),
                    fontWeight = FontWeight.ExtraBold,
                  )
                  Text(
                    text = targetUserLabel.ifBlank { "ID: $userNumericId" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF132645),
                    fontWeight = FontWeight.Bold,
                  )
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = "बैलेंस",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF47648E),
                  )
                  Text(
                    text = WalletRechargeCatalog.formatCommaCoins(currentCoins),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFF0A397A),
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.testTag("google_wallet_current_balance"),
                  )
                }
              }
            }
          } else {
            // Customer view: live wallet balance + copyable 10-digit ID for admin recharge
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFFFFF8EC),
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFFFFE3B3), RoundedCornerShape(14.dp)),
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    CoinEmblem(sizeDp = 22)
                    Text(
                      text = "मेरा कॉइंस बैलेंस",
                      style = MaterialTheme.typography.bodyMedium,
                      color = Color(0xFF6B4714),
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                  Text(
                    text = WalletRechargeCatalog.formatCommaCoins(currentCoins),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFF3E2200),
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.testTag("google_wallet_current_balance"),
                  )
                }
                if (userNumericId.isNotBlank()) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "मेरी ID: $userNumericId",
                      style = MaterialTheme.typography.labelMedium,
                      color = Color(0xFF5D431A),
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.testTag("google_wallet_user_id_text"),
                    )
                    OutlinedButton(
                      onClick = { copyIdAction(userNumericId) },
                      shape = RoundedCornerShape(999.dp),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                      modifier = Modifier.testTag("google_wallet_copy_id_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        tint = Color(0xFF6B4714),
                        modifier = Modifier.size(14.dp),
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = "ID कॉपी करें",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF6B4714),
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                }
                if (onUploadPaymentScreenshot != null) {
                  Button(
                    onClick = { launchScreenshotPicker(null) },
                    enabled = !isUploadingScreenshot,
                    colors = ButtonDefaults.buttonColors(
                      containerColor = Color(0xFF0B72E7),
                      contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(min = 48.dp)
                      .testTag("customer_share_screenshot_button"),
                  ) {
                    if (isUploadingScreenshot) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      Text("स्क्रीनशॉट एडमिन पैनल में जा रहा है...", fontWeight = FontWeight.Bold)
                    } else {
                      Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = "पेमेंट स्क्रीनशॉट शेयर / अपलोड करें",
                        fontWeight = FontWeight.ExtraBold,
                      )
                    }
                  }
                  Text(
                    text = "GPay/PhonePe से पेमेंट के बाद Android Share दबाकर भी सीधे 'SwarRoom' चुन सकते हैं — आपकी ID के साथ स्क्रीनशॉट एडमिन पैनल में दिख जाएगा।",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF7D5A20),
                  )
                  if (lastUploadedScreenshotUrl.isNotBlank()) {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = Color(0xFFEAF9EF),
                      modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFA5E2BA), RoundedCornerShape(10.dp))
                        .testTag("customer_receipt_uploaded_banner"),
                    ) {
                      Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        AsyncImage(
                          model = lastUploadedScreenshotUrl,
                          contentDescription = "अपलोड पेमेंट स्क्रीनशॉट",
                          contentScale = ContentScale.Crop,
                          modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        )
                        Text(
                          text = "✅ स्क्रीनशॉट ID ($userNumericId) के साथ एडमिन पैनल में अपलोड हो गया!",
                          style = MaterialTheme.typography.labelSmall,
                          color = Color(0xFF145E2C),
                          fontWeight = FontWeight.Bold,
                          modifier = Modifier.weight(1f),
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          AnimatedVisibility(
            visible = isAdminDirectCreditMode && lastCreditedPack != null,
            enter = fadeIn(),
            exit = fadeOut(),
          ) {
            val credited = lastCreditedPack
            if (credited != null) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFE9FAEE),
                modifier = Modifier
                  .fillMaxWidth()
                  .border(1.dp, Color(0xFFB7ECC4), RoundedCornerShape(12.dp))
                  .testTag("google_wallet_credit_banner"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF1F9D4D),
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "+${credited.displayCoins} कॉइंस (${credited.priceLabel}) यूज़र खाते में जुड़ गए!",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF145E30),
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }

          // The 4 Google Wallet Recharge Pack Cards matching the reference screenshot
          WalletRechargeCatalog.packs.forEach { pack ->
            WalletRechargePackCard(
              pack = pack,
              isProcessing = isProcessing,
              onSelect = { handlePackClick(pack) },
              onInfoClick = { infoPack = pack },
            )
          }

          Spacer(modifier = Modifier.height(4.dp))

          Text(
            text = if (isAdminDirectCreditMode) {
              "किसी भी पैकेट पर क्लिक करते ही चयनित ID के खाते में उतने कॉइंस तुरंत जुड़ जाएंगे।"
            } else {
              "रिचार्ज कराने के लिए पैकेट चुनें और अपनी 10-अंकीय ID एडमिन को भेजें। एडमिन की तरफ से रिचार्ज करते ही कॉइंस आपके खाते में जुड़ जाएंगे।"
            },
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF7D8598),
            textAlign = TextAlign.Center,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp),
          )
        }
      }
    }
  }

  val activeCustomerPack = pendingCustomerPack
  if (activeCustomerPack != null && !isAdminDirectCreditMode) {
    AlertDialog(
      onDismissRequest = { pendingCustomerPack = null },
      containerColor = Color.White,
      modifier = Modifier.testTag("customer_recharge_admin_notice_dialog"),
      title = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.AdminPanelSettings,
            contentDescription = null,
            tint = Color(0xFF4C3585),
          )
          Text(
            text = "एडमिन से रिचार्ज कराएं",
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1B1F2A),
          )
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF6F7FA),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              WalletPackTierArtwork(
                tier = activeCustomerPack.artworkTier,
                modifier = Modifier.size(34.dp),
              )
              Column {
                Text(
                  text = "${activeCustomerPack.displayCoins} कॉइंस",
                  fontWeight = FontWeight.ExtraBold,
                  color = Color(0xFF1F232C),
                )
                Text(
                  text = "मूल्य: ${activeCustomerPack.priceLabel}",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFF5D657A),
                )
              }
            }
          }
          Text(
            text = "सीधे क्लिक करने से कॉइंस ऐड नहीं होंगे। यह पैक रिचार्ज कराने के लिए अपनी 10-अंकीय ID एडमिन को भेजें — एडमिन द्वारा रिचार्ज करते ही कॉइंस आपके वॉलेट में जुड़ जाएंगे।",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF434A59),
          )
          if (userNumericId.isNotBlank()) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = Color(0xFFFFF8EC),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "आपकी 10-अंकीय ID: $userNumericId",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF6B4714),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              )
            }
          }
        }
      },
      confirmButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (onUploadPaymentScreenshot != null) {
            Button(
              onClick = {
                val chosen = activeCustomerPack
                pendingCustomerPack = null
                launchScreenshotPicker(chosen)
              },
              enabled = !isUploadingScreenshot,
              colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF0B72E7),
                contentColor = Color.White,
              ),
              modifier = Modifier.testTag("customer_pack_upload_screenshot_button"),
            ) {
              Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("स्क्रीनशॉट भेजें", fontWeight = FontWeight.Bold)
            }
          }
          if (userNumericId.isNotBlank()) {
            Button(
              onClick = {
                copyIdAction(userNumericId)
                pendingCustomerPack = null
              },
              colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF5C8CFF),
                contentColor = Color.White,
              ),
              modifier = Modifier.testTag("customer_recharge_copy_id_button"),
            ) {
              Text("ID कॉपी करें", fontWeight = FontWeight.Bold)
            }
          } else {
            Button(onClick = { pendingCustomerPack = null }) {
              Text("ठीक है")
            }
          }
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingCustomerPack = null }) {
          Text("बंद करें", color = Color(0xFF666E80))
        }
      },
    )
  }

  val activeInfoPack = infoPack
  if (activeInfoPack != null) {
    AlertDialog(
      onDismissRequest = { infoPack = null },
      containerColor = Color.White,
      title = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          WalletPackTierArtwork(
            tier = activeInfoPack.artworkTier,
            modifier = Modifier.size(34.dp),
          )
          Text(
            text = "${activeInfoPack.displayCoins} कॉइंस पैक",
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1B1F2A),
          )
        }
      },
      text = {
        Text(
          text = if (isAdminDirectCreditMode) {
            activeInfoPack.infoNote
          } else {
            "${activeInfoPack.priceLabel} के इस पैक में ${activeInfoPack.displayCoins} कॉइंस मिलते हैं। रिचार्ज कराने के लिए अपनी 10-अंकीय ID एडमिन को भेजें।"
          },
          style = MaterialTheme.typography.bodyMedium,
          color = Color(0xFF434A59),
        )
      },
      confirmButton = {
        if (isAdminDirectCreditMode) {
          Button(
            onClick = {
              infoPack = null
              lastCreditedPack = activeInfoPack
              onSelectPack(activeInfoPack)
            },
            enabled = !isProcessing,
            colors = ButtonDefaults.buttonColors(
              containerColor = Color(0xFF5C8CFF),
              contentColor = Color.White,
            ),
          ) {
            Text("अभी रिचार्ज करें (${activeInfoPack.priceLabel})", fontWeight = FontWeight.Bold)
          }
        } else {
          Button(
            onClick = {
              val selected = activeInfoPack
              infoPack = null
              pendingCustomerPack = selected
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = Color(0xFF5C8CFF),
              contentColor = Color.White,
            ),
          ) {
            Text("रिचार्ज नियम देखें", fontWeight = FontWeight.Bold)
          }
        }
      },
      dismissButton = {
        TextButton(onClick = { infoPack = null }) {
          Text("बंद करें", color = Color(0xFF666E80))
        }
      },
    )
  }
}

@Composable
private fun WalletRechargePackCard(
  pack: WalletRechargePack,
  isProcessing: Boolean,
  onSelect: () -> Unit,
  onInfoClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFFF6F7FA),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, Color(0xFFEDEFF4), RoundedCornerShape(16.dp))
      .clip(RoundedCornerShape(16.dp))
      .clickable(enabled = !isProcessing, onClick = onSelect)
      .testTag("recharge_pack_card_${pack.id}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      WalletPackTierArtwork(
        tier = pack.artworkTier,
        modifier = Modifier.size(width = 48.dp, height = 42.dp),
      )

      Spacer(modifier = Modifier.width(12.dp))

      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = pack.displayCoins,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF1F232C),
          maxLines = 1,
        )
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onInfoClick)
            .testTag("recharge_pack_info_${pack.id}"),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier = Modifier
              .size(20.dp)
              .clip(CircleShape)
              .background(Color(0xFFD9DCE3)),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "?",
              color = Color.White,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      Spacer(modifier = Modifier.width(6.dp))

      // Cyan -> Lavender -> Magenta gradient price pill matching screenshot
      Box(
        modifier = Modifier
          .widthIn(min = 104.dp)
          .height(40.dp)
          .clip(RoundedCornerShape(999.dp))
          .background(
            Brush.horizontalGradient(
              colors = listOf(
                Color(0xFF53E2FF),
                Color(0xFF7D9FFF),
                Color(0xFFD56DFF),
              )
            )
          )
          .clickable(enabled = !isProcessing, onClick = onSelect)
          .padding(horizontal = 14.dp)
          .testTag("recharge_pack_price_${pack.id}"),
        contentAlignment = Alignment.Center,
      ) {
        if (isProcessing) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = Color.White,
          )
        } else {
          Text(
            text = pack.priceLabel,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
fun WalletPackTierArtwork(
  tier: WalletPackArtworkTier,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    when (tier) {
      WalletPackArtworkTier.STACK_SMALL -> {
        drawCoinStack(
          centerX = size.width * 0.50f,
          bottomY = size.height * 0.88f,
          coinWidth = size.width * 0.68f,
          coinHeight = size.height * 0.24f,
          layers = 4,
          xJitter = listOf(0f, -2f, 2.5f, -1f),
        )
      }
      WalletPackArtworkTier.PILE_MEDIUM -> {
        drawCoinStack(
          centerX = size.width * 0.56f,
          bottomY = size.height * 0.88f,
          coinWidth = size.width * 0.54f,
          coinHeight = size.height * 0.20f,
          layers = 5,
          xJitter = listOf(0f, 2f, -1.5f, 1.5f, 0f),
        )
        drawFaceCoin(
          center = Offset(size.width * 0.30f, size.height * 0.64f),
          radius = size.minDimension * 0.30f,
        )
      }
      WalletPackArtworkTier.HEAP_LARGE -> {
        drawCoinStack(
          centerX = size.width * 0.66f,
          bottomY = size.height * 0.88f,
          coinWidth = size.width * 0.50f,
          coinHeight = size.height * 0.19f,
          layers = 5,
          xJitter = listOf(0f, -2f, 2f, -1f, 1f),
        )
        drawCoinStack(
          centerX = size.width * 0.38f,
          bottomY = size.height * 0.86f,
          coinWidth = size.width * 0.44f,
          coinHeight = size.height * 0.18f,
          layers = 3,
          xJitter = listOf(0f, 2f, -1f),
        )
        drawFaceCoin(
          center = Offset(size.width * 0.26f, size.height * 0.67f),
          radius = size.minDimension * 0.27f,
        )
        drawFaceCoin(
          center = Offset(size.width * 0.58f, size.height * 0.68f),
          radius = size.minDimension * 0.22f,
        )
      }
      WalletPackArtworkTier.TREASURE_POUCH -> {
        // Gold coins overflowing out of top opening of pouch
        drawFaceCoin(
          center = Offset(size.width * 0.42f, size.height * 0.26f),
          radius = size.minDimension * 0.19f,
        )
        drawFaceCoin(
          center = Offset(size.width * 0.60f, size.height * 0.28f),
          radius = size.minDimension * 0.18f,
        )
        // Blue drawstring treasure pouch body
        val pouchPath = Path().apply {
          moveTo(size.width * 0.34f, size.height * 0.34f)
          lineTo(size.width * 0.68f, size.height * 0.34f)
          cubicTo(
            size.width * 0.86f, size.height * 0.50f,
            size.width * 0.84f, size.height * 0.88f,
            size.width * 0.52f, size.height * 0.90f,
          )
          cubicTo(
            size.width * 0.18f, size.height * 0.88f,
            size.width * 0.16f, size.height * 0.50f,
            size.width * 0.34f, size.height * 0.34f,
          )
          close()
        }
        drawPath(
          path = pouchPath,
          brush = Brush.verticalGradient(
            listOf(Color(0xFF28B5FF), Color(0xFF0072E5), Color(0xFF004BB5))
          ),
        )
        // Golden neck tie ribbon on pouch
        drawRoundRect(
          brush = Brush.horizontalGradient(listOf(Color(0xFFFFCA28), Color(0xFFFF8F00))),
          topLeft = Offset(size.width * 0.33f, size.height * 0.33f),
          size = Size(size.width * 0.36f, size.height * 0.10f),
          cornerRadius = CornerRadius(6f, 6f),
        )
        // Sparkle + coins spilled at pouch base
        drawFaceCoin(
          center = Offset(size.width * 0.24f, size.height * 0.72f),
          radius = size.minDimension * 0.23f,
        )
        drawFaceCoin(
          center = Offset(size.width * 0.72f, size.height * 0.80f),
          radius = size.minDimension * 0.16f,
        )
      }
    }
  }
}

private fun DrawScope.drawCoinStack(
  centerX: Float,
  bottomY: Float,
  coinWidth: Float,
  coinHeight: Float,
  layers: Int,
  xJitter: List<Float>,
) {
  val stepY = coinHeight * 0.72f
  for (i in 0 until layers) {
    val jitter = xJitter.getOrElse(i) { 0f }
    val top = bottomY - coinHeight - i * stepY
    val left = centerX - coinWidth / 2f + jitter
    // Coin rim / thickness
    drawOval(
      brush = Brush.horizontalGradient(listOf(Color(0xFFE66A00), Color(0xFFFF9800), Color(0xFFD95800))),
      topLeft = Offset(left, top + coinHeight * 0.22f),
      size = Size(coinWidth, coinHeight),
    )
    // Coin top face
    drawOval(
      brush = Brush.radialGradient(
        colors = listOf(Color(0xFFFFF59D), Color(0xFFFFCA28), Color(0xFFFF9800)),
        center = Offset(left + coinWidth * 0.42f, top + coinHeight * 0.40f),
        radius = coinWidth * 0.7f,
      ),
      topLeft = Offset(left, top),
      size = Size(coinWidth, coinHeight),
    )
    drawOval(
      color = Color(0xFFFFE57F),
      topLeft = Offset(left + 2f, top + 1.5f),
      size = Size((coinWidth - 4f).coerceAtLeast(1f), (coinHeight - 3f).coerceAtLeast(1f)),
      style = Stroke(width = 1.2f),
    )
  }
}

private fun DrawScope.drawFaceCoin(
  center: Offset,
  radius: Float,
) {
  drawCircle(
    color = Color(0xFFD86000),
    radius = radius,
    center = Offset(center.x + 1.5f, center.y + 1.5f),
  )
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(Color(0xFFFFF8B5), Color(0xFFFFCA28), Color(0xFFFF8F00)),
      center = Offset(center.x - radius * 0.28f, center.y - radius * 0.28f),
      radius = radius * 1.3f,
    ),
    radius = radius,
    center = center,
  )
  drawCircle(
    color = Color(0xFFFFE082),
    radius = radius * 0.76f,
    center = center,
    style = Stroke(width = 1.5f),
  )
  // Stylized coin inner bar mark
  drawLine(
    color = Color(0xFFC76B00),
    start = Offset(center.x - radius * 0.26f, center.y - radius * 0.22f),
    end = Offset(center.x + radius * 0.26f, center.y - radius * 0.22f),
    strokeWidth = 1.8f,
    cap = StrokeCap.Round,
  )
  drawLine(
    color = Color(0xFFC76B00),
    start = Offset(center.x, center.y - radius * 0.22f),
    end = Offset(center.x, center.y + radius * 0.32f),
    strokeWidth = 1.8f,
    cap = StrokeCap.Round,
  )
}
