package com.example.domain.ocr

import com.example.data.local.SubscriptionEntity
import com.example.data.model.BillingCycle
import com.example.data.model.SubscriptionCategories
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DateTimeException
import java.time.LocalDate
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Fatura / dekont ham OCR metninden servis adı, tutar, para birimi, tarih ve
 * fatura döngüsünü çıkaran saf Kotlin ayrıştırıcısı (birim testine tam uygundur).
 */
object InvoiceParser {

  private val turkishLocale: Locale = Locale.forLanguageTag("tr-TR")

  private data class KnownService(
    val canonicalName: String,
    val category: String,
    val keywords: List<String>,
  )

  private val knownServices: List<KnownService> = listOf(
    KnownService("Netflix", SubscriptionCategories.STREAMING, listOf("netflix")),
    KnownService("Spotify", SubscriptionCategories.MUSIC, listOf("spotify")),
    KnownService("YouTube Premium", SubscriptionCategories.STREAMING, listOf("youtube premium", "youtube music", "google *youtube", "youtube")),
    KnownService("iCloud+", SubscriptionCategories.CLOUD, listOf("icloud+", "icloud", "apple.com/bill", "apple com bill")),
    KnownService("Google One", SubscriptionCategories.CLOUD, listOf("google one", "google *google one", "google storage")),
    KnownService("ChatGPT Plus", SubscriptionCategories.AI, listOf("chatgpt", "openai")),
    KnownService("Claude Pro", SubscriptionCategories.AI, listOf("claude", "anthropic")),
    KnownService("Amazon Prime", SubscriptionCategories.SHOPPING, listOf("amazon prime", "amzn prime", "prime video")),
    KnownService("Disney+", SubscriptionCategories.STREAMING, listOf("disney+", "disney plus", "disneyplus")),
    KnownService("BluTV", SubscriptionCategories.STREAMING, listOf("blutv", "blu tv")),
    KnownService("Exxen", SubscriptionCategories.STREAMING, listOf("exxen")),
    KnownService("Gain", SubscriptionCategories.STREAMING, listOf("gain medya", "gain.tv")),
    KnownService("Tabii", SubscriptionCategories.STREAMING, listOf("tabii")),
    KnownService("Xbox Game Pass", SubscriptionCategories.GAMING, listOf("game pass", "xbox", "microsoft *xbox")),
    KnownService("PlayStation Plus", SubscriptionCategories.GAMING, listOf("playstation", "ps plus", "psn")),
    KnownService("Steam", SubscriptionCategories.GAMING, listOf("steam")),
    KnownService("Microsoft 365", SubscriptionCategories.PRODUCTIVITY, listOf("microsoft 365", "office 365")),
    KnownService("Adobe Creative Cloud", SubscriptionCategories.PRODUCTIVITY, listOf("adobe", "creative cloud")),
    KnownService("Dropbox", SubscriptionCategories.CLOUD, listOf("dropbox")),
    KnownService("Notion", SubscriptionCategories.PRODUCTIVITY, listOf("notion")),
    KnownService("Canva", SubscriptionCategories.PRODUCTIVITY, listOf("canva")),
    KnownService("Figma", SubscriptionCategories.PRODUCTIVITY, listOf("figma")),
    KnownService("Duolingo", SubscriptionCategories.PRODUCTIVITY, listOf("duolingo")),
    KnownService("Hepsiburada Premium", SubscriptionCategories.SHOPPING, listOf("hepsiburada", "hepsipay")),
    KnownService("Trendyol Plus", SubscriptionCategories.SHOPPING, listOf("trendyol")),
    KnownService("TV+", SubscriptionCategories.STREAMING, listOf("turkcell tv", "tv+")),
  )

  private val totalKeywords = listOf(
    "genel toplam", "ödenecek tutar", "odenecek tutar", "ödenen tutar", "odenen tutar",
    "toplam tutar", "fatura tutarı", "fatura tutari", "toplam", "tahsilat", "tahsil edilen",
    "amount due", "amount paid", "grand total", "total paid", "total", "tutar", "paid",
  )

