package com.example

import com.example.data.local.SubscriptionEntity
import com.example.data.model.BillingCycle
import com.example.domain.ocr.InvoiceParser
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InvoiceParserTest {

  @Test
  fun parsesTurkishInvoiceWithThousandAndCommaDecimal() {
    val raw = """
      NETFLIX INTERNATIONAL B.V.
      Fatura Tarihi: 18.12.2026
      Aylık Plan Ücreti
      Ara Toplam: 1.083,25 TL
      KDV %20: 216,65 TL
      Genel Toplam: 1.299,90 TL
    """.trimIndent()

    val draft = InvoiceParser.parse(raw, today = LocalDate.of(2026, 12, 21))

    assertEquals("Netflix", draft.serviceName.value)
    assertFalse(draft.serviceName.isLowConfidence)
    assertEquals(129990L, draft.amountMinor.value)
    assertEquals("TRY", draft.currency.value)
    assertEquals(LocalDate.of(2026, 12, 18), draft.billingDate.value)
    assertEquals(BillingCycle.MONTHLY, draft.billingCycle.value)
    assertTrue(draft.overallConfidence >= 0.80f)
  }

  @Test
  fun parsesUsdReceiptWithDotDecimalAndIsoDate() {
    val raw = """
      OpenAI, LLC
      ChatGPT Plus Subscription
      Annual plan
      Date: 2026-12-05
      Amount Paid: $200.00
    """.trimIndent()

    val draft = InvoiceParser.parse(raw, today = LocalDate.of(2026, 12, 21))

    assertEquals("ChatGPT Plus", draft.serviceName.value)
    assertEquals(20000L, draft.amountMinor.value)
    assertEquals("USD", draft.currency.value)
    assertEquals(LocalDate.of(2026, 12, 5), draft.billingDate.value)
    assertEquals(BillingCycle.YEARLY, draft.billingCycle.value)
  }

  @Test
  fun parsesEuroAndSlashDateAndIgnoresTaxLine() {
    val raw = """
      Spotify AB
      Billing date: 09/11/2026
      VAT: €1.50
      Total Paid: €9,99
    """.trimIndent()

    val draft = InvoiceParser.parse(raw, today = LocalDate.of(2026, 12, 21))

    assertEquals("Spotify", draft.serviceName.value)
    assertEquals(999L, draft.amountMinor.value)
    assertEquals("EUR", draft.currency.value)
    assertEquals(LocalDate.of(2026, 11, 9), draft.billingDate.value)
  }

  @Test
  fun handlesTurkishMonthNameAndTlSymbolPrefix() {
    val raw = """
      Apple.com/bill
      iCloud+ 200 GB
      15 Mart 2026
      Toplam ₺49,99
    """.trimIndent()

    val draft = InvoiceParser.parse(raw, today = LocalDate.of(2026, 12, 21))

    assertEquals("iCloud+", draft.serviceName.value)
    assertEquals(4999L, draft.amountMinor.value)
    assertEquals("TRY", draft.currency.value)
    assertEquals(LocalDate.of(2026, 3, 15), draft.billingDate.value)
  }

  @Test
  fun blankOrBlurryOcrReturnsSafeFallbackDraft() {
    val draft = InvoiceParser.parse("  \n ", today = LocalDate.of(2026, 12, 21))

    assertTrue(draft.isBlankOcr)
    assertNull(draft.serviceName.value)
    assertNull(draft.amountMinor.value)
    assertTrue(draft.serviceName.isLowConfidence)
    assertTrue(draft.amountMinor.isLowConfidence)
    assertEquals(0f, draft.overallConfidence, 0.001f)
  }

  @Test
  fun normalizesVariousAmountFormatsCorrectly() {
    assertEquals(129990L, InvoiceParser.parseNormalizedAmountMinor("1.299,90"))
    assertEquals(129990L, InvoiceParser.parseNormalizedAmountMinor("1,299.90"))
    assertEquals(129990L, InvoiceParser.parseNormalizedAmountMinor("1299.90"))
    assertEquals(129990L, InvoiceParser.parseNormalizedAmountMinor("1299,90"))
    assertEquals(129900L, InvoiceParser.parseNormalizedAmountMinor("1.299"))
    assertNull(InvoiceParser.parseNormalizedAmountMinor("0,00"))
    assertNull(InvoiceParser.parseNormalizedAmountMinor("abc"))
  }

  @Test
  fun findsBestMatchingExistingSubscription() {
    val existing = listOf(
      SubscriptionEntity(id = 1, name = "Netflix Standart", category = "Yayın & Dizi", amount = 18999L),
      SubscriptionEntity(id = 2, name = "Spotify Bireysel", category = "Müzik", amount = 5999L),
    )

    val match = InvoiceParser.findBestSubscriptionMatch("Netflix", existing)
    assertNotNull(match)
    assertEquals(1L, match!!.subscription.id)

    val noMatch = InvoiceParser.findBestSubscriptionMatch("Adobe Cloud", existing)
    assertNull(noMatch)
  }
}
