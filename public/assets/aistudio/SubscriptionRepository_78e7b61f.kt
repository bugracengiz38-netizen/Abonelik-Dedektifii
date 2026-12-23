package com.example.data.repository

import com.example.data.local.InvoiceScanDao
import com.example.data.local.InvoiceScanEntity
import com.example.data.local.PriceHistoryDao
import com.example.data.local.PriceHistoryEntity
import com.example.data.local.SubscriptionDao
import com.example.data.local.SubscriptionEntity
import com.example.data.model.BillingCycle
import com.example.data.model.SubscriptionSourceType
import com.example.data.model.SubscriptionStatus
import com.example.domain.BillingCalculator
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class SubscriptionRepository(
  private val subscriptionDao: SubscriptionDao,
  private val priceHistoryDao: PriceHistoryDao,
  private val invoiceScanDao: InvoiceScanDao? = null,
) {
  val allSubscriptions: Flow<List<SubscriptionEntity>> = subscriptionDao.observeAll()
  val allPriceHistory: Flow<List<PriceHistoryEntity>> = priceHistoryDao.observeAll()
  val latestPriceHistory: Flow<PriceHistoryEntity?> = priceHistoryDao.observeLatest()
  val allInvoiceScans: Flow<List<InvoiceScanEntity>> =
    invoiceScanDao?.observeAll() ?: flowOf(emptyList())

  fun observeSubscription(id: Long): Flow<SubscriptionEntity?> = subscriptionDao.observeById(id)

  fun observePriceHistory(subscriptionId: Long): Flow<List<PriceHistoryEntity>> =
    priceHistoryDao.observeForSubscription(subscriptionId)

  fun observeInvoiceScans(subscriptionId: Long): Flow<List<InvoiceScanEntity>> =
    invoiceScanDao?.observeForSubscription(subscriptionId) ?: flowOf(emptyList())

  suspend fun getSubscriptionOnce(id: Long): SubscriptionEntity? = subscriptionDao.getByIdOnce(id)

  suspend fun getActiveSubscriptionsOnce(): List<SubscriptionEntity> =
    subscriptionDao.getByStatusOnce(SubscriptionStatus.ACTIVE)

  suspend fun addSubscription(subscription: SubscriptionEntity): Long {
    val computedNext = BillingCalculator.computeNextBillingDate(
      startDate = subscription.startDate,
      billingCycle = subscription.billingCycle,
    )
    val sanitized = subscription.copy(
      name = subscription.name.trim(),
      currency = subscription.currency.uppercase(),
      anchorDay = subscription.startDate.dayOfMonth,
      nextBillingDate = computedNext,
      note = subscription.note?.trim()?.takeIf { it.isNotEmpty() },
      updatedAtEpochMillis = System.currentTimeMillis(),
    )
    return subscriptionDao.insert(sanitized)
  }

  /**
   * Aboneliği günceller. Tutar aynı para biriminde değiştiyse otomatik olarak
   * PriceHistoryEntity kaydı oluşturur.
   */
  suspend fun updateSubscription(updated: SubscriptionEntity) {
    val existing = subscriptionDao.getByIdOnce(updated.id)
    val computedNext = BillingCalculator.computeNextBillingDate(
      startDate = updated.startDate,
      billingCycle = updated.billingCycle,
    )
    val sanitized = updated.copy(
      name = updated.name.trim(),
      currency = updated.currency.uppercase(),
      anchorDay = updated.startDate.dayOfMonth,
      nextBillingDate = computedNext,
      note = updated.note?.trim()?.takeIf { it.isNotEmpty() },
      updatedAtEpochMillis = System.currentTimeMillis(),
    )
    subscriptionDao.update(sanitized)

    if (existing != null &&
      existing.currency.equals(sanitized.currency, ignoreCase = true) &&
      existing.amount != sanitized.amount
    ) {
      priceHistoryDao.insert(
        PriceHistoryEntity(
          subscriptionId = sanitized.id,
          oldAmount = existing.amount,
          newAmount = sanitized.amount,
          currency = sanitized.currency,
          changedAt = LocalDate.now(),
          changedAtEpochMillis = System.currentTimeMillis(),
        )
      )
    }
  }

  suspend fun updateStatus(id: Long, newStatus: SubscriptionStatus) {
    val existing = subscriptionDao.getByIdOnce(id) ?: return
    subscriptionDao.update(
      existing.copy(
        status = newStatus,
        updatedAtEpochMillis = System.currentTimeMillis(),
      )
    )
  }

  suspend fun toggleSavingsFlag(id: Long, flagged: Boolean) {
    val existing = subscriptionDao.getByIdOnce(id) ?: return
    subscriptionDao.update(
      existing.copy(
        isFlaggedForSavings = flagged,
        updatedAtEpochMillis = System.currentTimeMillis(),
      )
    )
  }

  suspend fun updateNote(id: Long, note: String?) {
    val existing = subscriptionDao.getByIdOnce(id) ?: return
    subscriptionDao.update(
      existing.copy(
        note = note?.trim()?.takeIf { it.isNotEmpty() },
        updatedAtEpochMillis = System.currentTimeMillis(),
      )
    )
  }

  suspend fun deleteSubscription(id: Long) {
    subscriptionDao.deleteById(id)
  }

  /**
   * Vadesi geçmiş aktif abonelikleri anchorDay koruyarak bugüne/sonrasına taşır.
   */
  suspend fun rollForwardOverdueSubscriptions(today: LocalDate = LocalDate.now()) {
    val actives = subscriptionDao.getByStatusOnce(SubscriptionStatus.ACTIVE)
    actives.forEach { sub ->
      if (sub.nextBillingDate.isBefore(today)) {
        val next = BillingCalculator.rollForwardIfOverdue(
          nextBillingDate = sub.nextBillingDate,
          anchorDay = sub.anchorDay,
          billingCycle = sub.billingCycle,
          today = today,
        )
        subscriptionDao.update(sub.copy(nextBillingDate = next))
      }
    }
  }

  /**
   * OCR sonucunu yeni bir abonelik (sourceType = INVOICE_OCR) olarak kaydeder
   * ve ham tarama kaydını InvoiceScanEntity tablosuna yazar.
   */
  suspend fun recordInvoiceAndCreateSubscription(
    name: String,
    category: String,
    amountMinor: Long,
    currency: String,
    billingCycle: BillingCycle,
    invoiceDate: LocalDate,
    note: String?,
    rawText: String,
    imageUri: String?,
    overallConfidence: Float,
  ): Long {
    val nextBilling = BillingCalculator.computeNextBillingDate(
      startDate = invoiceDate,
      billingCycle = billingCycle,
    )
    // Fatura tarihi bugüne eşitse bir sonraki yenilemeyi 1 dönem sonrasına al
    val resolvedNextBilling = if (nextBilling == invoiceDate) {
      BillingCalculator.advanceOneCycle(
        currentDate = invoiceDate,
        anchorDay = invoiceDate.dayOfMonth,
        billingCycle = billingCycle,
      )
    } else {
      nextBilling
    }

    val newSubId = subscriptionDao.insert(
      SubscriptionEntity(
        name = name.trim(),
        category = category,
        amount = amountMinor,
        currency = currency.uppercase(),
        billingCycle = billingCycle,
        startDate = invoiceDate,
        nextBillingDate = resolvedNextBilling,
        anchorDay = invoiceDate.dayOfMonth,
        status = SubscriptionStatus.ACTIVE,
        sourceType = SubscriptionSourceType.INVOICE_OCR,
        note = note?.trim()?.takeIf { it.isNotEmpty() },
        updatedAtEpochMillis = System.currentTimeMillis(),
      )
    )

    invoiceScanDao?.insert(
      InvoiceScanEntity(
        linkedSubscriptionId = newSubId,
        rawText = rawText,
        imageUri = imageUri,
        parsedServiceName = name.trim(),
        parsedAmountMinor = amountMinor,
        parsedCurrency = currency.uppercase(),
        parsedBillingDate = invoiceDate,
        overallConfidence = overallConfidence,
        appliedAction = "CREATED_NEW",
      )
    )
    return newSubId
  }

  /**
   * OCR sonucunu mevcut bir aboneliğe uygular:
   * - nextBillingDate değerini fatura tarihinden bir sonraki döngüye taşır
   * - Tutar değiştiyse otomatik PriceHistoryEntity ekler
   * - Ham tarama kaydını InvoiceScanEntity tablosuna yazar
   */
  suspend fun recordInvoiceAndUpdateSubscription(
    existingSubscriptionId: Long,
    newAmountMinor: Long,
    currency: String,
    billingCycle: BillingCycle,
    invoiceDate: LocalDate,
    note: String?,
    rawText: String,
    imageUri: String?,
    overallConfidence: Float,
  ): Boolean {
    val existing = subscriptionDao.getByIdOnce(existingSubscriptionId) ?: return false
    val normalizedCurrency = currency.uppercase()

    val nextFromInvoice = BillingCalculator.computeNextBillingDate(
      startDate = invoiceDate,
      billingCycle = billingCycle,
    ).let { candidate ->
      if (candidate == invoiceDate) {
        BillingCalculator.advanceOneCycle(
          currentDate = invoiceDate,
          anchorDay = invoiceDate.dayOfMonth,
          billingCycle = billingCycle,
        )
      } else {
        candidate
      }
    }

    val updated = existing.copy(
      amount = newAmountMinor,
      currency = normalizedCurrency,
      billingCycle = billingCycle,
      anchorDay = invoiceDate.dayOfMonth,
      nextBillingDate = nextFromInvoice,
      status = SubscriptionStatus.ACTIVE,
      sourceType = SubscriptionSourceType.INVOICE_OCR,
      note = note?.trim()?.takeIf { it.isNotEmpty() } ?: existing.note,
      updatedAtEpochMillis = System.currentTimeMillis(),
    )
    subscriptionDao.update(updated)

    if (existing.currency.equals(normalizedCurrency, ignoreCase = true) &&
      existing.amount != newAmountMinor
    ) {
      priceHistoryDao.insert(
        PriceHistoryEntity(
          subscriptionId = existing.id,
          oldAmount = existing.amount,
          newAmount = newAmountMinor,
          currency = normalizedCurrency,
          changedAt = invoiceDate,
          changedAtEpochMillis = System.currentTimeMillis(),
        )
      )
    }

    invoiceScanDao?.insert(
      InvoiceScanEntity(
        linkedSubscriptionId = existing.id,
        rawText = rawText,
        imageUri = imageUri,
        parsedServiceName = existing.name,
        parsedAmountMinor = newAmountMinor,
        parsedCurrency = normalizedCurrency,
        parsedBillingDate = invoiceDate,
        overallConfidence = overallConfidence,
        appliedAction = "UPDATED_EXISTING",
      )
    )
    return true
  }
}