  private val negativeAmountKeywords = listOf(
    "kdv", "vergi", "tax", "vat", "indirim", "discount", "ara toplam", "subtotal",
    "iskonto", "taksit", "bakiye", "limit", "fatura no", "müşteri no", "musteri no",
    "sipariş no", "siparis no", "iban", "kart no", "card",
  )

  private val dateKeywords = listOf(
    "fatura tarihi", "ödeme tarihi", "odeme tarihi", "işlem tarihi", "islem tarihi",
    "düzenleme tarihi", "duzenleme tarihi", "son ödeme", "billing date", "invoice date",
    "payment date", "paid on", "date", "tarih",
  )

  private val yearlyKeywords = listOf(
    "yıllık", "yillik", "senelik", "annual", "yearly", "12 ay", "12 months", "1 yıl", "1 year",
    "/yıl", "/yil", "/year", "yıllık plan", "annual plan",
  )

  private val monthlyKeywords = listOf(
    "aylık", "aylik", "monthly", "her ay", "1 ay", "1 month", "/ay", "/month", "aylık plan",
    "monthly plan",
  )

  private val noiseServiceWords = listOf(
    "fatura", "dekont", "makbuz", "ödeme", "odeme", "işlem", "islem", "tarih", "toplam",
    "tutar", "kdv", "vergi", "bankası", "bankasi", "bank", "invoice", "receipt", "total",
    "amount", "date", "sayın", "sayin", "müşteri", "musteri", "vkn", "tckn", "iban",
    "teşekkür", "tesekkur", "thank you", "mersis", "adres", "tel:", "fax:", "e-arşiv",
    "e-arsiv", "e-fatura",
  )

  private val turkishMonths: Map<String, Int> = mapOf(
    "ocak" to 1, "oca" to 1, "jan" to 1, "january" to 1,
    "şubat" to 2, "subat" to 2, "şub" to 2, "sub" to 2, "feb" to 2, "february" to 2,
    "mart" to 3, "mar" to 3, "march" to 3,
    "nisan" to 4, "nis" to 4, "apr" to 4, "april" to 4,
    "mayıs" to 5, "mayis" to 5, "may" to 5,
    "haziran" to 6, "haz" to 6, "jun" to 6, "june" to 6,
    "temmuz" to 7, "tem" to 7, "jul" to 7, "july" to 7,
    "ağustos" to 8, "agustos" to 8, "ağu" to 8, "agu" to 8, "aug" to 8, "august" to 8,
    "eylül" to 9, "eylul" to 9, "eyl" to 9, "sep" to 9, "september" to 9,
    "ekim" to 10, "eki" to 10, "oct" to 10, "october" to 10,
    "kasım" to 11, "kasim" to 11, "kas" to 11, "nov" to 11, "november" to 11,
    "aralık" to 12, "aralik" to 12, "ara" to 12, "dec" to 12, "december" to 12,
  )

  // Örn: ₺ 1.299,90 | 1.299,90 TL | $20.00 | € 9,99 | 1299.90 TRY | 189,99
  private val currencyBeforeAmountRegex = Regex(
    """(₺|€|\$|£|TRY|TL|USD|EUR|GBP)\s*([0-9]{1,3}(?:[.,][0-9]{3})*(?:[.,][0-9]{1,2})|[0-9]+(?:[.,][0-9]{1,2})?)""",
    RegexOption.IGNORE_CASE,
  )
  private val amountBeforeCurrencyRegex = Regex(
    """([0-9]{1,3}(?:[.,][0-9]{3})*(?:[.,][0-9]{1,2})|[0-9]+(?:[.,][0-9]{1,2}))\s*(₺|€|\$|£|TRY|TL|USD|EUR|GBP)\b""",
    RegexOption.IGNORE_CASE,
  )
  private val plainAmountRegex = Regex(
    """(?<![\d/.-])([0-9]{1,3}(?:[.,][0-9]{3})+[.,][0-9]{2}|[0-9]+[.,][0-9]{2})(?![\d/.-])"""
  )

