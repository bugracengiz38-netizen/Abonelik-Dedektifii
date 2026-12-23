import React from 'react';
import {
  ArrowRight,
  Calendar,
  Plus,
  Search,
  TrendingUp,
} from 'lucide-react';
import {
  CurrencyCode,
  CurrencyLoad,
  PriceDelta,
  PriceHistoryEntry,
  Subscription,
  SubscriptionTemplate,
} from '../types.ts';
import { DEFAULT_TEMPLATES } from '../data/templates.ts';
import { formatFullDate, formatMinor } from '../domain/currencyFormatter.ts';
import { EmptyState, PriceDeltaLabel, SubscriptionRow } from './ui.tsx';

export interface PriceChangeSummary {
  subscriptionId: string;
  subscriptionName: string;
  entry: PriceHistoryEntry;
  delta: PriceDelta;
}

interface DashboardViewProps {
  allSubscriptions: Subscription[];
  activeCount: number;
  pausedCount: number;
  canceledCount: number;
  totalsByCurrency: CurrencyLoad[];
  selectedDisplayCurrency: CurrencyCode;
  upcoming7Days: Subscription[];
  latestPriceChange: PriceChangeSummary | null;
  savingsByCurrency: CurrencyLoad[];
  todayIso: string;
  onSelectCurrency: (code: CurrencyCode) => void;
  onAddClick: (template?: SubscriptionTemplate) => void;
  onSubscriptionClick: (id: string) => void;
  onViewAllClick: () => void;
  onOpenSavingsClick: () => void;
}

