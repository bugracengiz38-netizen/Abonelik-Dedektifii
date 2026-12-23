package com.example.ui.state

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.PriceHistoryEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.model.BillingCycle
import com.example.data.model.SubscriptionStatus
import com.example.data.model.SubscriptionTemplate
import com.example.data.preferences.ReminderPreferences
import com.example.data.repository.SubscriptionRepository
import com.example.domain.BillingCalculator
import com.example.domain.CurrencyFormatter
import com.example.worker.ReminderScheduler
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SubscriptionViewModel(
  private val repository: SubscriptionRepository,
  private val reminderPreferences: ReminderPreferences,
) : ViewModel() {

  private val selectedCategoryFilter = MutableStateFlow<String?>(null)
  private val selectedStatusFilter = MutableStateFlow<SubscriptionStatus?>(null)
  private val searchQuery = MutableStateFlow("")

  private val _formState = MutableStateFlow(SubscriptionFormState())
  val formState: StateFlow<SubscriptionFormState> = _formState.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  init {
    // Uygulama açılışında vadesi geçmiş aktif abonelikleri anchorDay koruyarak ileri sar
    viewModelScope.launch {
      repository.rollForwardOverdueSubscriptions(LocalDate.now())
    }
  }

  val uiState: StateFlow<MainUiState> = combine(
    repository.allSubscriptions,
    repository.allPriceHistory,
    reminderPreferences.settingsFlow,
    selectedCategoryFilter,
    selectedStatusFilter,
    searchQuery,
  ) { args ->
    @Suppress("UNCHECKED_CAST")
    val subscriptions = args[0] as List<SubscriptionEntity>
    @Suppress("UNCHECKED_CAST")
    val history = args[1] as List<PriceHistoryEntity>
    val settings = args[2] as com.example.data.preferences.ReminderSettings
    val categoryFilter = args[3] as String?
    val statusFilter = args[4] as SubscriptionStatus?
    val query = args[5] as String

    val today = LocalDate.now()
    val filtered = subscriptions.filter { sub ->
      val matchesCategory = categoryFilter == null || sub.category == categoryFilter
      val matchesStatus = statusFilter == null || sub.status == statusFilter
      val trimmedQuery = query.trim()
      val matchesQuery = trimmedQuery.isEmpty() ||
        sub.name.contains(trimmedQuery, ignoreCase = true) ||
        sub.category.contains(trimmedQuery, ignoreCase = true)
      matchesCategory && matchesStatus && matchesQuery
    }

    val totalsByCurrency = BillingCalculator.calculateTotalsByCurrency(subscriptions)
    val selectedCurrency = if (totalsByCurrency.any { it.currency == settings.primaryCurrency }) {
      settings.primaryCurrency
    } else {
      totalsByCurrency.firstOrNull()?.currency ?: settings.primaryCurrency
    }

    val historyBySub = history.groupBy { it.subscriptionId }
    val latestEntry = history.firstOrNull()
    val latestSummary = latestEntry?.let { entry ->
      val subName = subscriptions.firstOrNull { it.id == entry.subscriptionId }?.name
      if (subName != null) {
        PriceChangeSummary(
          subscriptionId = entry.subscriptionId,
          subscriptionName = subName,
          entry = entry,
          delta = BillingCalculator.calculatePriceDelta(entry.oldAmount, entry.newAmount),
        )
      } else {
        null
      }
    }

    MainUiState.Success(
      allSubscriptions = subscriptions,
      filteredSubscriptions = filtered,
      activeCount = subscriptions.count { it.status == SubscriptionStatus.ACTIVE },
      pausedCount = subscriptions.count { it.status == SubscriptionStatus.PAUSED },
      canceledCount = subscriptions.count { it.status == SubscriptionStatus.CANCELED },
      totalsByCurrency = totalsByCurrency,
      selectedDisplayCurrency = selectedCurrency,
      upcoming7Days = BillingCalculator.getUpcomingSubscriptions(subscriptions, today, 7L),
      latestPriceChange = latestSummary,
      priceHistoryMap = historyBySub,
      savingsByCurrency = BillingCalculator.calculatePotentialSavingsByCurrency(subscriptions),
      overlappingCategories = BillingCalculator.findOverlappingCategories(subscriptions),
      selectedCategoryFilter = categoryFilter,
      selectedStatusFilter = statusFilter,
      searchQuery = query,
      reminderSettings = settings,
      today = today,
    ) as MainUiState
  }
    .catch { throwable ->
      emit(MainUiState.Error(throwable.localizedMessage ?: "Veriler yüklenirken hata oluştu."))
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = MainUiState.Loading,
    )

  fun setCategoryFilter(category: String?) {
    selectedCategoryFilter.value = category
  }

  fun setStatusFilter(status: SubscriptionStatus?) {
    selectedStatusFilter.value = status
  }

  fun setSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun setDisplayCurrency(currency: String) {
    viewModelScope.launch {
      reminderPreferences.setPrimaryCurrency(currency)
    }
  }

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  // --- Form Yönetimi ---

  fun prepareNewForm(template: SubscriptionTemplate? = null) {
    _formState.value = if (template != null) {
      SubscriptionFormState(
        name = template.name,
        category = template.category,
        amountInput = CurrencyFormatter.minorToInputString(template.suggestedAmountMinor),
        currency = template.currency,
        billingCycle = template.billingCycle,
        startDate = LocalDate.now(),
      )
    } else {
      SubscriptionFormState(startDate = LocalDate.now())
    }
  }

  fun prepareEditForm(subscription: SubscriptionEntity) {
    _formState.value = SubscriptionFormState(
      editingId = subscription.id,
      name = subscription.name,
      category = subscription.category,
      amountInput = CurrencyFormatter.minorToInputString(subscription.amount),
      currency = subscription.currency,
      billingCycle = subscription.billingCycle,
      startDate = subscription.startDate,
      status = subscription.status,
      note = subscription.note.orEmpty(),
      reminderDaysBefore = subscription.reminderDaysBefore,
      isFlaggedForSavings = subscription.isFlaggedForSavings,
    )
  }

  fun applyTemplate(template: SubscriptionTemplate) {
    _formState.update { current ->
      current.copy(
        name = template.name,
        category = template.category,
        amountInput = CurrencyFormatter.minorToInputString(template.suggestedAmountMinor),
        currency = template.currency,
        billingCycle = template.billingCycle,
        nameError = null,
        amountError = null,
      )
    }
  }

  fun onFormNameChange(value: String) {
    _formState.update { it.copy(name = value, nameError = null) }
  }

  fun onFormCategoryChange(value: String) {
    _formState.update { it.copy(category = value) }
  }

  fun onFormAmountChange(value: String) {
    _formState.update { it.copy(amountInput = value, amountError = null) }
  }

  fun onFormCurrencyChange(value: String) {
    _formState.update { it.copy(currency = value) }
  }

  fun onFormCycleChange(value: BillingCycle) {
    _formState.update { it.copy(billingCycle = value) }
  }

  fun onFormStartDateChange(value: LocalDate) {
    _formState.update { it.copy(startDate = value) }
  }

  fun onFormStatusChange(value: SubscriptionStatus) {
    _formState.update { it.copy(status = value) }
  }

  fun onFormNoteChange(value: String) {
    _formState.update { it.copy(note = value) }
  }

  fun onFormReminderDaysChange(value: Int?) {
    _formState.update { it.copy(reminderDaysBefore = value) }
  }

  fun onFormSavingsFlagChange(value: Boolean) {
    _formState.update { it.copy(isFlaggedForSavings = value) }
  }

  fun saveForm(onSaved: () -> Unit) {
    val form = _formState.value
    val trimmedName = form.name.trim()
    val amountMinor = CurrencyFormatter.parseAmountInputToMinor(form.amountInput)

    var hasError = false
    if (trimmedName.isEmpty()) {
      _formState.update { it.copy(nameError = "Abonelik adı gerekli.") }
      hasError = true
    }
    if (amountMinor == null || amountMinor <= 0L) {
      _formState.update { it.copy(amountError = "Geçerli bir tutar girin (ör. 189,99).") }
      hasError = true
    }
    if (hasError || amountMinor == null) return

    _formState.update { it.copy(isSaving = true) }

    viewModelScope.launch {
      val nextDate = BillingCalculator.computeNextBillingDate(
        startDate = form.startDate,
        billingCycle = form.billingCycle,
      )
      val entity = SubscriptionEntity(
        id = form.editingId ?: 0L,
        name = trimmedName,
        category = form.category,
        amount = amountMinor,
        currency = form.currency,
        billingCycle = form.billingCycle,
        startDate = form.startDate,
        nextBillingDate = nextDate,
        anchorDay = form.startDate.dayOfMonth,
        status = form.status,
        note = form.note.trim().takeIf { it.isNotEmpty() },
        reminderDaysBefore = form.reminderDaysBefore,
        isFlaggedForSavings = form.isFlaggedForSavings,
      )

      if (form.isEditing) {
        repository.updateSubscription(entity)
        _feedbackMessage.value = "$trimmedName güncellendi."
      } else {
        repository.addSubscription(entity)
        _feedbackMessage.value = "$trimmedName eklendi."
      }
      _formState.update { it.copy(isSaving = false) }
      onSaved()
    }
  }

  // --- Hızlı Eylemler ---

  fun updateSubscriptionStatus(id: Long, status: SubscriptionStatus) {
    viewModelScope.launch {
      repository.updateStatus(id, status)
      _feedbackMessage.value = "Durum: ${status.label}"
    }
  }

  fun toggleSavingsFlag(id: Long, flagged: Boolean) {
    viewModelScope.launch {
      repository.toggleSavingsFlag(id, flagged)
    }
  }

  fun deleteSubscription(id: Long, onDeleted: () -> Unit = {}) {
    viewModelScope.launch {
      repository.deleteSubscription(id)
      _feedbackMessage.value = "Abonelik silindi."
      onDeleted()
    }
  }

  // --- Hatırlatıcı Ayarları ---

  fun setRemindersEnabled(context: Context, enabled: Boolean) {
    viewModelScope.launch {
      reminderPreferences.setEnabled(enabled)
      if (enabled) {
        ReminderScheduler.scheduleDailyCheck(context)
      } else {
        ReminderScheduler.cancelDailyCheck(context)
      }
    }
  }

  fun setReminderDaysBefore(days: Int) {
    viewModelScope.launch {
      reminderPreferences.setDaysBefore(days)
    }
  }

  fun triggerImmediateCheck(context: Context) {
    ReminderScheduler.runImmediateCheck(context)
    viewModelScope.launch {
      reminderPreferences.recordLastCheck(System.currentTimeMillis())
      _feedbackMessage.value = "Yenileme kontrolü başlatıldı."
    }
  }

  class Factory(
    private val repository: SubscriptionRepository,
    private val reminderPreferences: ReminderPreferences,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(SubscriptionViewModel::class.java)) {
        return SubscriptionViewModel(repository, reminderPreferences) as T
      }
      throw IllegalArgumentException("Bilinmeyen ViewModel sınıfı: ${modelClass.name}")
    }
  }
}
