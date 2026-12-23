import {
  AppBackupPayload,
  BillingCycle,
  CurrencyCode,
  InvoiceScanRecord,
  PriceHistoryEntry,
  ReminderSettings,
  Subscription,
  SubscriptionSourceType,
  SubscriptionStatus,
} from '../types.ts';
import {
  advanceOneCycle,
  computeNextBillingDate,
  getTodayIso,
  parseIsoDate,
  rollForwardIfOverdue,
} from '../domain/billingCalculator.ts';

const KEYS = {
  subscriptions: 'ad_subscriptions_v1',
  priceHistory: 'ad_price_history_v1',
  invoiceScans: 'ad_invoice_scans_v1',
  reminderSettings: 'ad_reminder_settings_v1',
} as const;

export const DEFAULT_REMINDER_SETTINGS: ReminderSettings = {
  enabled: true,
  daysBefore: 2,
  primaryCurrency: 'TRY',
  lastCheckEpochMillis: 0,
};

function makeId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

function readJson<T>(key: string, fallback: T): T {
  try {
    const raw = window.localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

function writeJson<T>(key: string, value: T): void {
  try {
    window.localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // Storage quota full or unavailable (e.g. private mode)
  }
}

export function loadAllData(): {
  subscriptions: Subscription[];
  priceHistory: PriceHistoryEntry[];
  invoiceScans: InvoiceScanRecord[];
  reminderSettings: ReminderSettings;
} {
  const todayIso = getTodayIso();
  const rawSubs = readJson<Subscription[]>(KEYS.subscriptions, []);
  let rolledAny = false;

  const subscriptions = rawSubs.map((sub) => {
    if (sub.status === SubscriptionStatus.ACTIVE && sub.nextBillingDate < todayIso) {
      const nextBillingDate = rollForwardIfOverdue(
        sub.nextBillingDate,
        sub.anchorDay,
        sub.billingCycle,
        todayIso
      );
      if (nextBillingDate !== sub.nextBillingDate) {
        rolledAny = true;
        return { ...sub, nextBillingDate };
      }
    }
    return sub;
  });

  if (rolledAny) {
    writeJson(KEYS.subscriptions, subscriptions);
  }

  return {
    subscriptions: subscriptions.sort(
      (a, b) => a.nextBillingDate.localeCompare(b.nextBillingDate) || a.name.localeCompare(b.name, 'tr')
    ),
    priceHistory: readJson<PriceHistoryEntry[]>(KEYS.priceHistory, []).sort(
      (a, b) => b.changedAtEpochMillis - a.changedAtEpochMillis
    ),
    invoiceScans: readJson<InvoiceScanRecord[]>(KEYS.invoiceScans, []).sort(
      (a, b) => b.scannedAtEpochMillis - a.scannedAtEpochMillis
    ),
    reminderSettings: {
      ...DEFAULT_REMINDER_SETTINGS,
      ...readJson<Partial<ReminderSettings>>(KEYS.reminderSettings, {}),
    },
  };
}

export function saveSubscriptions(list: Subscription[]): void {
  writeJson(KEYS.subscriptions, list);
}

export function savePriceHistory(list: PriceHistoryEntry[]): void {
  writeJson(KEYS.priceHistory, list);
}

export function saveInvoiceScans(list: InvoiceScanRecord[]): void {
  writeJson(KEYS.invoiceScans, list);
}

export function saveReminderSettings(settings: ReminderSettings): void {
  writeJson(KEYS.reminderSettings, settings);
}

export interface AddSubscriptionInput {
  name: string;
  category: string;
  amount: number;
  currency: CurrencyCode;
  billingCycle: BillingCycle;
  startDate: string;
  status?: SubscriptionStatus;
  note?: string | null;
  reminderDaysBefore?: number | null;
  isFlaggedForSavings?: boolean;
  sourceType?: SubscriptionSourceType;
}

export function createSubscriptionEntity(input: AddSubscriptionInput): Subscription {
  const { day } = parseIsoDate(input.startDate);
  const nextBillingDate = computeNextBillingDate(input.startDate, input.billingCycle);
  return {
    id: makeId(),
    name: input.name.trim(),
    category: input.category,
    amount: input.amount,
    currency: input.currency,
    billingCycle: input.billingCycle,
    startDate: input.startDate,
    nextBillingDate,
    anchorDay: day,
    status: input.status ?? SubscriptionStatus.ACTIVE,
    sourceType: input.sourceType ?? SubscriptionSourceType.MANUAL,
    note: input.note?.trim() ? input.note.trim() : null,
    reminderDaysBefore: input.reminderDaysBefore ?? null,
    isFlaggedForSavings: input.isFlaggedForSavings ?? false,
    updatedAtEpochMillis: Date.now(),
  };
}

export function computeUpdatedSubscriptionWithHistory(
  existing: Subscription,
  updates: Omit<AddSubscriptionInput, 'sourceType'>
): { updated: Subscription; historyEntry: PriceHistoryEntry | null } {
  const { day } = parseIsoDate(updates.startDate);
  const nextBillingDate = computeNextBillingDate(updates.startDate, updates.billingCycle);
  const updated: Subscription = {
    ...existing,
    name: updates.name.trim(),
    category: updates.category,
    amount: updates.amount,
    currency: updates.currency,
    billingCycle: updates.billingCycle,
    startDate: updates.startDate,
    nextBillingDate,
    anchorDay: day,
    status: updates.status ?? existing.status,
    note: updates.note?.trim() ? updates.note.trim() : null,
    reminderDaysBefore: updates.reminderDaysBefore ?? null,
    isFlaggedForSavings: updates.isFlaggedForSavings ?? existing.isFlaggedForSavings,
    updatedAtEpochMillis: Date.now(),
  };

  let historyEntry: PriceHistoryEntry | null = null;
  if (existing.currency === updated.currency && existing.amount !== updated.amount) {
    historyEntry = {
      id: makeId(),
      subscriptionId: updated.id,
      oldAmount: existing.amount,
      newAmount: updated.amount,
      currency: updated.currency,
      changedAt: getTodayIso(),
      changedAtEpochMillis: Date.now(),
    };
  }

  return { updated, historyEntry };
}

export function resolveInvoiceNextBilling(invoiceDate: string, billingCycle: BillingCycle): string {
  const candidate = computeNextBillingDate(invoiceDate, billingCycle);
  if (candidate === invoiceDate) {
    return advanceOneCycle(invoiceDate, parseIsoDate(invoiceDate).day, billingCycle);
  }
  return candidate;
}

export function createInvoiceScanRecord(params: {
  linkedSubscriptionId: string | null;
  rawText: string;
  parsedServiceName: string | null;
  parsedAmountMinor: number | null;
  parsedCurrency: CurrencyCode | null;
  parsedBillingDate: string | null;
  overallConfidence: number;
  appliedAction: 'CREATED_NEW' | 'UPDATED_EXISTING';
}): InvoiceScanRecord {
  return {
    id: makeId(),
    ...params,
    scannedAt: getTodayIso(),
    scannedAtEpochMillis: Date.now(),
  };
}

export function createPriceHistoryEntry(params: {
  subscriptionId: string;
  oldAmount: number;
  newAmount: number;
  currency: CurrencyCode;
  changedAt?: string;
}): PriceHistoryEntry {
  return {
    id: makeId(),
    subscriptionId: params.subscriptionId,
    oldAmount: params.oldAmount,
    newAmount: params.newAmount,
    currency: params.currency,
    changedAt: params.changedAt ?? getTodayIso(),
    changedAtEpochMillis: Date.now(),
  };
}

export function exportBackupJson(data: {
  subscriptions: Subscription[];
  priceHistory: PriceHistoryEntry[];
  invoiceScans: InvoiceScanRecord[];
  reminderSettings: ReminderSettings;
}): void {
  const payload: AppBackupPayload = {
    version: 1,
    exportedAt: new Date().toISOString(),
    ...data,
  };
  const blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = `abonelik-dedektifi-yedek-${getTodayIso()}.json`;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function parseBackupJson(raw: string): AppBackupPayload | null {
  try {
    const parsed = JSON.parse(raw) as Partial<AppBackupPayload>;
    if (!parsed || !Array.isArray(parsed.subscriptions)) return null;
    return {
      version: 1,
      exportedAt: typeof parsed.exportedAt === 'string' ? parsed.exportedAt : new Date().toISOString(),
      subscriptions: parsed.subscriptions,
      priceHistory: Array.isArray(parsed.priceHistory) ? parsed.priceHistory : [],
      invoiceScans: Array.isArray(parsed.invoiceScans) ? parsed.invoiceScans : [],
      reminderSettings: {
        ...DEFAULT_REMINDER_SETTINGS,
        ...(parsed.reminderSettings ?? {}),
      },
    };
  } catch {
    return null;
  }
}
