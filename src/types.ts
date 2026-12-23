export enum BillingCycle {
  MONTHLY = 'MONTHLY',
  YEARLY = 'YEARLY',
}

export const BILLING_CYCLE_LABELS: Record<BillingCycle, { label: string; shortLabel: string }> = {
  [BillingCycle.MONTHLY]: { label: 'Aylık', shortLabel: '/ay' },
  [BillingCycle.YEARLY]: { label: 'Yıllık', shortLabel: '/yıl' },
};

export enum SubscriptionStatus {
  ACTIVE = 'ACTIVE',
  PAUSED = 'PAUSED',
  CANCELED = 'CANCELED',
}

export const STATUS_LABELS: Record<SubscriptionStatus, string> = {
  [SubscriptionStatus.ACTIVE]: 'Aktif',
  [SubscriptionStatus.PAUSED]: 'Donduruldu',
  [SubscriptionStatus.CANCELED]: 'İptal Edildi',
};

export enum SubscriptionSourceType {
  MANUAL = 'MANUAL',
  INVOICE_OCR = 'INVOICE_OCR',
}

export type CurrencyCode = 'TRY' | 'USD' | 'EUR' | 'GBP';

export interface SupportedCurrencyInfo {
  code: CurrencyCode;
  symbol: string;
  displayName: string;
}

export const SUPPORTED_CURRENCIES: SupportedCurrencyInfo[] = [
  { code: 'TRY', symbol: '₺', displayName: 'Türk Lirası' },
  { code: 'USD', symbol: '$', displayName: 'ABD Doları' },
  { code: 'EUR', symbol: '€', displayName: 'Euro' },
  { code: 'GBP', symbol: '£', displayName: 'İngiliz Sterlini' },
];

export function getCurrencyInfo(code: string): SupportedCurrencyInfo {
  const upper = code.toUpperCase();
  return SUPPORTED_CURRENCIES.find((c) => c.code === upper) ?? SUPPORTED_CURRENCIES[0];
}

export const SubscriptionCategories = {
  STREAMING: 'Yayın & Dizi',
  MUSIC: 'Müzik',
  CLOUD: 'Bulut & Depolama',
  AI: 'Yapay Zekâ',
  GAMING: 'Oyun',
  FITNESS: 'Spor & Sağlık',
  PRODUCTIVITY: 'Üretkenlik',
  SHOPPING: 'Alışveriş',
  NEWS: 'Haber & Okuma',
  OTHER: 'Diğer',
} as const;

export const ALL_CATEGORIES: string[] = [
  SubscriptionCategories.STREAMING,
  SubscriptionCategories.MUSIC,
  SubscriptionCategories.CLOUD,
  SubscriptionCategories.AI,
  SubscriptionCategories.GAMING,
  SubscriptionCategories.FITNESS,
  SubscriptionCategories.PRODUCTIVITY,
  SubscriptionCategories.SHOPPING,
  SubscriptionCategories.NEWS,
  SubscriptionCategories.OTHER,
];

export interface Subscription {
  id: string;
  name: string;
  category: string;
  /** Minor currency unit (kuruş/cent). e.g., 189,99 TL -> 18999 */
  amount: number;
  currency: CurrencyCode;
  billingCycle: BillingCycle;
  /** ISO date YYYY-MM-DD */
  startDate: string;
  /** ISO date YYYY-MM-DD */
  nextBillingDate: string;
  /** 1..31 original billing day for month-end restoration */
  anchorDay: number;
  status: SubscriptionStatus;
  sourceType: SubscriptionSourceType;
  note: string | null;
  reminderDaysBefore: number | null;
  isFlaggedForSavings: boolean;
  updatedAtEpochMillis: number;
}

export interface PriceHistoryEntry {
  id: string;
  subscriptionId: string;
  oldAmount: number;
  newAmount: number;
  currency: CurrencyCode;
  changedAt: string;
  changedAtEpochMillis: number;
}

export interface InvoiceScanRecord {
  id: string;
  linkedSubscriptionId: string | null;
  rawText: string;
  parsedServiceName: string | null;
  parsedAmountMinor: number | null;
  parsedCurrency: CurrencyCode | null;
  parsedBillingDate: string | null;
  overallConfidence: number;
  appliedAction: 'CREATED_NEW' | 'UPDATED_EXISTING';
  scannedAt: string;
  scannedAtEpochMillis: number;
}

export interface ReminderSettings {
  enabled: boolean;
  daysBefore: number;
  primaryCurrency: CurrencyCode;
  lastCheckEpochMillis: number;
}

export interface SubscriptionTemplate {
  id: string;
  name: string;
  category: string;
  suggestedAmountMinor: number;
  currency: CurrencyCode;
  billingCycle: BillingCycle;
  accentColor: string;
}

export interface CurrencyLoad {
  currency: CurrencyCode;
  monthlyTotalMinor: number;
  yearlyTotalMinor: number;
  activeCount: number;
}

export interface PriceDelta {
  diffMinor: number;
  percentChange: number | null;
  isIncrease: boolean;
  isDecrease: boolean;
}

export interface ParsedField<T> {
  value: T | null;
  confidence: number;
  isLowConfidence: boolean;
}

export interface MatchedSubscription {
  subscription: Subscription;
  similarity: number;
}

export interface ParsedInvoiceDraft {
  rawText: string;
  sourceLabel?: string;
  serviceName: ParsedField<string>;
  suggestedCategory: string;
  amountMinor: ParsedField<number>;
  currency: ParsedField<CurrencyCode>;
  billingDate: ParsedField<string>;
  billingCycle: ParsedField<BillingCycle>;
  overallConfidence: number;
  warnings: string[];
  isBlankOcr: boolean;
}

export interface AppBackupPayload {
  version: 1;
  exportedAt: string;
  subscriptions: Subscription[];
  priceHistory: PriceHistoryEntry[];
  invoiceScans: InvoiceScanRecord[];
  reminderSettings: ReminderSettings;
}

export type AppTab = 'dashboard' | 'list' | 'scan' | 'savings';
