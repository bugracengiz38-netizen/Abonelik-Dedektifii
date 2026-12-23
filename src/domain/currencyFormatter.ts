import { getCurrencyInfo } from '../types.ts';
import { parseIsoDate } from './billingCalculator.ts';

const shortDateFormatter = new Intl.DateTimeFormat('tr-TR', {
  day: 'numeric',
  month: 'short',
  timeZone: 'UTC',
});

const fullDateFormatter = new Intl.DateTimeFormat('tr-TR', {
  day: 'numeric',
  month: 'long',
  year: 'numeric',
  timeZone: 'UTC',
});

const dateTimeFormatter = new Intl.DateTimeFormat('tr-TR', {
  day: 'numeric',
  month: 'short',
  hour: '2-digit',
  minute: '2-digit',
});

export function formatMinor(
  amountMinor: number,
  currencyCode: string,
  hideZeroDecimals = false
): string {
  const currency = getCurrencyInfo(currencyCode);
  const value = amountMinor / 100;
  const hasDecimals = Math.abs(amountMinor) % 100 !== 0;
  const fractionDigits = hideZeroDecimals && !hasDecimals ? 0 : 2;
  const formatted = new Intl.NumberFormat('tr-TR', {
    minimumFractionDigits: fractionDigits,
    maximumFractionDigits: fractionDigits,
  }).format(value);

  return currency.code === 'TRY' ? `${formatted} ${currency.symbol}` : `${currency.symbol}${formatted}`;
}

export function formatSignedDelta(diffMinor: number, currencyCode: string): string {
  const prefix = diffMinor > 0 ? '+' : diffMinor < 0 ? '-' : '';
  return `${prefix}${formatMinor(Math.abs(diffMinor), currencyCode, true)}`;
}

export function formatPercent(percent: number | null): string {
  if (percent === null || Number.isNaN(percent)) return '—';
  const prefix = percent > 0 ? '+' : '';
  const formatted = new Intl.NumberFormat('tr-TR', {
    minimumFractionDigits: 0,
    maximumFractionDigits: 1,
  }).format(percent);
  return `${prefix}%${formatted}`;
}

export function formatShortDate(isoDate: string): string {
  const { year, month, day } = parseIsoDate(isoDate);
  return shortDateFormatter.format(new Date(Date.UTC(year, month - 1, day)));
}

export function formatFullDate(isoDate: string): string {
  const { year, month, day } = parseIsoDate(isoDate);
  return fullDateFormatter.format(new Date(Date.UTC(year, month - 1, day)));
}

export function formatDateTime(epochMillis: number): string {
  return dateTimeFormatter.format(new Date(epochMillis));
}

export function formatDaysRemaining(days: number): string {
  if (days < 0) return `${Math.abs(days)} gün geçti`;
  if (days === 0) return 'Bugün';
  if (days === 1) return 'Yarın';
  return `${days} gün kaldı`;
}

export function parseAmountInputToMinor(input: string): number | null {
  const cleaned = input.trim().replace(/\s+/g, '');
  if (!cleaned) return null;

  let normalized = cleaned;
  const hasComma = cleaned.includes(',');
  const hasDot = cleaned.includes('.');

  if (hasComma && hasDot) {
    if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
      normalized = cleaned.replace(/\./g, '').replace(',', '.');
    } else {
      normalized = cleaned.replace(/,/g, '');
    }
  } else if (hasComma) {
    const parts = cleaned.split(',');
    if (parts.length === 2 && parts[1].length >= 1 && parts[1].length <= 2) {
      normalized = cleaned.replace(',', '.');
    } else if (parts.length >= 2 && parts[parts.length - 1].length === 3) {
      normalized = cleaned.replace(/,/g, '');
    } else {
      normalized = cleaned.replace(',', '.');
    }
  } else if (hasDot) {
    const parts = cleaned.split('.');
    if (parts.length === 2 && parts[1].length >= 1 && parts[1].length <= 2) {
      normalized = cleaned;
    } else if (parts.length >= 2 && parts[parts.length - 1].length === 3) {
      normalized = cleaned.replace(/\./g, '');
    }
  }

  if (!/^\d+(?:\.\d+)?$/.test(normalized)) return null;
  const value = Number(normalized);
  if (!Number.isFinite(value) || value <= 0 || value > 1_000_000) return null;
  return Math.round(value * 100);
}

export function minorToInputString(amountMinor: number): string {
  if (amountMinor <= 0) return '';
  if (amountMinor % 100 === 0) {
    return String(amountMinor / 100);
  }
  return (amountMinor / 100).toFixed(2).replace('.', ',');
}
