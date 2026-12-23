import {
  BillingCycle,
  CurrencyCode,
  MatchedSubscription,
  ParsedField,
  ParsedInvoiceDraft,
  Subscription,
  SubscriptionCategories,
} from '../types.ts';
import { formatIsoDate, getTodayIso, isValidDate } from './billingCalculator.ts';
import { parseAmountInputToMinor } from './currencyFormatter.ts';

const LOW_CONFIDENCE_THRESHOLD = 0.7;

function makeField<T>(value: T | null, confidence: number): ParsedField<T> {
  return {
    value,
    confidence,
    isLowConfidence: value === null || confidence < LOW_CONFIDENCE_THRESHOLD,
  };
}

interface KnownService {
  canonicalName: string;
  category: string;
  keywords: string[];
}

const KNOWN_SERVICES: KnownService[] = [
  { canonicalName: 'Netflix', category: SubscriptionCategories.STREAMING, keywords: ['netflix'] },
  { canonicalName: 'Spotify', category: SubscriptionCategories.MUSIC, keywords: ['spotify'] },
  {
    canonicalName: 'YouTube Premium',
    category: SubscriptionCategories.STREAMING,
    keywords: ['youtube premium', 'youtube music', 'google *youtube', 'youtube'],
  },
  {
    canonicalName: 'iCloud+',
    category: SubscriptionCategories.CLOUD,
    keywords: ['icloud+', 'icloud', 'apple.com/bill', 'apple com bill'],
  },
  {
    canonicalName: 'Google One',
    category: SubscriptionCategories.CLOUD,
    keywords: ['google one', 'google *google one', 'google storage'],
  },
  { canonicalName: 'ChatGPT Plus', category: SubscriptionCategories.AI, keywords: ['chatgpt', 'openai'] },
  { canonicalName: 'Claude Pro', category: SubscriptionCategories.AI, keywords: ['claude', 'anthropic'] },
  {
    canonicalName: 'Amazon Prime',
    category: SubscriptionCategories.SHOPPING,
    keywords: ['amazon prime', 'amzn prime', 'prime video'],
  },
  {
    canonicalName: 'Disney+',
    category: SubscriptionCategories.STREAMING,
    keywords: ['disney+', 'disney plus', 'disneyplus'],
  },
  { canonicalName: 'BluTV', category: SubscriptionCategories.STREAMING, keywords: ['blutv', 'blu tv'] },
  { canonicalName: 'Exxen', category: SubscriptionCategories.STREAMING, keywords: ['exxen'] },
  { canonicalName: 'Gain', category: SubscriptionCategories.STREAMING, keywords: ['gain medya', 'gain.tv'] },
  { canonicalName: 'Tabii', category: SubscriptionCategories.STREAMING, keywords: ['tabii'] },
  {
    canonicalName: 'Xbox Game Pass',
    category: SubscriptionCategories.GAMING,
    keywords: ['game pass', 'xbox', 'microsoft *xbox'],
  },
  {
    canonicalName: 'PlayStation Plus',
    category: SubscriptionCategories.GAMING,
    keywords: ['playstation', 'ps plus', 'psn'],
  },
  { canonicalName: 'Steam', category: SubscriptionCategories.GAMING, keywords: ['steam'] },
  {
    canonicalName: 'Microsoft 365',
    category: SubscriptionCategories.PRODUCTIVITY,
    keywords: ['microsoft 365', 'office 365'],
  },
  {
    canonicalName: 'Adobe Creative Cloud',
    category: SubscriptionCategories.PRODUCTIVITY,
    keywords: ['adobe', 'creative cloud'],
  },
  { canonicalName: 'Dropbox', category: SubscriptionCategories.CLOUD, keywords: ['dropbox'] },
  { canonicalName: 'Notion', category: SubscriptionCategories.PRODUCTIVITY, keywords: ['notion'] },
  { canonicalName: 'Canva', category: SubscriptionCategories.PRODUCTIVITY, keywords: ['canva'] },
  { canonicalName: 'Figma', category: SubscriptionCategories.PRODUCTIVITY, keywords: ['figma'] },
  { canonicalName: 'Duolingo', category: SubscriptionCategories.PRODUCTIVITY, keywords: ['duolingo'] },
  {
    canonicalName: 'Hepsiburada Premium',
    category: SubscriptionCategories.SHOPPING,
    keywords: ['hepsiburada', 'hepsipay'],
  },
  { canonicalName: 'Trendyol Plus', category: SubscriptionCategories.SHOPPING, keywords: ['trendyol'] },
  { canonicalName: 'TV+', category: SubscriptionCategories.STREAMING, keywords: ['turkcell tv', 'tv+'] },
];

