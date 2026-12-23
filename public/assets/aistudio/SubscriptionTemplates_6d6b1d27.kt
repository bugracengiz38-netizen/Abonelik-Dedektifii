package com.example.data.model

/**
 * Hızlı ekleme için sık kullanılan abonelik şablonları.
 * Kullanıcı tutarı kendi planına göre düzenleyebilir.
 */
data class SubscriptionTemplate(
  val id: String,
  val name: String,
  val category: String,
  val suggestedAmountMinor: Long,
  val currency: String = "TRY",
  val billingCycle: BillingCycle = BillingCycle.MONTHLY,
  val accentColorHex: Long,
)

object SubscriptionTemplates {
  val defaults: List<SubscriptionTemplate> = listOf(
    SubscriptionTemplate(
      id = "netflix",
      name = "Netflix",
      category = SubscriptionCategories.STREAMING,
      suggestedAmountMinor = 18999L,
      currency = "TRY",
      billingCycle = BillingCycle.MONTHLY,
      accentColorHex = 0xFFE50914,
    ),
    SubscriptionTemplate(
      id = "spotify",
      name = "Spotify",
      category = SubscriptionCategories.MUSIC,
      suggestedAmountMinor = 5999L,
      currency = "TRY",
      billingCycle = BillingCycle.MONTHLY,
      accentColorHex = 0xFF1DB954,
    ),
    SubscriptionTemplate(
      id = "youtube_premium",
      name = "YouTube Premium",
      category = SubscriptionCategories.STREAMING,
      suggestedAmountMinor = 7999L,
      currency = "TRY",
      billingCycle = BillingCycle.MONTHLY,
      accentColorHex = 0xFFFF0033,
    ),
    SubscriptionTemplate(
      id = "icloud_plus",
      name = "iCloud+",
      category = SubscriptionCategories.CLOUD,
      suggestedAmountMinor = 2499L,
      currency = "TRY",
      billingCycle = BillingCycle.MONTHLY,
      accentColorHex = 0xFF38BDF8,
    ),
    SubscriptionTemplate(
      id = "google_one",
      name = "Google One",
      category = SubscriptionCategories.CLOUD,
      suggestedAmountMinor = 4999L,
      currency = "TRY",
      billingCycle = BillingCycle.MONTHLY,
      accentColorHex = 0xFF60A5FA,
    ),
    SubscriptionTemplate(
      id = "chatgpt_plus",
      name = "ChatGPT Plus",
      category = SubscriptionCategories.AI,
      suggestedAmountMinor = 2000L,
      currency = "USD",
      billingCycle = BillingCycle.MONTHLY,
      accentColorHex = 0xFF10A37F,
    ),
    SubscriptionTemplate(
      id = "claude_pro",
      name = "Claude Pro",
      category = SubscriptionCategories.AI,
      suggestedAmountMinor = 2000L,
      currency = "USD",
      billingCycle = BillingCycle.MONTHLY,
      accentColorHex = 0xFFD97757,
    ),
    SubscriptionTemplate(
      id = "amazon_prime",
      name = "Amazon Prime",
      category = SubscriptionCategories.SHOPPING,
      suggestedAmountMinor = 3900L,
      currency = "TRY",
      billingCycle = BillingCycle.MONTHLY,
      accentColorHex = 0xFF00A8E1,
    ),
    SubscriptionTemplate(
      id = "game_pass",
      name = "Xbox Game Pass",
      category = SubscriptionCategories.GAMING,
      suggestedAmountMinor = 20900L,
      currency = "TRY",
      billingCycle = BillingCycle.MONTHLY,
      accentColorHex = 0xFF22C55E,
    ),
    SubscriptionTemplate(
      id = "macfit",
      name = "Spor Salonu",
      category = SubscriptionCategories.FITNESS,
      suggestedAmountMinor = 99900L,
      currency = "TRY",
      billingCycle = BillingCycle.MONTHLY,
      accentColorHex = 0xFFF59E0B,
    ),
  )
}
