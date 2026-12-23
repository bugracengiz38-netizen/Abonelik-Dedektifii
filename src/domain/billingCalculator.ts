import {
  BillingCycle,
  CurrencyCode,
  CurrencyLoad,
  PriceDelta,
  Subscription,
  SubscriptionStatus,
} from '../types.ts';

interface DateParts {
  year: number;
  month: number; // 1..12
  day: number; // 1..31
}

export function getTodayIso(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function parseIsoDate(iso: string): DateParts {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso.trim());
  if (!match) {
    const today = getTodayIso();
    return parseIsoDate(today);
  }
  return {
    year: Number(match[1]),
    month: Number(match[2]),
    day: Number(match[3]),
  };
}

export function formatIsoDate(year: number, month: number, day: number): string {
  return `${String(year).padStart(4, '0')}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
}

export function isLeapYear(year: number): boolean {
  return (year % 4 === 0 && year % 100 !== 0) || year % 400 === 0;
}

export function daysInMonth(year: number, month: number): number {
  switch (month) {
    case 2:
      return isLeapYear(year) ? 29 : 28;
    case 4:
    case 6:
    case 9:
    case 11:
      return 30;
    default:
      return 31;
  }
}

export function isValidDate(year: number, month: number, day: number): boolean {
  if (month < 1 || month > 12) return false;
  if (day < 1 || day > daysInMonth(year, month)) return false;
  return true;
}

function addMonths(year: number, month: number, count: number): { year: number; month: number } {
  const totalMonths = year * 12 + (month - 1) + count;
  const nextYear = Math.floor(totalMonths / 12);
  const nextMonth = (totalMonths % 12) + 1;
  return { year: nextYear, month: nextMonth };
}

/**
 * Resolves a valid date for a given year/month preserving anchorDay (1..31).
 * e.g. anchorDay=31 in 2026-02 -> 2026-02-28, then in 2026-03 -> 2026-03-31.
 */
export function resolveDateForMonth(year: number, month: number, anchorDay: number): string {
  const maxDay = daysInMonth(year, month);
  const safeDay = Math.min(Math.max(1, anchorDay), maxDay);
  return formatIsoDate(year, month, safeDay);
}

export function advanceOneCycle(
  currentDateIso: string,
  anchorDay: number,
  billingCycle: BillingCycle
): string {
  const { year, month } = parseIsoDate(currentDateIso);
  const next =
    billingCycle === BillingCycle.MONTHLY
      ? addMonths(year, month, 1)
      : { year: year + 1, month };
  return resolveDateForMonth(next.year, next.month, anchorDay);
}

export function computeNextBillingDate(
  startDateIso: string,
  billingCycle: BillingCycle,
  todayIso: string = getTodayIso()
): string {
  if (startDateIso >= todayIso) {
    return startDateIso;
  }
  const start = parseIsoDate(startDateIso);
  const anchorDay = start.day;
  let step = 1;
  let candidate = startDateIso;
  while (candidate < todayIso && step < 2400) {
    const next =
      billingCycle === BillingCycle.MONTHLY
        ? addMonths(start.year, start.month, step)
        : { year: start.year + step, month: start.month };
    candidate = resolveDateForMonth(next.year, next.month, anchorDay);
    step += 1;
  }
  return candidate;
}

export function rollForwardIfOverdue(
  nextBillingDateIso: string,
  anchorDay: number,
  billingCycle: BillingCycle,
  todayIso: string = getTodayIso()
): string {
  if (nextBillingDateIso >= todayIso) {
    return nextBillingDateIso;
  }
  const base = parseIsoDate(nextBillingDateIso);
  let step = 1;
  let candidate = nextBillingDateIso;
  while (candidate < todayIso && step < 2400) {
    const next =
      billingCycle === BillingCycle.MONTHLY
        ? addMonths(base.year, base.month, step)
        : { year: base.year + step, month: base.month };
    candidate = resolveDateForMonth(next.year, next.month, anchorDay);
    step += 1;
  }
  return candidate;
}

/**
 * Pure UTC calendar day difference (no DST drift).
 * 0 = today, positive = future, negative = overdue.
 */
export function daysUntilRenewal(nextBillingDateIso: string, todayIso: string = getTodayIso()): number {
  const a = parseIsoDate(todayIso);
  const b = parseIsoDate(nextBillingDateIso);
  const utcA = Date.UTC(a.year, a.month - 1, a.day);
  const utcB = Date.UTC(b.year, b.month - 1, b.day);
  return Math.round((utcB - utcA) / 86_400_000);
}

export function monthlyEquivalentMinor(amountMinor: number, billingCycle: BillingCycle): number {
  if (billingCycle === BillingCycle.MONTHLY) return amountMinor;
  return Math.round(amountMinor / 12);
}

export function yearlyEquivalentMinor(amountMinor: number, billingCycle: BillingCycle): number {
  if (billingCycle === BillingCycle.MONTHLY) return amountMinor * 12;
  return amountMinor;
}

export function calculateTotalsByCurrency(subscriptions: Subscription[]): CurrencyLoad[] {
  const map = new Map<CurrencyCode, { monthly: number; yearly: number; count: number }>();
  for (const sub of subscriptions) {
    if (sub.status !== SubscriptionStatus.ACTIVE) continue;
    const entry = map.get(sub.currency) ?? { monthly: 0, yearly: 0, count: 0 };
    entry.monthly += monthlyEquivalentMinor(sub.amount, sub.billingCycle);
    entry.yearly += yearlyEquivalentMinor(sub.amount, sub.billingCycle);
    entry.count += 1;
    map.set(sub.currency, entry);
  }
  return Array.from(map.entries())
    .map(([currency, v]) => ({
      currency,
      monthlyTotalMinor: v.monthly,
      yearlyTotalMinor: v.yearly,
      activeCount: v.count,
    }))
    .sort((a, b) => b.activeCount - a.activeCount || a.currency.localeCompare(b.currency));
}

export function calculatePotentialSavingsByCurrency(subscriptions: Subscription[]): CurrencyLoad[] {
  const map = new Map<CurrencyCode, { monthly: number; yearly: number; count: number }>();
  for (const sub of subscriptions) {
    if (sub.status !== SubscriptionStatus.ACTIVE || !sub.isFlaggedForSavings) continue;
    const entry = map.get(sub.currency) ?? { monthly: 0, yearly: 0, count: 0 };
    entry.monthly += monthlyEquivalentMinor(sub.amount, sub.billingCycle);
    entry.yearly += yearlyEquivalentMinor(sub.amount, sub.billingCycle);
    entry.count += 1;
    map.set(sub.currency, entry);
  }
  return Array.from(map.entries())
    .map(([currency, v]) => ({
      currency,
      monthlyTotalMinor: v.monthly,
      yearlyTotalMinor: v.yearly,
      activeCount: v.count,
    }))
    .sort((a, b) => b.monthlyTotalMinor - a.monthlyTotalMinor || a.currency.localeCompare(b.currency));
}

export function getUpcomingSubscriptions(
  subscriptions: Subscription[],
  todayIso: string = getTodayIso(),
  windowDays = 7
): Subscription[] {
  return subscriptions
    .filter((sub) => {
      if (sub.status !== SubscriptionStatus.ACTIVE) return false;
      const days = daysUntilRenewal(sub.nextBillingDate, todayIso);
      return days >= 0 && days <= windowDays;
    })
    .sort((a, b) => a.nextBillingDate.localeCompare(b.nextBillingDate));
}

export function findOverlappingCategories(
  subscriptions: Subscription[]
): Array<{ category: string; items: Subscription[] }> {
  const groups = new Map<string, Subscription[]>();
  for (const sub of subscriptions) {
    if (sub.status !== SubscriptionStatus.ACTIVE) continue;
    const list = groups.get(sub.category) ?? [];
    list.push(sub);
    groups.set(sub.category, list);
  }
  return Array.from(groups.entries())
    .filter(([, items]) => items.length >= 2)
    .map(([category, items]) => ({ category, items }));
}

export function calculatePriceDelta(oldAmountMinor: number, newAmountMinor: number): PriceDelta {
  const diff = newAmountMinor - oldAmountMinor;
  const pct = oldAmountMinor > 0 ? (diff / oldAmountMinor) * 100 : null;
  return {
    diffMinor: diff,
    percentChange: pct,
    isIncrease: diff > 0,
    isDecrease: diff < 0,
  };
}