  // Tarih kalıpları
  private val dmyDateRegex = Regex("""\b(\d{1,2})[./-](\d{1,2})[./-](\d{4})\b""")
  private val ymdDateRegex = Regex("""\b(\d{4})[./-](\d{1,2})[./-](\d{1,2})\b""")
  private val namedMonthDateRegex = Regex(
    """\b(\d{1,2})\s+([A-Za-zÇĞİÖŞÜçğıöşü]{3,10})\.?\s+(\d{4})\b""",
    RegexOption.IGNORE_CASE,
  )

  fun parse(
    rawText: String,
    sourceUri: String? = null,
    today: LocalDate = LocalDate.now(),
  ): ParsedInvoiceDraft {
    val cleanedText = rawText
      .replace("\r\n", "\n")
      .replace('\r', '\n')
      .trim()

    if (cleanedText.length < 4) {
      return ParsedInvoiceDraft(
        rawText = cleanedText,
        sourceUri = sourceUri,
        serviceName = ParsedField(null, 0f),
        suggestedCategory = SubscriptionCategories.OTHER,
        amountMinor = ParsedField(null, 0f),
        currency = ParsedField("TRY", 0.30f),
        billingDate = ParsedField(today, 0.30f),
        billingCycle = ParsedField(BillingCycle.MONTHLY, 0.30f),
        overallConfidence = 0f,
        warnings = listOf("Metin net okunamadı. Bilgileri manuel olarak düzenleyebilirsin."),
      )
    }

    val lines = cleanedText
      .lines()
      .map { it.trim().replace(Regex("""\s+"""), " ") }
      .filter { it.isNotEmpty() }

    val (serviceField, category) = extractServiceName(cleanedText, lines)
    val (amountField, currencyField) = extractAmountAndCurrency(lines)
    val dateField = extractDate(lines, today)
    val cycleField = extractBillingCycle(cleanedText)

    val warnings = buildList {
      if (serviceField.isLowConfidence) add("Servis adı kesin tespit edilemedi.")
      if (amountField.isLowConfidence) add("Tutar düşük güvenle okundu; kontrol et.")
      if (dateField.isLowConfidence) add("Tarih bulunamadı veya belirsiz.")
    }

    val overall = (
      serviceField.confidence * 0.30f +
        amountField.confidence * 0.40f +
        currencyField.confidence * 0.10f +
        dateField.confidence * 0.15f +
        cycleField.confidence * 0.05f
      ).coerceIn(0f, 1f)

    return ParsedInvoiceDraft(
      rawText = cleanedText,
      sourceUri = sourceUri,
      serviceName = serviceField,
      suggestedCategory = category,
      amountMinor = amountField,
      currency = currencyField,
      billingDate = dateField,
      billingCycle = cycleField,
      overallConfidence = overall,
      warnings = warnings,
    )
  }

  /**
   * Mevcut abonelik listesinde isim benzerliği en yüksek olan aboneliği bulur.
   */
  fun findBestSubscriptionMatch(
    candidateName: String?,
    existingSubscriptions: List<SubscriptionEntity>,
    minSimilarity: Float = 0.55f,
  ): MatchedSubscription? {
    val normalizedCandidate = normalizeForMatch(candidateName)
    if (normalizedCandidate.isEmpty() || existingSubscriptions.isEmpty()) return null

    return existingSubscriptions
      .map { sub ->
        val normalizedSub = normalizeForMatch(sub.name)
        val sim = computeSimilarity(normalizedCandidate, normalizedSub)
        MatchedSubscription(subscription = sub, similarity = sim)
      }
      .filter { it.similarity >= minSimilarity }
      .maxByOrNull { it.similarity }
  }

