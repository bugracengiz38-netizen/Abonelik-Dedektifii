package com.example.ui.state

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.SubscriptionEntity
import com.example.data.model.BillingCycle
import com.example.data.repository.SubscriptionRepository
import com.example.domain.CurrencyFormatter
import com.example.domain.ocr.InvoiceOcrProcessor
import com.example.domain.ocr.InvoiceParser
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class InvoiceScanViewModel(
  private val repository: SubscriptionRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow<InvoiceScanUiState>(InvoiceScanUiState.Idle)
  val uiState: StateFlow<InvoiceScanUiState> = _uiState.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  val allSubscriptions: StateFlow<List<SubscriptionEntity>> = repository.allSubscriptions
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = emptyList(),
    )

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  fun resetScan() {
    _uiState.value = InvoiceScanUiState.Idle
  }

  /**
   * Gerçek seçilen/çekilen görseli önce önizleme Bitmap'ine çözer,
   * kullanıcıya önizlemeyi gösterir ve ardından ML Kit OCR çalıştırır.
   * Tarama bitmeden onay formu doldurulmaz.
   */
  fun scanImageUri(context: Context, uri: Uri, sourceLabel: String = "Görsel") {
    _uiState.value = InvoiceScanUiState.Scanning(
      sourceLabel = sourceLabel,
      phaseLabel = "Görsel önizlemesi hazırlanıyor...",
      previewBitmap = null,
    )
    viewModelScope.launch {
      val bitmapResult = InvoiceOcrProcessor.decodeImagePreviewBitmap(context, uri)
      val bitmap = bitmapResult.getOrNull()
      if (bitmap == null) {
        _feedbackMessage.value = "Okunamadı, manuel girin."
        buildReviewState(rawText = "", sourceUri = uri.toString(), previewBitmap = null)
        return@launch
      }

      // 1. Önce gerçek önizlemeyi göster
      _uiState.value = InvoiceScanUiState.Scanning(
        sourceLabel = sourceLabel,
        phaseLabel = "ML Kit OCR ile metin taranıyor...",
        previewBitmap = bitmap,
      )

      // 2. Gerçek cihaz içi OCR taramasını çalıştır
      val ocrResult = InvoiceOcrProcessor.recognizeBitmap(bitmap)
      val rawText = ocrResult.getOrElse {
        _feedbackMessage.value = "Okunamadı, manuel girin."
        ""
      }

      buildReviewState(
        rawText = rawText,
        sourceUri = uri.toString(),
        previewBitmap = bitmap,
      )
    }
  }

  /**
   * Gerçek seçilen PDF'in ilk sayfasını görsele çevirip önizlemeyi gösterir,
   * ardından ML Kit OCR çalıştırır. Tarama bitmeden onay formu doldurulmaz.
   */
  fun scanPdfUri(context: Context, uri: Uri) {
    _uiState.value = InvoiceScanUiState.Scanning(
      sourceLabel = "PDF Belgesi",
      phaseLabel = "PDF sayfası görsele çevriliyor...",
      previewBitmap = null,
    )
    viewModelScope.launch {
      val renderResult = InvoiceOcrProcessor.renderPdfFirstPageBitmap(context, uri)
      val pageBitmap = renderResult.getOrNull()
      if (pageBitmap == null) {
        _feedbackMessage.value = "Okunamadı, manuel girin."
        buildReviewState(rawText = "", sourceUri = uri.toString(), previewBitmap = null)
        return@launch
      }

      // 1. Önce dönüştürülen PDF sayfasının önizlemesini göster
      _uiState.value = InvoiceScanUiState.Scanning(
        sourceLabel = "PDF Belgesi",
        phaseLabel = "PDF sayfası OCR ile taranıyor...",
        previewBitmap = pageBitmap,
      )

      // 2. Gerçek OCR çalıştır
      val ocrResult = InvoiceOcrProcessor.recognizeBitmap(pageBitmap)
      val rawText = ocrResult.getOrElse {
        _feedbackMessage.value = "Okunamadı, manuel girin."
        ""
      }

      buildReviewState(
        rawText = rawText,
        sourceUri = uri.toString(),
        previewBitmap = pageBitmap,
      )
    }
  }

  fun scanRawText(rawText: String) {
    _uiState.value = InvoiceScanUiState.Scanning(
      sourceLabel = "Metin",
      phaseLabel = "Metin ayrıştırılıyor...",
      previewBitmap = null,
    )
    viewModelScope.launch {
      buildReviewState(rawText = rawText, sourceUri = null, previewBitmap = null)
    }
  }

  fun openManualFallback() {
    viewModelScope.launch {
      buildReviewState(rawText = "", sourceUri = null, previewBitmap = null)
    }
  }

  /**
   * Test kolaylığı için cihaza gerçek bir örnek fatura PDF dosyası kaydeder.
   * Formu veya tarama durumunu KESİNLİKLE değiştirmez.
   */
  fun saveSamplePdfToDevice(context: Context, targetUri: Uri) {
    viewModelScope.launch {
      val result = InvoiceOcrProcessor.writeSampleInvoicePdfToUri(context, targetUri)
      _feedbackMessage.value = if (result.isSuccess) {
        "ornek_fatura.pdf kaydedildi. Test etmek için 'PDF Seç' ile yükleyebilirsin."
      } else {
        result.exceptionOrNull()?.message ?: "Örnek PDF kaydedilemedi."
      }
    }
  }

  /**
   * Test kolaylığı için cihaza gerçek bir örnek fatura PNG dosyası kaydeder.
   * Formu veya tarama durumunu KESİNLİKLE değiştirmez.
   */
  fun saveSamplePngToDevice(context: Context, targetUri: Uri) {
    viewModelScope.launch {
      val result = InvoiceOcrProcessor.writeSampleInvoicePngToUri(context, targetUri)
      _feedbackMessage.value = if (result.isSuccess) {
        "ornek_fatura.png kaydedildi. Test etmek için 'Galeriden Seç' ile yükleyebilirsin."
      } else {
        result.exceptionOrNull()?.message ?: "Örnek PNG kaydedilemedi."
      }
    }
  }

  private suspend fun buildReviewState(
    rawText: String,
    sourceUri: String?,
    previewBitmap: Bitmap?,
  ) {
    val today = LocalDate.now()
    val draft = InvoiceParser.parse(
      rawText = rawText,
      sourceUri = sourceUri,
      today = today,
    )

    if (draft.isBlankOcr) {
      _feedbackMessage.value = "Okunamadı, manuel girin."
    }

    val existing = repository.allSubscriptions.first()
    val bestMatch = if (draft.isBlankOcr) {
      null
    } else {
      InvoiceParser.findBestSubscriptionMatch(
        candidateName = draft.serviceName.value,
        existingSubscriptions = existing,
      )
    }

    val amountString = if (draft.isBlankOcr) {
      ""
    } else {
      draft.amountMinor.value?.let { CurrencyFormatter.minorToInputString(it) }.orEmpty()
    }

    val form = InvoiceReviewForm(
      draft = draft,
      previewBitmap = previewBitmap,
      serviceName = if (draft.isBlankOcr) "" else draft.serviceName.value.orEmpty(),
      serviceNameLowConfidence = draft.serviceName.isLowConfidence,
      category = bestMatch?.subscription?.category ?: draft.suggestedCategory,
      amountInput = amountString,
      amountLowConfidence = draft.amountMinor.isLowConfidence,
      currency = draft.currency.value ?: "TRY",
      billingDate = draft.billingDate.value ?: today,
      billingDateLowConfidence = draft.billingDate.isLowConfidence,
      billingCycle = draft.billingCycle.value ?: bestMatch?.subscription?.billingCycle ?: BillingCycle.MONTHLY,
      matchedSubscription = bestMatch,
      applyAction = if (bestMatch != null) {
        ApplyInvoiceAction.UPDATE_EXISTING
      } else {
        ApplyInvoiceAction.CREATE_NEW
      },
    )
    _uiState.value = InvoiceScanUiState.Review(form)
  }

  private fun updateForm(transform: (InvoiceReviewForm) -> InvoiceReviewForm) {
    val current = _uiState.value as? InvoiceScanUiState.Review ?: return
    _uiState.value = InvoiceScanUiState.Review(transform(current.form))
  }

  fun onServiceNameChange(value: String) {
    updateForm { form ->
      val updatedMatch = InvoiceParser.findBestSubscriptionMatch(value, allSubscriptions.value)
      form.copy(
        serviceName = value,
        serviceNameLowConfidence = false,
        serviceNameError = null,
        matchedSubscription = updatedMatch,
      )
    }
  }

  fun onCategoryChange(value: String) {
    updateForm { it.copy(category = value) }
  }

  fun onAmountChange(value: String) {
    updateForm { it.copy(amountInput = value, amountLowConfidence = false, amountError = null) }
  }

  fun onCurrencyChange(value: String) {
    updateForm { it.copy(currency = value) }
  }

  fun onBillingDateChange(value: LocalDate) {
    updateForm { it.copy(billingDate = value, billingDateLowConfidence = false) }
  }

  fun onBillingCycleChange(value: BillingCycle) {
    updateForm { it.copy(billingCycle = value) }
  }

  fun onNoteChange(value: String) {
    updateForm { it.copy(note = value) }
  }

  fun onApplyActionChange(action: ApplyInvoiceAction) {
    updateForm { form ->
      if (action == ApplyInvoiceAction.UPDATE_EXISTING && form.matchedSubscription == null) {
        form
      } else {
        form.copy(applyAction = action)
      }
    }
  }

  fun confirmAndSave(onSaved: (Long?) -> Unit) {
    val current = _uiState.value as? InvoiceScanUiState.Review ?: return
    val form = current.form

    val trimmedName = form.serviceName.trim()
    val amountMinor = InvoiceParser.parseNormalizedAmountMinor(form.amountInput)

    var hasError = false
    if (form.applyAction == ApplyInvoiceAction.CREATE_NEW && trimmedName.isEmpty()) {
      updateForm { it.copy(serviceNameError = "Servis adı gerekli.") }
      hasError = true
    }
    if (amountMinor == null || amountMinor <= 0L) {
      updateForm { it.copy(amountError = "Geçerli bir tutar girin (ör. 1.299,90).") }
      hasError = true
    }
    if (hasError || amountMinor == null) return

    updateForm { it.copy(isSaving = true) }

    viewModelScope.launch {
      val matched = form.matchedSubscription?.subscription
      if (form.applyAction == ApplyInvoiceAction.UPDATE_EXISTING && matched != null) {
        val updated = repository.recordInvoiceAndUpdateSubscription(
          existingSubscriptionId = matched.id,
          newAmountMinor = amountMinor,
          currency = form.currency,
          billingCycle = form.billingCycle,
          invoiceDate = form.billingDate,
          note = form.note,
          rawText = form.draft.rawText,
          imageUri = form.draft.sourceUri,
          overallConfidence = form.draft.overallConfidence,
        )
        _uiState.value = InvoiceScanUiState.Idle
        _feedbackMessage.value = if (updated) {
          "${matched.name} güncellendi ve tarama kaydedildi."
        } else {
          "Eşleşen abonelik bulunamadı."
        }
        onSaved(if (updated) matched.id else null)
      } else {
        val newId = repository.recordInvoiceAndCreateSubscription(
          name = trimmedName,
          category = form.category,
          amountMinor = amountMinor,
          currency = form.currency,
          billingCycle = form.billingCycle,
          invoiceDate = form.billingDate,
          note = form.note,
          rawText = form.draft.rawText,
          imageUri = form.draft.sourceUri,
          overallConfidence = form.draft.overallConfidence,
        )
        _uiState.value = InvoiceScanUiState.Idle
        _feedbackMessage.value = "$trimmedName fatura üzerinden eklendi."
        onSaved(newId)
      }
    }
  }

  class Factory(
    private val repository: SubscriptionRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(InvoiceScanViewModel::class.java)) {
        return InvoiceScanViewModel(repository) as T
      }
      throw IllegalArgumentException("Bilinmeyen ViewModel sınıfı: ${modelClass.name}")
    }
  }
}
