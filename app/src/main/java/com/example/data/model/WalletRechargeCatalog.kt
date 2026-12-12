package com.example.data.model

import java.text.NumberFormat
import java.util.Locale

enum class WalletPackArtworkTier {
  STACK_SMALL,
  PILE_MEDIUM,
  HEAP_LARGE,
  TREASURE_POUCH,
}

data class WalletRechargePack(
  val id: String,
  val coins: Long,
  val displayCoins: String,
  val priceInr: Int,
  val priceLabel: String,
  val artworkTier: WalletPackArtworkTier,
  val infoNote: String,
)

object WalletRechargeCatalog {
  const val MAX_WALLET_COINS: Long = 999_999_999_999L

  val packs: List<WalletRechargePack> = listOf(
    WalletRechargePack(
      id = "pack_4m_110",
      coins = 4_000_000L,
      displayCoins = "4,000,000",
      priceInr = 110,
      priceLabel = "110.00 ₹",
      artworkTier = WalletPackArtworkTier.STACK_SMALL,
      infoNote = "110.00 ₹ के रिचार्ज पर आपके वॉलेट में तुरंत 4,000,000 कॉइंस जुड़ जाएंगे।",
    ),
    WalletRechargePack(
      id = "pack_20m_520",
      coins = 20_000_000L,
      displayCoins = "20,000,000",
      priceInr = 520,
      priceLabel = "520.00 ₹",
      artworkTier = WalletPackArtworkTier.PILE_MEDIUM,
      infoNote = "520.00 ₹ के रिचार्ज पर आपके वॉलेट में तुरंत 20,000,000 कॉइंस जुड़ जाएंगे।",
    ),
    WalletRechargePack(
      id = "pack_100m_2650",
      coins = 100_000_000L,
      displayCoins = "100,000,000",
      priceInr = 2_650,
      priceLabel = "2,650.00 ₹",
      artworkTier = WalletPackArtworkTier.HEAP_LARGE,
      infoNote = "2,650.00 ₹ के रिचार्ज पर आपके वॉलेट में तुरंत 100,000,000 कॉइंस जुड़ जाएंगे।",
    ),
    WalletRechargePack(
      id = "pack_400m_10700",
      coins = 400_000_000L,
      displayCoins = "400,000,000",
      priceInr = 10_700,
      priceLabel = "10,700.00 ₹",
      artworkTier = WalletPackArtworkTier.TREASURE_POUCH,
      infoNote = "10,700.00 ₹ के रिचार्ज पर आपके वॉलेट में तुरंत 400,000,000 कॉइंस जुड़ जाएंगे।",
    ),
  )

  fun findById(packId: String): WalletRechargePack? = packs.firstOrNull { it.id == packId }

  fun nextCoinsBalance(currentCoins: Long, pack: WalletRechargePack): Long {
    val safeCurrent = currentCoins.coerceAtLeast(0L)
    return (safeCurrent + pack.coins).coerceIn(safeCurrent, MAX_WALLET_COINS)
  }

  fun formatCommaCoins(value: Long): String {
    val safe = value.coerceAtLeast(0L)
    return NumberFormat.getNumberInstance(Locale.US).format(safe)
  }
}