  /**
   * Kuruş/ondalık ayraçlarını (`1.299,90`, `1,299.90`, `1299.90`, `189,99`) hatasız Long'a çevirir.
   */
  fun parseNormalizedAmountMinor(rawNumber: String): Long? {
    val cleaned = rawNumber.trim().replace(" ", "")
    if (cleaned.isEmpty()) return null

    val hasComma = cleaned.contains(',')
    val hasDot = cleaned.contains('.')

    val normalized = when {
      hasComma && hasDot -> {
        val lastComma = cleaned.lastIndexOf(',')
        val lastDot = cleaned.lastIndexOf('.')
        if (lastComma > lastDot) {
          // Türk/Avrupa formatı: 1.299,90 -> 1299.90
          cleaned.replace(".", "").replace(",", ".")
        } else {
          // ABD formatı: 1,299.90 -> 1299.90
          cleaned.replace(",", "")
        }
      }
      hasComma -> {
        val parts = cleaned.split(',')
        if (parts.size == 2 && parts[1].length in 1..2) {
          cleaned.replace(",", ".")
        } else if (parts.size >= 2 && parts.last().length == 3) {
          // Binlik ayraç: 1,299 -> 1299
          cleaned.replace(",", "")
        } else {
          cleaned.replace(",", ".")
        }
      }
      hasDot -> {
        val parts = cleaned.split('.')
        if (parts.size == 2 && parts[1].length in 1..2) {
          cleaned
        } else if (parts.size >= 2 && parts.last().length == 3) {
          // Binlik ayraç: 1.299 -> 1299
          cleaned.replace(".", "")
        } else {
          cleaned
        }
      }
      else -> cleaned
    }

    val decimal = normalized.toBigDecimalOrNull() ?: return null
    if (decimal <= BigDecimal.ZERO) return null
    if (decimal > BigDecimal("1000000")) return null // Aşırı yüksek hatalı OCR sayıları (telefon/ID) ele
    return decimal
      .multiply(BigDecimal.valueOf(100))
      .setScale(0, RoundingMode.HALF_UP)
      .toLong()
  }

  fun normalizeCurrencyCode(rawToken: String?): String? {
    val token = rawToken?.trim()?.uppercase(Locale.ROOT) ?: return null
    return when (token) {
      "₺", "TL", "TRY", "YTL" -> "TRY"
      "$", "USD", "US$" -> "USD"
      "€", "EUR" -> "EUR"
      "£", "GBP" -> "GBP"
      else -> null
    }
  }

  private fun extractServiceName(
    fullText: String,
    lines: List<String>,
  ): Pair<ParsedField<String>, String> {
    val lowerRoot = fullText.lowercase(Locale.ROOT)
    val lowerTr = fullText.lowercase(turkishLocale)
    val matchedKnown = knownServices.firstOrNull { service ->
      service.keywords.any { kw -> lowerRoot.contains(kw) || lowerTr.contains(kw) }
    }
    if (matchedKnown != null) {
      return ParsedField(matchedKnown.canonicalName, 0.94f) to matchedKnown.category
    }

    // Bilinen listede yoksa ilk anlamlı başlık satırını aday olarak seç (düşük güven)
    val fallbackCandidate = lines
      .take(6)
      .firstOrNull { line ->
        val lower = line.lowercase(turkishLocale)
        val hasLetters = line.any { it.isLetter() }
        val isMostlyDigits = line.count { it.isDigit() } > line.count { it.isLetter() }
        val isNoise = noiseServiceWords.any { lower.contains(it) }
        hasLetters && !isMostlyDigits && !isNoise && line.length in 3..42
      }
      ?.replace(Regex("""[|*#_=]+"""), "")
      ?.trim()

    return if (fallbackCandidate != null) {
      ParsedField(fallbackCandidate, 0.48f) to SubscriptionCategories.OTHER
    } else {
      ParsedField<String>(null, 0f) to SubscriptionCategories.OTHER
    }
  }

  private data class AmountCandidate(
    val minor: Long,
    val currencyCode: String?,
    val score: Float,
  )

  private fun containsAnyKeyword(text: String, keywords: List<String>): Boolean {
    val lowerRoot = text.lowercase(Locale.ROOT)
    val lowerTr = text.lowercase(turkishLocale)
    return keywords.any { kw -> lowerRoot.contains(kw) || lowerTr.contains(kw) }
  }