const TOTAL_KEYWORDS = [
  'genel toplam', 'ödenecek tutar', 'odenecek tutar', 'ödenen tutar', 'odenen tutar',
  'toplam tutar', 'fatura tutarı', 'fatura tutari', 'toplam', 'tahsilat', 'tahsil edilen',
  'amount due', 'amount paid', 'grand total', 'total paid', 'total', 'tutar', 'paid',
];

const NEGATIVE_AMOUNT_KEYWORDS = [
  'kdv', 'vergi', 'tax', 'vat', 'indirim', 'discount', 'ara toplam', 'subtotal',
  'iskonto', 'taksit', 'bakiye', 'limit', 'fatura no', 'müşteri no', 'musteri no',
  'sipariş no', 'siparis no', 'iban', 'kart no', 'card',
];

const DATE_KEYWORDS = [
  'fatura tarihi', 'ödeme tarihi', 'odeme tarihi', 'işlem tarihi', 'islem tarihi',
  'düzenleme tarihi', 'duzenleme tarihi', 'son ödeme', 'billing date', 'invoice date',
  'payment date', 'paid on', 'date', 'tarih',
];

const YEARLY_KEYWORDS = [
  'yıllık', 'yillik', 'senelik', 'annual', 'yearly', '12 ay', '12 months', '1 yıl', '1 year',
  '/yıl', '/yil', '/year', 'yıllık plan', 'annual plan',
];

const MONTHLY_KEYWORDS = [
  'aylık', 'aylik', 'monthly', 'her ay', '1 ay', '1 month', '/ay', '/month', 'aylık plan',
  'monthly plan',
];

const NOISE_SERVICE_WORDS = [
  'fatura', 'dekont', 'makbuz', 'ödeme', 'odeme', 'işlem', 'islem', 'tarih', 'toplam',
  'tutar', 'kdv', 'vergi', 'bankası', 'bankasi', 'bank', 'invoice', 'receipt', 'total',
  'amount', 'date', 'sayın', 'sayin', 'müşteri', 'musteri', 'vkn', 'tckn', 'iban',
  'teşekkür', 'tesekkur', 'thank you', 'mersis', 'adres', 'tel:', 'fax:', 'e-arşiv',
  'e-arsiv', 'e-fatura',
];

const TURKISH_MONTHS: Record<string, number> = {
  ocak: 1, oca: 1, jan: 1, january: 1,
  şubat: 2, subat: 2, şub: 2, sub: 2, feb: 2, february: 2,
  mart: 3, mar: 3, march: 3,
  nisan: 4, nis: 4, apr: 4, april: 4,
  mayıs: 5, mayis: 5, may: 5,
  haziran: 6, haz: 6, jun: 6, june: 6,
  temmuz: 7, tem: 7, jul: 7, july: 7,
  ağustos: 8, agustos: 8, ağu: 8, agu: 8, aug: 8, august: 8,
  eylül: 9, eylul: 9, eyl: 9, sep: 9, september: 9,
  ekim: 10, eki: 10, oct: 10, october: 10,
  kasım: 11, kasim: 11, kas: 11, nov: 11, november: 11,
  aralık: 12, aralik: 12, ara: 12, dec: 12, december: 12,
};

function containsAnyKeyword(text: string, keywords: string[]): boolean {
  const lowerRoot = text.toLowerCase();
  const lowerTr = text.toLocaleLowerCase('tr-TR');
  return keywords.some((kw) => lowerRoot.includes(kw) || lowerTr.includes(kw));
}

export function normalizeCurrencyCode(rawToken: string | null | undefined): CurrencyCode | null {
  if (!rawToken) return null;
  const token = rawToken.trim().toUpperCase();
  if (token === '₺' || token === 'TL' || token === 'TRY' || token === 'YTL') return 'TRY';
  if (token === '$' || token === 'USD' || token === 'US$') return 'USD';
  if (token === '€' || token === 'EUR') return 'EUR';
  if (token === '£' || token === 'GBP') return 'GBP';
  return null;
}

