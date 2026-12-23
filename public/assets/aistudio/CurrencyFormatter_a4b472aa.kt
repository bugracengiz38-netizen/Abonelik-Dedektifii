package com.example.domain

import com.example.data.model.SupportedCurrency
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * Türkçe yerel ayarlara uygun tutar, yüzde ve tarih biçimlendiriciler.
 */
object CurrencyFormatter {
  private val turkishLocale: Locale = Locale.forLanguageTag("tr-TR")
  private val shortDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM", turkishLocale)
  private val fullDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMMM yyyy", turkishLocale)

  private val symbols = DecimalFormatSymbols(turkishLocale).apply {
    groupingSeparator = '.'
    decimalSeparator = ','
  }

  fun formatMinor(
    amountMinor: Long,
    currencyCode: String,
    hideZeroDecimals: Boolean = false,
  ): String {
    val currency = SupportedCurrency.fromCode(currencyCode)
    val value = BigDecimal.valueOf(amountMinor).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
    val hasDecimals = amountMinor % 100L != 0L
    val pattern = if (hideZeroDecimals && !hasDecimals) "#,##0" else "#,##0.00"
    val formatter = DecimalFormat(pattern, symbols)
    val formatted = formatter.format(value)
    return if (currency == SupportedCurrency.TRY) {
      "$formatted ${currency.symbol}"
    } else {
      "${currency.symbol}$formatted"
    }
  }

  fun formatSignedDelta(diffMinor: Long, currencyCode: String): String {
    val prefix = when {
      diffMinor > 0L -> "+"
      diffMinor < 0L -> "-"
      else -> ""
    }
    return "$prefix${formatMinor(abs(diffMinor), currencyCode, hideZeroDecimals = true)}"
  }

  fun formatPercent(percent: Double?): String {
    if (percent == null) return "—"
    val prefix = if (percent > 0.0) "+" else ""
    val formatted = DecimalFormat("0.#", symbols).format(percent)
    return "$prefix%$formatted"
  }

  fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

  fun formatFullDate(date: LocalDate): String = date.format(fullDateFormatter)

  fun formatDaysRemaining(days: Long): String = when {
    days < 0L -> "${abs(days)} gün geçti"
    days == 0L -> "Bugün"
    days == 1L -> "Yarın"
    else -> "$days gün kaldı"
  }

  /**
   * Kullanıcı girişini (örn. "189,99", "189.99", "190") kuruş bazlı Long'a çevirir.
   */
  fun parseAmountInputToMinor(input: String): Long? {
    val cleaned = input.trim().replace(" ", "")
    if (cleaned.isEmpty()) return null
    val normalized = when {
      cleaned.contains(',') && cleaned.contains('.') -> {
        // Örn: 1.250,50 -> 1250.50
        cleaned.replace(".", "").replace(",", ".")
      }
      cleaned.contains(',') -> cleaned.replace(",", ".")
      else -> cleaned
    }
    val decimal = normalized.toBigDecimalOrNull() ?: return null
    if (decimal <= BigDecimal.ZERO) return null
    return decimal
      .multiply(BigDecimal.valueOf(100))
      .setScale(0, RoundingMode.HALF_UP)
      .toLong()
  }

  fun minorToInputString(amountMinor: Long): String {
    if (amountMinor <= 0L) return ""
    val value = BigDecimal.valueOf(amountMinor).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
    return if (amountMinor % 100L == 0L) {
      value.setScale(0, RoundingMode.DOWN).toPlainString()
    } else {
      value.toPlainString().replace(".", ",")
    }
  }
}