  private fun extractAmountAndCurrency(
    lines: List<String>,
  ): Pair<ParsedField<Long>, ParsedField<String>> {
    val candidates = mutableListOf<AmountCandidate>()

    lines.forEachIndexed { idx, line ->
      val hasTotalKw = containsAnyKeyword(line, totalKeywords)
      val hasPrevTotalKw = idx > 0 && containsAnyKeyword(lines[idx - 1], totalKeywords)
      val hasNegKw = containsAnyKeyword(line, negativeAmountKeywords)

      val baseContextBonus = when {
        hasTotalKw && !hasNegKw -> 0.32f
        hasPrevTotalKw && !hasNegKw -> 0.22f
        hasNegKw -> -0.35f
        else -> 0f
      }

      // 1) Para birimi önde: ₺189,99 | $20.00
      currencyBeforeAmountRegex.findAll(line).forEach { match ->
        val code = normalizeCurrencyCode(match.groupValues[1])
        val minor = parseNormalizedAmountMinor(match.groupValues[2])
        if (minor != null) {
          candidates += AmountCandidate(
            minor = minor,
            currencyCode = code,
            score = (0.62f + baseContextBonus).coerceIn(0.1f, 0.98f),
          )
        }
      }

      // 2) Para birimi sonda: 1.299,90 TL | 20.00 USD
      amountBeforeCurrencyRegex.findAll(line).forEach { match ->
        val minor = parseNormalizedAmountMinor(match.groupValues[1])
        val code = normalizeCurrencyCode(match.groupValues[2])
        if (minor != null) {
          candidates += AmountCandidate(
            minor = minor,
            currencyCode = code,
            score = (0.64f + baseContextBonus).coerceIn(0.1f, 0.98f),
          )
        }
      }

      // 3) Sadece ondalıklı tutar (yalnızca toplam satırı veya başka aday yoksa kullanılır)
      if (hasTotalKw || hasPrevTotalKw) {
        plainAmountRegex.findAll(line).forEach { match ->
          val minor = parseNormalizedAmountMinor(match.groupValues[1])
          if (minor != null) {
            candidates += AmountCandidate(
              minor = minor,
              currencyCode = null,
              score = (0.52f + baseContextBonus).coerceIn(0.1f, 0.85f),
            )
          }
        }
      }
    }

    if (candidates.isEmpty()) {
      // Son çare: herhangi bir ondalıklı sayıyı düşük güvenle öner
      lines.forEach { line ->
        if (!containsAnyKeyword(line, negativeAmountKeywords)) {
          plainAmountRegex.findAll(line).forEach { match ->
            val minor = parseNormalizedAmountMinor(match.groupValues[1])
            if (minor != null) {
              candidates += AmountCandidate(minor = minor, currencyCode = null, score = 0.42f)
            }
          }
        }
      }
    }

    val best = candidates.maxWithOrNull(
      compareBy<AmountCandidate> { it.score }
        .thenBy { it.currencyCode != null }
        .thenBy { it.minor }
    )

    if (best == null) {
      return ParsedField<Long>(null, 0f) to ParsedField("TRY", 0.30f)
    }

    val currencyCode = best.currencyCode
      ?: candidates.firstOrNull { it.currencyCode != null }?.currencyCode
      ?: "TRY"
    val currencyConfidence = if (best.currencyCode != null) {
      (best.score + 0.05f).coerceAtMost(0.98f)
    } else {
      0.40f
    }

    return ParsedField(best.minor, best.score) to ParsedField(currencyCode, currencyConfidence)
  }

  private data class DateCandidate(
    val date: LocalDate,
    val score: Float,
  )

