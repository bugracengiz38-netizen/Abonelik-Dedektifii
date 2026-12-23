package com.example.ui.state

import com.example.data.local.PriceHistoryEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.model.BillingCycle
import com.example.data.model.SubscriptionCategories
import com.example.data.model.SubscriptionStatus
import com.example.data.preferences.ReminderSettings
import com.example.domain.CurrencyLoad
import com.example.domain.PriceDelta
import java.time.LocalDate

/**
 * Ana ekranda gösterilecek son fiyat değişimi özeti.
 */
data class PriceChangeSummary(
  val subscriptionId: Long,
  val subscriptionName: String,
  val entry: PriceHistoryEntity,
  val delta: PriceDelta,
)

/**
 * Uygulama genelinde reaktif UI durumu.
 */
sealed interface MainUiState {
  data object Loading : MainUiState

  data class Success(
    val allSubscriptions: List<SubscriptionEntity>,
    val filteredSubscriptions: List<SubscriptionEntity>,
    val activeCount: Int,
    val pausedCount: Int,
    val canceledCount: Int,
    val totalsByCurrency: List<CurrencyLoad>,
    val selectedDisplayCurrency: String,
    val upcoming7Days: List<SubscriptionEntity>,
    val latestPriceChange: PriceChangeSummary?,
    val priceHistoryMap: Map<Long, List<PriceHistoryEntity>>,
    val savingsByCurrency: List<CurrencyLoad>,
    val overlappingCategories: Map<String, List<SubscriptionEntity>>,
    val selectedCategoryFilter: String?,
    val selectedStatusFilter: SubscriptionStatus?,
    val searchQuery: String,
    val reminderSettings: ReminderSettings,
    val today: LocalDate,
  ) : MainUiState {
    val activeDisplayLoad: CurrencyLoad
      get() = totalsByCurrency.firstOrNull { it.currency == selectedDisplayCurrency }
        ?: totalsByCurrency.firstOrNull()
        ?: CurrencyLoad(selectedDisplayCurrency, 0L, 0L, 0)
  }

  data class Error(val message: String) : MainUiState
}

/**
 * Ekleme / düzenleme formu durumu.
 */
data class SubscriptionFormState(
  val editingId: Long? = null,
  val name: String = "",
  val category: String = SubscriptionCategories.STREAMING,
  val amountInput: String = "",
  val currency: String = "TRY",
  val billingCycle: BillingCycle = BillingCycle.MONTHLY,
  val startDate: LocalDate = LocalDate.now(),
  val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
  val note: String = "",
  val reminderDaysBefore: Int? = null,
  val isFlaggedForSavings: Boolean = false,
  val nameError: String? = null,
  val amountError: String? = null,
  val isSaving: Boolean = false,
) {
  val isEditing: Boolean get() = editingId != null
}
