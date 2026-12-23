package com.example.domain

import com.example.data.local.SubscriptionEntity
import com.example.data.model.BillingCycle
import com.example.data.model.SubscriptionStatus
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Tek bir para birimi için aylık ve yıllık toplam yük.
 */
data class CurrencyLoad(
  val currency: String,
  val monthlyTotalMinor: Long,
  val yearlyTotalMinor: Long,
  val activeCount: Int,
)

/**
 * Fiyat değişim özeti.
 */
data class PriceDelta(
  val diffMinor: Long,
  val percentChange: Double?,
  val isIncrease: Boolean,
  val isDecrease: Boolean,
)

/**
 * Saf hesaplama ve tarih yardımcıları (Android bağımlılığı yoktur, birim testine uygundur).
 */
object BillingCalculator {

  /**
   * Verilen [anchorDay] (1..31) ve [targetMonth] için geçerli son günü aşmayacak tarihi döndürür.
   * Örn: anchorDay = 31, targetMonth = 2026-02 -> 2026-02-28
   *      anchorDay = 31, targetMonth = 2024-02 -> 2024-02-29 (artık yıl)
   *      anchorDay = 31, targetMonth = 2026-03 -> 2026-03-31 (özgün güne geri döner!)
   */
  fun resolveDateForMonth(targetMonth: YearMonth, anchorDay: Int): LocalDate {
    val safeDay = anchorDay.coerceIn(1, targetMonth.lengthOfMonth())
    return targetMonth.atDay(safeDay)
  }

  /**
   * Mevcut dönem tarihinden bir sonraki yenileme tarihini [anchorDay] koruyarak hesaplar.
   */
  fun advanceOneCycle(
    currentDate: LocalDate,
    anchorDay: Int,
    billingCycle: BillingCycle,
  ): LocalDate {
    val nextMonth = when (billingCycle) {
      BillingCycle.MONTHLY -> YearMonth.from(currentDate).plusMonths(1)
      BillingCycle.YEARLY -> YearMonth.from(currentDate).plusYears(1)
    }
    return resolveDateForMonth(nextMonth, anchorDay)
  }

  /**
   * Başlangıç tarihi, döngü ve bugünün tarihine göre bir sonraki geçerli yenileme tarihini bulur.
   * Başlangıç tarihi bugün veya gelecekteyse doğrudan kendisini döndürür.
   */
  fun computeNextBillingDate(
    startDate: LocalDate,
    billingCycle: BillingCycle,
    today: LocalDate = LocalDate.now(),
  ): LocalDate {
    if (!startDate.isBefore(today)) {
      return startDate
    }

    val anchorDay = startDate.dayOfMonth
    var step = 1L
    var candidate = startDate
    while (candidate.isBefore(today)) {
      val targetMonth = when (billingCycle) {
        BillingCycle.MONTHLY -> YearMonth.from(startDate).plusMonths(step)
        BillingCycle.YEARLY -> YearMonth.from(startDate).plusYears(step)
      }
      candidate = resolveDateForMonth(targetMonth, anchorDay)
      step++
    }
    return candidate
  }

  /**
   * Kayıtlı bir aboneliğin yenileme tarihi geçmişse [today] veya sonrasına günceller.
   * [anchorDay] her zaman korunduğu için ay sonu kayması oluşmaz.
   */
  fun rollForwardIfOverdue(
    nextBillingDate: LocalDate,
    anchorDay: Int,
    billingCycle: BillingCycle,
    today: LocalDate = LocalDate.now(),
  ): LocalDate {
    if (!nextBillingDate.isBefore(today)) {
      return nextBillingDate
    }
    val baseMonth = YearMonth.from(nextBillingDate)
    var step = 1L
    var candidate = nextBillingDate
    while (candidate.isBefore(today)) {
      val targetMonth = when (billingCycle) {
        BillingCycle.MONTHLY -> baseMonth.plusMonths(step)
        BillingCycle.YEARLY -> baseMonth.plusYears(step)
      }
      candidate = resolveDateForMonth(targetMonth, anchorDay)
      step++
    }
    return candidate
  }

  /**
   * Bugünden itibaren yenileme tarihine kalan gün sayısı.
   * 0 = bugün, pozitif = gelecek, negatif = geçmiş.
   */
  fun daysUntilRenewal(
    nextBillingDate: LocalDate,
    today: LocalDate = LocalDate.now(),
  ): Long = ChronoUnit.DAYS.between(today, nextBillingDate)

