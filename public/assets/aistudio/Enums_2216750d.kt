package com.example.data.model

/**
 * Fatura döngüsü.
 */
enum class BillingCycle(val label: String, val shortLabel: String) {
  MONTHLY(label = "Aylık", shortLabel = "/ay"),
  YEARLY(label = "Yıllık", shortLabel = "/yıl"),
}

/**
 * Abonelik durumu.
 * Sadece ACTIVE kayıtlar aylık/yıllık toplam yüke dahil edilir.
 */
enum class SubscriptionStatus(val label: String) {
  ACTIVE(label = "Aktif"),
  PAUSED(label = "Donduruldu"),
  CANCELED(label = "İptal Edildi"),
}

/**
 * Abonelik kaydının oluşturulma kaynağı.
 */
enum class SubscriptionSourceType(val label: String) {
  MANUAL(label = "Manuel"),
  INVOICE_OCR(label = "Fatura OCR"),
}

/**
 * Desteklenen para birimleri.
 */
enum class SupportedCurrency(val code: String, val symbol: String, val displayName: String) {
  TRY("TRY", "₺", "Türk Lirası"),
  USD("USD", "$", "ABD Doları"),
  EUR("EUR", "€", "Euro"),
  GBP("GBP", "£", "İngiliz Sterlini");

  companion object {
    fun fromCode(code: String): SupportedCurrency =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TRY
  }
}

/**
 * Ön tanımlı abonelik kategorileri.
 */
object SubscriptionCategories {
  const val STREAMING = "Yayın & Dizi"
  const val MUSIC = "Müzik"
  const val CLOUD = "Bulut & Depolama"
  const val AI = "Yapay Zekâ"
  const val GAMING = "Oyun"
  const val FITNESS = "Spor & Sağlık"
  const val PRODUCTIVITY = "Üretkenlik"
  const val SHOPPING = "Alışveriş"
  const val NEWS = "Haber & Okuma"
  const val OTHER = "Diğer"

  val all: List<String> = listOf(
    STREAMING,
    MUSIC,
    CLOUD,
    AI,
    GAMING,
    FITNESS,
    PRODUCTIVITY,
    SHOPPING,
    NEWS,
    OTHER,
  )
}