export function parseInvoiceText(
  rawText: string,
  sourceLabel?: string,
  todayIso: string = getTodayIso()
): ParsedInvoiceDraft {
  const cleanedText = rawText.replace(/\r\n/g, '\n').replace(/\r/g, '\n').trim();
  if (cleanedText.length < 4) {
    return {
      rawText: cleanedText,
      sourceLabel,
      serviceName: makeField<string>(null, 0),
      suggestedCategory: SubscriptionCategories.OTHER,
      amountMinor: makeField<number>(null, 0),
      currency: makeField<CurrencyCode>('TRY', 0.3),
      billingDate: makeField<string>(todayIso, 0.3),
      billingCycle: makeField<BillingCycle>(BillingCycle.MONTHLY, 0.3),
      overallConfidence: 0,
      warnings: ['Metin net okunamadı. Bilgileri manuel olarak düzenleyebilirsin.'],
      isBlankOcr: true,
    };
  }

  const lines = cleanedText
    .split('\n')
    .map((l) => l.trim().replace(/\s+/g, ' '))
    .filter(Boolean);

  const { field: serviceName, category } = extractServiceName(cleanedText, lines);
  const { amountField, currencyField } = extractAmountAndCurrency(lines);
  const billingDate = extractDate(lines, todayIso);
  const billingCycle = extractBillingCycle(cleanedText);

  const warnings: string[] = [];
  if (serviceName.isLowConfidence) warnings.push('Servis adı kesin tespit edilemedi.');
  if (amountField.isLowConfidence) warnings.push('Tutar düşük güvenle okundu; kontrol et.');
  if (billingDate.isLowConfidence) warnings.push('Tarih bulunamadı veya belirsiz.');

  const overallConfidence = Math.min(
    1,
    Math.max(
      0,
      serviceName.confidence * 0.3 +
        amountField.confidence * 0.4 +
        currencyField.confidence * 0.1 +
        billingDate.confidence * 0.15 +
        billingCycle.confidence * 0.05
    )
  );

  return {
    rawText: cleanedText,
    sourceLabel,
    serviceName,
    suggestedCategory: category,
    amountMinor: amountField,
    currency: currencyField,
    billingDate,
    billingCycle,
    overallConfidence,
    warnings,
    isBlankOcr: false,
  };
}