  /**
   * Aboneliğin aylık eşdeğer tutarı (kuruş/cent cinsinden).
   * Yıllık planlar BigDecimal HALF_UP ile 12'ye bölünür.
   */
  fun monthlyEquivalentMinor(amountMinor: Long, billingCycle: BillingCycle): Long {
    return when (billingCycle) {
      BillingCycle.MONTHLY -> amountMinor
      BillingCycle.YEARLY -> BigDecimal.valueOf(amountMinor)
        .divide(BigDecimal.valueOf(12L), 0, RoundingMode.HALF_UP)
        .toLong()
    }
  }

  /**
   * Aboneliğin yıllık eşdeğer tutarı (kuruş/cent cinsinden).
   */
  fun yearlyEquivalentMinor(amountMinor: Long, billingCycle: BillingCycle): Long {
    return when (billingCycle) {
      BillingCycle.MONTHLY -> amountMinor * 12L
      BillingCycle.YEARLY -> amountMinor
    }
  }

  /**
   * Sadece ACTIVE abonelikleri para birimine göre gruplayarak aylık ve yıllık yükü hesaplar.
   * Farklı para birimleri asla doğrudan toplanmaz!
   */
  fun calculateTotalsByCurrency(subscriptions: List<SubscriptionEntity>): List<CurrencyLoad> {
    return subscriptions
      .asSequence()
      .filter { it.status == SubscriptionStatus.ACTIVE }
      .groupBy { it.currency.uppercase() }
      .map { (currency, list) ->
        val monthly = list.sumOf { monthlyEquivalentMinor(it.amount, it.billingCycle) }
        val yearly = list.sumOf { yearlyEquivalentMinor(it.amount, it.billingCycle) }
        CurrencyLoad(
          currency = currency,
          monthlyTotalMinor = monthly,
          yearlyTotalMinor = yearly,
          activeCount = list.size,
        )
      }
      .sortedWith(compareByDescending<CurrencyLoad> { it.activeCount }.thenBy { it.currency })
  }

  /**
   * Kullanılmayan/çakışan olarak işaretlenmiş ACTIVE aboneliklerden doğan
   * tahmini aylık ve yıllık tasarruf tutarını para birimine göre hesaplar.
   */
  fun calculatePotentialSavingsByCurrency(
    subscriptions: List<SubscriptionEntity>,
  ): List<CurrencyLoad> {
    return subscriptions
      .asSequence()
      .filter { it.status == SubscriptionStatus.ACTIVE && it.isFlaggedForSavings }
      .groupBy { it.currency.uppercase() }
      .map { (currency, list) ->
        val monthly = list.sumOf { monthlyEquivalentMinor(it.amount, it.billingCycle) }
        val yearly = list.sumOf { yearlyEquivalentMinor(it.amount, it.billingCycle) }
        CurrencyLoad(
          currency = currency,
          monthlyTotalMinor = monthly,
          yearlyTotalMinor = yearly,
          activeCount = list.size,
        )
      }
      .sortedWith(compareByDescending<CurrencyLoad> { it.monthlyTotalMinor }.thenBy { it.currency })
  }

  /**
   * Önümüzdeki [windowDays] gün içinde (bugün dahil) yenilenecek ACTIVE abonelikleri döndürür.
   */
  fun getUpcomingSubscriptions(
    subscriptions: List<SubscriptionEntity>,
    today: LocalDate = LocalDate.now(),
    windowDays: Long = 7L,
  ): List<SubscriptionEntity> {
    return subscriptions
      .filter { sub ->
        if (sub.status != SubscriptionStatus.ACTIVE) return@filter false
        val days = daysUntilRenewal(sub.nextBillingDate, today)
        days in 0L..windowDays
      }
      .sortedBy { it.nextBillingDate }
  }

  /**
   * Kategori bazında çakışan aktif abonelikleri tespit eder (aynı kategoride >= 2 aktif kayıt).
   */
  fun findOverlappingCategories(subscriptions: List<SubscriptionEntity>): Map<String, List<SubscriptionEntity>> {
    return subscriptions
      .filter { it.status == SubscriptionStatus.ACTIVE }
      .groupBy { it.category }
      .filter { (_, items) -> items.size >= 2 }
  }

  /**
   * İki tutar arasındaki net farkı ve yüzde değişimi hesaplar.
   */
  fun calculatePriceDelta(oldAmountMinor: Long, newAmountMinor: Long): PriceDelta {
    val diff = newAmountMinor - oldAmountMinor
    val pct = if (oldAmountMinor > 0L) {
      (diff.toDouble() / oldAmountMinor.toDouble()) * 100.0
    } else {
      null
    }
    return PriceDelta(
      diffMinor = diff,
      percentChange = pct,
      isIncrease = diff > 0L,
      isDecrease = diff < 0L,
    )
  }
}