  private fun extractDate(
    lines: List<String>,
    today: LocalDate,
  ): ParsedField<LocalDate> {
    val candidates = mutableListOf<DateCandidate>()

    lines.forEach { line ->
      val hasDateKeyword = containsAnyKeyword(line, dateKeywords)
      val kwBonus = if (hasDateKeyword) 0.25f else 0f

      // dd.MM.yyyy / dd/MM/yyyy / dd-MM-yyyy
      dmyDateRegex.findAll(line).forEach { match ->
        val day = match.groupValues[1].toIntOrNull()
        val month = match.groupValues[2].toIntOrNull()
        val year = match.groupValues[3].toIntOrNull()
        safeLocalDate(year, month, day)?.let { date ->
          if (isReasonableInvoiceDate(date, today)) {
            candidates += DateCandidate(date, (0.65f + kwBonus).coerceAtMost(0.96f))
          }
        }
      }

      // yyyy-MM-dd / yyyy/MM/dd
      ymdDateRegex.findAll(line).forEach { match ->
        val year = match.groupValues[1].toIntOrNull()
        val month = match.groupValues[2].toIntOrNull()
        val day = match.groupValues[3].toIntOrNull()
        safeLocalDate(year, month, day)?.let { date ->
          if (isReasonableInvoiceDate(date, today)) {
            candidates += DateCandidate(date, (0.67f + kwBonus).coerceAtMost(0.96f))
          }
        }
      }

      // 15 Mart 2026
      namedMonthDateRegex.findAll(line).forEach { match ->
        val day = match.groupValues[1].toIntOrNull()
        val rawMonth = match.groupValues[2]
        val month = turkishMonths[rawMonth.lowercase(turkishLocale)]
          ?: turkishMonths[rawMonth.lowercase(Locale.ROOT)]
        val year = match.groupValues[3].toIntOrNull()
        safeLocalDate(year, month, day)?.let { date ->
          if (isReasonableInvoiceDate(date, today)) {
            candidates += DateCandidate(date, (0.68f + kwBonus).coerceAtMost(0.96f))
          }
        }
      }
    }

    val best = candidates.maxWithOrNull(
      compareBy<DateCandidate> { it.score }.thenBy { it.date }
    )
    return if (best != null) {
      ParsedField(best.date, best.score)
    } else {
      ParsedField(today, 0.35f)
    }
  }

  private fun extractBillingCycle(fullText: String): ParsedField<BillingCycle> {
    val yearlyHit = containsAnyKeyword(fullText, yearlyKeywords)
    val monthlyHit = containsAnyKeyword(fullText, monthlyKeywords)
    return when {
      yearlyHit && !monthlyHit -> ParsedField(BillingCycle.YEARLY, 0.88f)
      monthlyHit && !yearlyHit -> ParsedField(BillingCycle.MONTHLY, 0.88f)
      yearlyHit && monthlyHit -> ParsedField(BillingCycle.MONTHLY, 0.55f)
      else -> ParsedField(BillingCycle.MONTHLY, 0.45f)
    }
  }

  private fun safeLocalDate(year: Int?, month: Int?, day: Int?): LocalDate? {
    if (year == null || month == null || day == null) return null
    return try {
      LocalDate.of(year, month, day)
    } catch (_: DateTimeException) {
      null
    }
  }

  private fun isReasonableInvoiceDate(date: LocalDate, today: LocalDate): Boolean {
    return date.year in 2018..(today.year + 2)
  }

  private fun normalizeForMatch(input: String?): String {
    if (input.isNullOrBlank()) return ""
    return input
      .lowercase(turkishLocale)
      .replace('ı', 'i')
      .replace('ğ', 'g')
      .replace('ü', 'u')
      .replace('ş', 's')
      .replace('ö', 'o')
      .replace('ç', 'c')
      .replace(Regex("""[^a-z0-9\s]"""), " ")
      .replace(Regex("""\s+"""), " ")
      .trim()
  }

  private fun computeSimilarity(a: String, b: String): Float {
    if (a.isEmpty() || b.isEmpty()) return 0f
    if (a == b) return 1f
    if (a.contains(b) || b.contains(a)) {
      val ratio = min(a.length, b.length).toFloat() / max(a.length, b.length).toFloat()
      return (0.75f + 0.25f * ratio).coerceAtMost(0.97f)
    }
    val distance = levenshtein(a, b)
    val maxLen = max(a.length, b.length)
    return (1f - distance.toFloat() / maxLen.toFloat()).coerceIn(0f, 1f)
  }

  private fun levenshtein(a: String, b: String): Int {
    val dp = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
      var prev = dp[0]
      dp[0] = i
      for (j in 1..b.length) {
        val temp = dp[j]
        val cost = if (a[i - 1] == b[j - 1]) 0 else 1
        dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
        prev = temp
      }
    }
    return dp[b.length]
  }
}