function extractServiceName(
  fullText: string,
  lines: string[]
): { field: ParsedField<string>; category: string } {
  const lowerRoot = fullText.toLowerCase();
  const lowerTr = fullText.toLocaleLowerCase('tr-TR');
  const matchedKnown = KNOWN_SERVICES.find((s) =>
    s.keywords.some((kw) => lowerRoot.includes(kw) || lowerTr.includes(kw))
  );
  if (matchedKnown) {
    return {
      field: makeField(matchedKnown.canonicalName, 0.94),
      category: matchedKnown.category,
    };
  }

  const fallback = lines.slice(0, 6).find((line) => {
    const lower = line.toLocaleLowerCase('tr-TR');
    const letters = (line.match(/[A-Za-zÇĞİÖŞÜçğıöşü]/g) ?? []).length;
    const digits = (line.match(/\d/g) ?? []).length;
    const isNoise = NOISE_SERVICE_WORDS.some((w) => lower.includes(w));
    return letters > 0 && digits <= letters && !isNoise && line.length >= 3 && line.length <= 42;
  });

  if (fallback) {
    const cleaned = fallback.replace(/[|*#_=]+/g, '').trim();
    return { field: makeField(cleaned, 0.48), category: SubscriptionCategories.OTHER };
  }

  return { field: makeField<string>(null, 0), category: SubscriptionCategories.OTHER };
}

function extractAmountAndCurrency(lines: string[]): {
  amountField: ParsedField<number>;
  currencyField: ParsedField<CurrencyCode>;
} {
  interface Candidate {
    minor: number;
    currency: CurrencyCode | null;
    score: number;
  }
  const candidates: Candidate[] = [];

  const beforeRegex = /(₺|€|\$|£|TRY|TL|USD|EUR|GBP)\s*([0-9]{1,3}(?:[.,][0-9]{3})*(?:[.,][0-9]{1,2})|[0-9]+(?:[.,][0-9]{1,2})?)/gi;
  const afterRegex = /([0-9]{1,3}(?:[.,][0-9]{3})*(?:[.,][0-9]{1,2})|[0-9]+(?:[.,][0-9]{1,2}))\s*(₺|€|\$|£|TRY|TL|USD|EUR|GBP)\b/gi;
  const plainRegex = /(?<![\d/.-])([0-9]{1,3}(?:[.,][0-9]{3})+[.,][0-9]{2}|[0-9]+[.,][0-9]{2})(?![\d/.-])/g;

  lines.forEach((line, idx) => {
    const hasTotalKw = containsAnyKeyword(line, TOTAL_KEYWORDS);
    const hasPrevTotalKw = idx > 0 && containsAnyKeyword(lines[idx - 1], TOTAL_KEYWORDS);
    const hasNegKw = containsAnyKeyword(line, NEGATIVE_AMOUNT_KEYWORDS);

    const bonus = hasTotalKw && !hasNegKw ? 0.32 : hasPrevTotalKw && !hasNegKw ? 0.22 : hasNegKw ? -0.35 : 0;

    for (const m of line.matchAll(beforeRegex)) {
      const code = normalizeCurrencyCode(m[1]);
      const minor = parseAmountInputToMinor(m[2]);
      if (minor !== null) {
        candidates.push({ minor, currency: code, score: Math.min(0.98, Math.max(0.1, 0.62 + bonus)) });
      }
    }
    for (const m of line.matchAll(afterRegex)) {
      const minor = parseAmountInputToMinor(m[1]);
      const code = normalizeCurrencyCode(m[2]);
      if (minor !== null) {
        candidates.push({ minor, currency: code, score: Math.min(0.98, Math.max(0.1, 0.64 + bonus)) });
      }
    }
    if (hasTotalKw || hasPrevTotalKw) {
      for (const m of line.matchAll(plainRegex)) {
        const minor = parseAmountInputToMinor(m[1]);
        if (minor !== null) {
          candidates.push({ minor, currency: null, score: Math.min(0.85, Math.max(0.1, 0.52 + bonus)) });
        }
      }
    }
  });

  if (candidates.length === 0) {
    for (const line of lines) {
      if (!containsAnyKeyword(line, NEGATIVE_AMOUNT_KEYWORDS)) {
        for (const m of line.matchAll(plainRegex)) {
          const minor = parseAmountInputToMinor(m[1]);
          if (minor !== null) {
            candidates.push({ minor, currency: null, score: 0.42 });
          }
        }
      }
    }
  }

  if (candidates.length === 0) {
    return {
      amountField: makeField<number>(null, 0),
      currencyField: makeField<CurrencyCode>('TRY', 0.3),
    };
  }

  candidates.sort((a, b) => {
    if (b.score !== a.score) return b.score - a.score;
    if ((b.currency !== null ? 1 : 0) !== (a.currency !== null ? 1 : 0)) {
      return (b.currency !== null ? 1 : 0) - (a.currency !== null ? 1 : 0);
    }
    return b.minor - a.minor;
  });

  const best = candidates[0];
  const currency = best.currency ?? candidates.find((c) => c.currency !== null)?.currency ?? 'TRY';
  const currencyConfidence = best.currency ? Math.min(0.98, best.score + 0.05) : 0.4;

  return {
    amountField: makeField(best.minor, best.score),
    currencyField: makeField(currency, currencyConfidence),
  };
}

function extractDate(lines: string[], todayIso: string): ParsedField<string> {
  const currentYear = Number(todayIso.slice(0, 4));
  const candidates: Array<{ date: string; score: number }> = [];

  const dmyRegex = /\b(\d{1,2})[./-](\d{1,2})[./-](\d{4})\b/g;
  const ymdRegex = /\b(\d{4})[./-](\d{1,2})[./-](\d{1,2})\b/g;
  const namedRegex = /\b(\d{1,2})\s+([A-Za-zÇĞİÖŞÜçğıöşü]{3,10})\.?\s+(\d{4})\b/gi;

  for (const line of lines) {
    const bonus = containsAnyKeyword(line, DATE_KEYWORDS) ? 0.25 : 0;

    for (const m of line.matchAll(dmyRegex)) {
      const day = Number(m[1]);
      const month = Number(m[2]);
      const year = Number(m[3]);
      if (year >= 2018 && year <= currentYear + 2 && isValidDate(year, month, day)) {
        candidates.push({ date: formatIsoDate(year, month, day), score: Math.min(0.96, 0.65 + bonus) });
      }
    }
    for (const m of line.matchAll(ymdRegex)) {
      const year = Number(m[1]);
      const month = Number(m[2]);
      const day = Number(m[3]);
      if (year >= 2018 && year <= currentYear + 2 && isValidDate(year, month, day)) {
        candidates.push({ date: formatIsoDate(year, month, day), score: Math.min(0.96, 0.67 + bonus) });
      }
    }
    for (const m of line.matchAll(namedRegex)) {
      const day = Number(m[1]);
      const rawMonth = m[2];
      const month =
        TURKISH_MONTHS[rawMonth.toLocaleLowerCase('tr-TR')] ??
        TURKISH_MONTHS[rawMonth.toLowerCase()];
      const year = Number(m[3]);
      if (month && year >= 2018 && year <= currentYear + 2 && isValidDate(year, month, day)) {
        candidates.push({ date: formatIsoDate(year, month, day), score: Math.min(0.96, 0.68 + bonus) });
      }
    }
  }

  if (candidates.length === 0) {
    return makeField(todayIso, 0.35);
  }
  candidates.sort((a, b) => (b.score !== a.score ? b.score - a.score : b.date.localeCompare(a.date)));
  return makeField(candidates[0].date, candidates[0].score);
}

function extractBillingCycle(fullText: string): ParsedField<BillingCycle> {
  const yearlyHit = containsAnyKeyword(fullText, YEARLY_KEYWORDS);
  const monthlyHit = containsAnyKeyword(fullText, MONTHLY_KEYWORDS);
  if (yearlyHit && !monthlyHit) return makeField(BillingCycle.YEARLY, 0.88);
  if (monthlyHit && !yearlyHit) return makeField(BillingCycle.MONTHLY, 0.88);
  if (yearlyHit && monthlyHit) return makeField(BillingCycle.MONTHLY, 0.55);
  return makeField(BillingCycle.MONTHLY, 0.45);
}

function normalizeForMatch(input: string | null | undefined): string {
  if (!input) return '';
  return input
    .toLocaleLowerCase('tr-TR')
    .replace(/ı/g, 'i')
    .replace(/ğ/g, 'g')
    .replace(/ü/g, 'u')
    .replace(/ş/g, 's')
    .replace(/ö/g, 'o')
    .replace(/ç/g, 'c')
    .replace(/[^a-z0-9\s]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function levenshtein(a: string, b: string): number {
  const dp = Array.from({ length: b.length + 1 }, (_, i) => i);
  for (let i = 1; i <= a.length; i += 1) {
    let prev = dp[0];
    dp[0] = i;
    for (let j = 1; j <= b.length; j += 1) {
      const temp = dp[j];
      const cost = a[i - 1] === b[j - 1] ? 0 : 1;
      dp[j] = Math.min(dp[j] + 1, dp[j - 1] + 1, prev + cost);
      prev = temp;
    }
  }
  return dp[b.length];
}

function computeSimilarity(a: string, b: string): number {
  if (!a || !b) return 0;
  if (a === b) return 1;
  if (a.includes(b) || b.includes(a)) {
    const ratio = Math.min(a.length, b.length) / Math.max(a.length, b.length);
    return Math.min(0.97, 0.75 + 0.25 * ratio);
  }
  const dist = levenshtein(a, b);
  return Math.max(0, 1 - dist / Math.max(a.length, b.length));
}

export function findBestSubscriptionMatch(
  candidateName: string | null | undefined,
  existingSubscriptions: Subscription[],
  minSimilarity = 0.55
): MatchedSubscription | null {
  const normCandidate = normalizeForMatch(candidateName);
  if (!normCandidate || existingSubscriptions.length === 0) return null;

  let best: MatchedSubscription | null = null;
  for (const sub of existingSubscriptions) {
    const similarity = computeSimilarity(normCandidate, normalizeForMatch(sub.name));
    if (similarity >= minSimilarity && (!best || similarity > best.similarity)) {
      best = { subscription: sub, similarity };
    }
  }
  return best;
}
