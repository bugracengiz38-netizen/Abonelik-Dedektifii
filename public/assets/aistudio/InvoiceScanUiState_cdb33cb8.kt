package com.example.ui.state

import android.graphics.Bitmap
import com.example.data.model.BillingCycle
import com.example.data.model.SubscriptionCategories
import com.example.domain.ocr.MatchedSubscription
import com.example.domain.ocr.ParsedInvoiceDraft
import java.time.LocalDate

enum class ApplyInvoiceAction {
  CREATE_NEW,
  UPDATE_EXISTING,
}

/**
 * Fatura / dekont OCR onay formu.
 * Düşük güvenli alan bayrakları kullanıcı alanı düzenlediğinde temizlenir.
 */
data class InvoiceReviewForm(
  val draft: ParsedInvoiceDraft,
  val previewBitmap: Bitmap? = null,
  val serviceName: String,
  val serviceNameLowConfidence: Boolean,
  val category: String = SubscriptionCategories.OTHER,
  val amountInput: String,
  val amountLowConfidence: Boolean,
  val currency: String,
  val billingDate: LocalDate,
  val billingDateLowConfidence: Boolean,
  val billingCycle: BillingCycle,
  val note: String = "",
  val matchedSubscription: MatchedSubscription? = null,
  val applyAction: ApplyInvoiceAction = ApplyInvoiceAction.CREATE_NEW,
  val serviceNameError: String? = null,
  val amountError: String? = null,
  val isSaving: Boolean = false,
)

/**
 * Fatura tarama akışının yaşam döngüsü durumları.
 * Scanning sırasında form alanları asla gösterilmez/doldurulmaz;
 * yalnızca önizleme görseli ve yükleme durumu sunulur.
 */
sealed interface InvoiceScanUiState {
  data object Idle : InvoiceScanUiState
  data class Scanning(
    val sourceLabel: String,
    val phaseLabel: String,
    val previewBitmap: Bitmap? = null,
  ) : InvoiceScanUiState
  data class Review(val form: InvoiceReviewForm) : InvoiceScanUiState
  data class Error(val message: String) : InvoiceScanUiState
}