export function DashboardView({
  allSubscriptions,
  activeCount,
  pausedCount,
  canceledCount,
  totalsByCurrency,
  selectedDisplayCurrency,
  upcoming7Days,
  latestPriceChange,
  savingsByCurrency,
  todayIso,
  onSelectCurrency,
  onAddClick,
  onSubscriptionClick,
  onViewAllClick,
  onOpenSavingsClick,
}: DashboardViewProps) {
  const primaryLoad: CurrencyLoad =
    totalsByCurrency.find((t) => t.currency === selectedDisplayCurrency) ??
    totalsByCurrency[0] ?? {
      currency: selectedDisplayCurrency,
      monthlyTotalMinor: 0,
      yearlyTotalMinor: 0,
      activeCount: 0,
    };

  const otherCurrencies = totalsByCurrency.filter((t) => t.currency !== primaryLoad.currency);
  const primarySavings = savingsByCurrency[0] ?? null;

  return (
    <div className="space-y-6">
      {/* Header Row */}
      <div className="flex items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight text-[#f4f4f6]">
            Özet Panel
          </h1>
          <p className="mt-1 text-sm text-[#a1a1af] tabular-nums">
            {formatFullDate(todayIso)} · {activeCount} aktif abonelik
          </p>
        </div>
        <button
          type="button"
          onClick={() => onAddClick()}
          className="hidden sm:inline-flex min-h-[44px] items-center gap-2 px-4 py-2 rounded-xl bg-[#22c55e] hover:bg-[#1fb355] text-black font-semibold text-sm transition-colors cursor-pointer whitespace-nowrap shrink-0"
        >
          <Plus className="w-4 h-4 stroke-[2.5]" />
          <span>Abonelik Ekle</span>
        </button>
      </div>

      {/* Primary Hero + Summary Split on Desktop */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-4 items-stretch">
        {/* Dominant Monthly/Yearly Load Card */}
        <section className="lg:col-span-7 bg-[#0f0f12] border border-[#26262e] rounded-3xl p-5 sm:p-6 flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between gap-3">
              <span className="text-sm font-medium text-[#a1a1af]">Aylık Yük</span>
              {totalsByCurrency.length > 1 ? (
                <div className="flex items-center gap-1 p-1 rounded-xl bg-[#17171c]">
                  {totalsByCurrency.map((load) => {
                    const active = load.currency === primaryLoad.currency;
                    return (
                      <button
                        key={load.currency}
                        type="button"
                        onClick={() => onSelectCurrency(load.currency)}
                        className={`min-h-[32px] px-3 py-1 rounded-lg text-xs font-semibold transition-colors cursor-pointer whitespace-nowrap ${
                          active
                            ? 'bg-[#f4f4f6] text-black'
                            : 'text-[#a1a1af] hover:text-[#f4f4f6]'
                        }`}
                      >
                        {load.currency}
                      </button>
                    );
                  })}
                </div>
              ) : (
                <span className="text-xs font-medium text-[#787886]">{primaryLoad.currency}</span>
              )}
            </div>

            <div className="mt-3 font-display text-[2.4rem] sm:text-5xl font-bold tracking-tight text-[#f4f4f6] tabular-nums leading-none">
              {formatMinor(primaryLoad.monthlyTotalMinor, primaryLoad.currency)}
            </div>

            {otherCurrencies.length > 0 && (
              <div className="mt-3 flex flex-wrap gap-2">
                {otherCurrencies.map((other) => (
                  <button
                    key={other.currency}
                    type="button"
                    onClick={() => onSelectCurrency(other.currency)}
                    className="text-xs text-[#a1a1af] hover:text-[#f4f4f6] tabular-nums cursor-pointer underline underline-offset-4 decoration-[#26262e] hover:decoration-[#787886]"
                  >
                    + {formatMinor(other.monthlyTotalMinor, other.currency, true)}/ay
                  </button>
                ))}
              </div>
            )}
          </div>

          <div className="mt-6 pt-5 border-t border-[#26262e] flex flex-wrap items-end justify-between gap-4">
            <div>
              <span className="block text-xs text-[#787886]">Yıllık Projeksiyon</span>
              <span className="mt-1 block font-display text-xl sm:text-2xl font-semibold text-[#f4f4f6] tabular-nums">
                {formatMinor(primaryLoad.yearlyTotalMinor, primaryLoad.currency, true)}
              </span>
            </div>

            {(pausedCount > 0 || canceledCount > 0) && (
              <div className="text-xs text-[#a1a1af] tabular-nums">
                {pausedCount} dondurulan · {canceledCount} iptal
              </div>
            )}
          </div>
        </section>

        {/* Secondary Column: Savings + Latest Price Change */}
        <div className="lg:col-span-5 flex flex-col gap-4">
          {primarySavings ? (
            <button
              type="button"
              onClick={onOpenSavingsClick}
              className="flex-1 text-left bg-[#0e2918] hover:bg-[#12331f] border border-[#22c55e]/30 rounded-3xl p-5 flex items-center justify-between gap-4 transition-colors cursor-pointer"
            >
              <div>
                <span className="block text-xs font-medium text-[#22c55e]">
                  Tahmini Tasarruf Fırsatı
                </span>
                <span className="mt-1.5 block font-display text-lg font-semibold text-[#f4f4f6] tabular-nums leading-snug">
                  Yılda {formatMinor(primarySavings.yearlyTotalMinor, primarySavings.currency, true)}{' '}
                  tasarruf edebilirsin
                </span>
                <span className="mt-1 block text-xs text-[#a1a1af] tabular-nums">
                  {primarySavings.activeCount} işaretli abonelik · aylık{' '}
                  {formatMinor(primarySavings.monthlyTotalMinor, primarySavings.currency, true)}
                </span>
              </div>
              <ArrowRight className="w-5 h-5 text-[#22c55e] shrink-0" />
            </button>
          ) : (
            <button
              type="button"
              onClick={onOpenSavingsClick}
              className="flex-1 text-left bg-[#0f0f12] hover:bg-[#17171c] border border-[#26262e] rounded-3xl p-5 flex items-center justify-between gap-4 transition-colors cursor-pointer"
            >
              <div>
                <span className="block text-xs font-medium text-[#a1a1af]">Tasarruf Analizi</span>
                <span className="mt-1.5 block font-display text-base font-semibold text-[#f4f4f6]">
                  Kullanılmayanları işaretle
                </span>
                <span className="mt-1 block text-xs text-[#787886]">
                  Yıllık tasarruf potansiyelini otomatik hesapla
                </span>
              </div>
              <ArrowRight className="w-5 h-5 text-[#787886] shrink-0" />
            </button>
          )}

          {/* Latest Price Change */}
          <div className="bg-[#0f0f12] border border-[#26262e] rounded-3xl p-5">
            <div className="flex items-center justify-between gap-2 mb-2">
              <span className="text-xs font-medium text-[#a1a1af]">Son Fiyat Değişimi</span>
              {latestPriceChange && (
                <TrendingUp
                  className={`w-4 h-4 ${
                    latestPriceChange.delta.isIncrease ? 'text-[#ff5a36]' : 'text-[#22c55e]'
                  }`}
                />
              )}
            </div>
            {latestPriceChange ? (
              <button
                type="button"
                onClick={() => onSubscriptionClick(latestPriceChange.subscriptionId)}
                className="w-full text-left flex items-center justify-between gap-3 group cursor-pointer"
              >
                <div className="min-w-0">
                  <div className="text-sm font-semibold text-[#f4f4f6] group-hover:text-white truncate">
                    {latestPriceChange.subscriptionName}
                  </div>
                  <div className="text-xs text-[#a1a1af] tabular-nums mt-0.5">
                    {formatMinor(latestPriceChange.entry.oldAmount, latestPriceChange.entry.currency, true)}{' '}
                    →{' '}
                    {formatMinor(latestPriceChange.entry.newAmount, latestPriceChange.entry.currency, true)}
                  </div>
                </div>
                <PriceDeltaLabel
                  delta={latestPriceChange.delta}
                  currency={latestPriceChange.entry.currency}
                />
              </button>
            ) : (
              <p className="text-xs text-[#787886]">Henüz kayıtlı fiyat değişimi yok.</p>
            )}
          </div>
        </div>
      </div>

      {/* Empty State or Upcoming 7 Days */}
      {allSubscriptions.length === 0 ? (
        <div className="space-y-6">
          <EmptyState
            icon={<Search className="w-7 h-7" />}
            title="Henüz abonelik eklenmedi"
            subtitle="Tekrarlayan ödemelerini takip etmek ve gereksiz harcamaları yakalamak için ilk aboneliğini ekle."
            action={
              <button
                type="button"
                onClick={() => onAddClick()}
                className="min-h-[48px] px-5 py-2.5 rounded-2xl bg-[#f4f4f6] hover:bg-white text-black font-semibold text-sm inline-flex items-center gap-2 transition-colors cursor-pointer"
              >
                <Plus className="w-4 h-4 stroke-[2.5]" />
                <span>Abonelik Ekle</span>
              </button>
            }
          />

          <section>
            <h2 className="font-display text-base font-semibold text-[#f4f4f6] mb-3">
              Hızlı Şablonlarla Başla
            </h2>
            <div className="flex gap-2.5 overflow-x-auto no-scrollbar pb-1 sm:grid sm:grid-cols-3 lg:grid-cols-5 sm:overflow-visible">
              {DEFAULT_TEMPLATES.slice(0, 6).map((template) => (
                <button
                  key={template.id}
                  type="button"
                  onClick={() => onAddClick(template)}
                  className="min-w-[144px] sm:min-w-0 min-h-[64px] text-left bg-[#0f0f12] hover:bg-[#17171c] border border-[#26262e] rounded-2xl px-4 py-3 transition-colors cursor-pointer"
                >
                  <div className="text-sm font-semibold text-[#f4f4f6] truncate">
                    {template.name}
                  </div>
                  <div className="text-xs text-[#a1a1af] tabular-nums mt-0.5">
                    {formatMinor(template.suggestedAmountMinor, template.currency, true)}
                  </div>
                </button>
              ))}
            </div>
          </section>
        </div>
      ) : (
        <section className="space-y-3">
          <div className="flex items-center justify-between gap-4">
            <h2 className="font-display text-base sm:text-lg font-semibold text-[#f4f4f6]">
              Yaklaşan 7 Gün
            </h2>
            <button
              type="button"
              onClick={onViewAllClick}
              className="min-h-[44px] px-2 text-sm font-medium text-[#22c55e] hover:text-[#4ade80] transition-colors cursor-pointer"
            >
              Tümünü Gör
            </button>
          </div>

          {upcoming7Days.length === 0 ? (
            <div className="bg-[#0f0f12] border border-[#26262e] rounded-2xl px-4 py-5 flex items-center gap-3 text-sm text-[#a1a1af]">
              <Calendar className="w-5 h-5 text-[#787886] shrink-0" />
              <span>Önümüzdeki 7 günde yenilenecek ödeme yok.</span>
            </div>
          ) : (
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-3">
              {upcoming7Days.map((sub) => (
                <SubscriptionRow
                  key={sub.id}
                  subscription={sub}
                  todayIso={todayIso}
                  onClick={() => onSubscriptionClick(sub.id)}
                />
              ))}
            </div>
          )}

          {/* Mobile quick add trigger */}
          <div className="sm:hidden pt-1">
            <button
              type="button"
              onClick={() => onAddClick()}
              className="w-full min-h-[48px] rounded-2xl bg-[#f4f4f6] hover:bg-white text-black font-semibold text-sm flex items-center justify-center gap-2 transition-colors cursor-pointer"
            >
              <Plus className="w-4 h-4 stroke-[2.5]" />
              <span>Yeni Abonelik Ekle</span>
            </button>
          </div>
        </section>
      )}
    </div>
  );
}
