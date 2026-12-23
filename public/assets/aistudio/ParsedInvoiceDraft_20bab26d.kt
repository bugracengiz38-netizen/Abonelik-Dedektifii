package com.example.domain.ocr

import com.example.data.local.SubscriptionEntity
import com.example.data.model.BillingCycle
import com.example.data.model.SubscriptionCategories
import java.time.LocalDate

/**
 * Alan bazlı güven skorunu taşıyan ayrıştırılmış değer.
 * 0.70 altındaki alanlar onay ekranında sarı/turuncu kenarlıkla vurgulanır.
 */
data class ParsedField<T>(
  val value: T?,
  val confidence: Float,
) {
  val isLowConfidence: Boolean
    get() = value == null || confidence < LOW_CONFIDENCE_THRESHOLD

  companion object {
    const val LOW_CONFIDENCE_THRESHOLD = 0.70f
  }
}

/**
 * Mevcut aboneliklerle isim benzerliği sonucu.
 */
data class MatchedSubscription(
  val subscription: SubscriptionEntity,
  val similarity: Float,
)

/**
 * OCR + InvoiceParser çıktısı; kullanıcı onay ekranının temel veri modeli.
 */
data class ParsedInvoiceDraft(
  val rawText: String,
  val sourceUri: String?,
  val serviceName: ParsedField<String>,
  val suggestedCategory: String = SubscriptionCategories.OTHER,
  val amountMinor: ParsedField<Long>,
  val currency: ParsedField<String>,
  val billingDate: ParsedField<LocalDate>,
  val billingCycle: ParsedField<BillingCycle>,
  val overallConfidence: Float,
  val warnings: List<String> = emptyList(),
) {
  val isBlankOcr: Boolean
    get() = rawText.trim().length < 4
}
