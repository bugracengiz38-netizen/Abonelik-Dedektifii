package com.example

import com.example.data.local.SubscriptionEntity
import com.example.data.model.BillingCycle
import com.example.data.model.SubscriptionStatus
import com.example.domain.BillingCalculator
import com.example.domain.CurrencyFormatter
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BillingCalculatorTest {

  @Test
  fun monthlyAnchor31ClampsToFeb28AndReturnsToMar31() {
    val start = LocalDate.of(2026, 1, 31)
    val febNext = BillingCalculator.computeNextBillingDate(
      startDate = start,
      billingCycle = BillingCycle.MONTHLY,
      today = LocalDate.of(2026, 2, 1),
    )
    assertEquals(LocalDate.of(2026, 2, 28), febNext)

    val marNext = BillingCalculator.computeNextBillingDate(
      startDate = start,
      billingCycle = BillingCycle.MONTHLY,
      today = LocalDate.of(2026, 3, 1),
    )
    assertEquals(LocalDate.of(2026, 3, 31), marNext)
  }

  @Test
  fun monthlyAnchor31HandlesLeapYearFeb29() {
    val start = LocalDate.of(2024, 1, 31)
    val febNext = BillingCalculator.computeNextBillingDate(
      startDate = start,
      billingCycle = BillingCycle.MONTHLY,
      today = LocalDate.of(2024, 2, 10),
    )
    assertEquals(LocalDate.of(2024, 2, 29), febNext)

    val marNext = BillingCalculator.rollForwardIfOverdue(
      nextBillingDate = febNext,
      anchorDay = 31,
      billingCycle = BillingCycle.MONTHLY,
      today = LocalDate.of(2024, 3, 1),
    )
    assertEquals(LocalDate.of(2024, 3, 31), marNext)
  }

  @Test
  fun yearlyLeapDayReturnsOnNextLeapYear() {
    val start = LocalDate.of(2024, 2, 29)
    val y2025 = BillingCalculator.computeNextBillingDate(
      startDate = start,
      billingCycle = BillingCycle.YEARLY,
      today = LocalDate.of(2024, 6, 1),
    )
    assertEquals(LocalDate.of(2025, 2, 28), y2025)

    val y2028 = BillingCalculator.computeNextBillingDate(
      startDate = start,
      billingCycle = BillingCycle.YEARLY,
      today = LocalDate.of(2027, 6, 1),
    )
    assertEquals(LocalDate.of(2028, 2, 29), y2028)
  }

  @Test
  fun pausedAndCanceledExcludedFromTotalsAndGroupedByCurrency() {
    val subs = listOf(
      SubscriptionEntity(
        id = 1,
        name = "Netflix",
        category = "Yayın & Dizi",
        amount = 20000L,
        currency = "TRY",
        billingCycle = BillingCycle.MONTHLY,
        status = SubscriptionStatus.ACTIVE,
      ),
      SubscriptionEntity(
        id = 2,
        name = "Spor",
        category = "Spor & Sağlık",
        amount = 100000L,
        currency = "TRY",
        billingCycle = BillingCycle.MONTHLY,
        status = SubscriptionStatus.PAUSED,
      ),
      SubscriptionEntity(
        id = 3,
        name = "Oyun",
        category = "Oyun",
        amount = 30000L,
        currency = "TRY",
        billingCycle = BillingCycle.MONTHLY,
        status = SubscriptionStatus.CANCELED,
      ),
      SubscriptionEntity(
        id = 4,
        name = "ChatGPT Plus",
        category = "Yapay Zekâ",
        amount = 2000L,
        currency = "USD",
        billingCycle = BillingCycle.MONTHLY,
        status = SubscriptionStatus.ACTIVE,
      ),
      SubscriptionEntity(
        id = 5,
        name = "Yıllık Bulut",
        category = "Bulut & Depolama",
        amount = 120000L,
        currency = "TRY",
        billingCycle = BillingCycle.YEARLY,
        status = SubscriptionStatus.ACTIVE,
        isFlaggedForSavings = true,
      ),
    )

    val totals = BillingCalculator.calculateTotalsByCurrency(subs)
    assertEquals(2, totals.size)

    val tryLoad = totals.first { it.currency == "TRY" }
    assertEquals(30000L, tryLoad.monthlyTotalMinor) // 200 TL + (1200 / 12 = 100 TL)
    assertEquals(360000L, tryLoad.yearlyTotalMinor) // 2400 TL + 1200 TL
    assertEquals(2, tryLoad.activeCount)

    val usdLoad = totals.first { it.currency == "USD" }
    assertEquals(2000L, usdLoad.monthlyTotalMinor)
    assertEquals(24000L, usdLoad.yearlyTotalMinor)

    val savings = BillingCalculator.calculatePotentialSavingsByCurrency(subs)
    assertEquals(1, savings.size)
    assertEquals("TRY", savings.first().currency)
    assertEquals(10000L, savings.first().monthlyTotalMinor)
    assertEquals(120000L, savings.first().yearlyTotalMinor)
  }

  @Test
  fun priceDeltaCalculatesIncreaseCorrectly() {
    val delta = BillingCalculator.calculatePriceDelta(10000L, 12500L)
    assertEquals(2500L, delta.diffMinor)
    assertTrue(delta.isIncrease)
    assertEquals(25.0, delta.percentChange!!, 0.01)
  }

  @Test
  fun parseAmountInputHandlesTurkishAndDotDecimals() {
    assertEquals(18999L, CurrencyFormatter.parseAmountInputToMinor("189,99"))
    assertEquals(18999L, CurrencyFormatter.parseAmountInputToMinor("189.99"))
    assertEquals(125050L, CurrencyFormatter.parseAmountInputToMinor("1.250,50"))
    assertEquals(10000L, CurrencyFormatter.parseAmountInputToMinor("100"))
    assertNull(CurrencyFormatter.parseAmountInputToMinor("0"))
    assertNull(CurrencyFormatter.parseAmountInputToMinor("-5"))
    assertNull(CurrencyFormatter.parseAmountInputToMinor("abc"))
  }
}
