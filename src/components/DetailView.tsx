import React, { useState } from 'react';
import {
  ArrowLeft,
  FileText,
  History,
  Pencil,
  PiggyBank,
  Trash2,
} from 'lucide-react';
import {
  BILLING_CYCLE_LABELS,
  InvoiceScanRecord,
  PriceHistoryEntry,
  STATUS_LABELS,
  Subscription,
  SubscriptionSourceType,
  SubscriptionStatus,
} from '../types.ts';
import {
  calculatePriceDelta,
  daysUntilRenewal,
  monthlyEquivalentMinor,
  yearlyEquivalentMinor,
} from '../domain/billingCalculator.ts';
import { formatFullDate, formatMinor } from '../domain/currencyFormatter.ts';
import { CategoryBadge, DaysRemainingLabel, PriceDeltaLabel, StatusLabel } from './ui.tsx';

interface DetailViewProps {
  subscription: Subscription;
  priceHistory: PriceHistoryEntry[];
  invoiceScans: InvoiceScanRecord[];
  todayIso: string;
  onBack: () => void;
  onEdit: (sub: Subscription) => void;
  onStatusChange: (status: SubscriptionStatus) => void;
  onToggleSavingsFlag: (flagged: boolean) => void;
  onDelete: () => void;
}

export function DetailView({
  subscription,
  priceHistory,
  invoiceScans,
  todayIso,
  onBack,
  onEdit,
  onStatusChange,
  onToggleSavingsFlag,
  onDelete,
}: DetailViewProps) {
  const [confirmDelete, setConfirmDelete] = useState(false);

  const daysRemaining = daysUntilRenewal(subscription.nextBillingDate, todayIso);
  const monthlyEq = monthlyEquivalentMinor(subscription.amount, subscription.billingCycle);
  const yearlyEq = yearlyEquivalentMinor(subscription.amount, subscription.billingCycle);

  return (
    <div className="space-y-5 max-w-3xl">
      {/* Top Action Bar */}
      <div className="flex items-center justify-between gap-2">
        <button
          type="button"
          onClick={onBack}
          className="min-h-[44px] px-2 -ml-2 rounded-xl inline-flex items-center gap-1.5 text-sm font-medium text-[#f4f4f6] hover:bg-[#17171c] transition-colors cursor-pointer"
        >
          <ArrowLeft className="w-5 h-5" />
          <span>Geri</span>
        </button>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => onEdit(subscription)}
            className="min-h-[44px] px-3.5 rounded-xl bg-[#17171c] hover:bg-[#202027] border border-[#26262e] text-sm font-medium text-[#f4f4f6] inline-flex items-center gap-2 transition-colors cursor-pointer"
          >
            <Pencil className="w-4 h-4" />
            <span>Düzenle</span>
          </button>
          <button
            type="button"
            onClick={() => setConfirmDelete(true)}
            aria-label="Sil"
            className="min-h-[44px] min-w-[44px] rounded-xl bg-[#2e140e] hover:bg-[#3c1a12] border border-[#ff5a36]/30 text-[#ff5a36] inline-flex items-center justify-center transition-colors cursor-pointer"
          >
            <Trash2 className="w-4 h-4" />
          </button>
        </div>
      </div>

      {/* Summary Card */}
      <section className="bg-[#0f0f12] border border-[#26262e] rounded-3xl p-5 sm:p-6">
        <div className="flex items-center justify-between gap-3">
          <CategoryBadge category={subscription.category} size="lg" />
          <div className="flex items-center gap-2.5 text-xs">
            {subscription.sourceType === SubscriptionSourceType.INVOICE_OCR && (
              <>
                <span className="text-[#a1a1af] font-medium">Fatura OCR</span>
                <span className="text-[#787886]" aria-hidden="true">·</span>
              </>
            )}
            <StatusLabel status={subscription.status} />
          </div>
        </div>

        <h1 className="mt-4 font-display text-2xl font-semibold text-[#f4f4f6]">
          {subscription.name}
        </h1>
        <p className="text-sm text-[#a1a1af]">{subscription.category}</p>

        <div className="mt-4 flex items-baseline gap-2">
          <span className="font-display text-4xl font-bold text-[#f4f4f6] tabular-nums tracking-tight">
            {formatMinor(subscription.amount, subscription.currency)}
          </span>
          <span className="text-base text-[#a1a1af]">
            {BILLING_CYCLE_LABELS[subscription.billingCycle].shortLabel}
          </span>
        </div>

        <div className="mt-5 grid grid-cols-3 gap-3 pt-4 border-t border-[#26262e]">
          <div>
            <span className="block text-xs text-[#787886]">Aylık eşdeğer</span>
            <span className="mt-1 block text-sm font-semibold text-[#f4f4f6] tabular-nums">
              {formatMinor(monthlyEq, subscription.currency, true)}
            </span>
          </div>
          <div>
            <span className="block text-xs text-[#787886]">Yıllık eşdeğer</span>
            <span className="mt-1 block text-sm font-semibold text-[#f4f4f6] tabular-nums">
              {formatMinor(yearlyEq, subscription.currency, true)}
            </span>
          </div>
          <div className="text-right">
            <span className="block text-xs text-[#787886]">Sonraki ödeme</span>
            <div className="mt-1">
              <DaysRemainingLabel days={daysRemaining} />
            </div>
          </div>
        </div>

        <div className="mt-4 pt-3 border-t border-[#26262e] flex flex-wrap justify-between gap-2 text-xs text-[#a1a1af] tabular-nums">
          <span>Başlangıç: {formatFullDate(subscription.startDate)}</span>
          <span>Her ayın {subscription.anchorDay}. günü</span>
        </div>
      </section>

      {/* Status Selector */}
      <section className="space-y-2.5">
        <h2 className="font-display text-base font-semibold text-[#f4f4f6]">Abonelik Durumu</h2>
        <div className="grid grid-cols-3 gap-2">
          {Object.values(SubscriptionStatus).map((st) => {
            const selected = subscription.status === st;
            const activeClass =
              st === SubscriptionStatus.ACTIVE
                ? 'bg-[#0e2918] text-[#22c55e] border-[#22c55e]/50'
                : st === SubscriptionStatus.PAUSED
                  ? 'bg-[#2a1e09] text-[#f59e0b] border-[#f59e0b]/50'
                  : 'bg-[#202027] text-[#f4f4f6] border-[#787886]';

            return (
              <button
                key={st}
                type="button"
                onClick={() => onStatusChange(st)}
                className={`min-h-[48px] rounded-xl border text-sm font-medium transition-colors cursor-pointer ${
                  selected
                    ? activeClass
                    : 'bg-[#0f0f12] text-[#a1a1af] border-[#26262e] hover:text-[#f4f4f6]'
                }`}
              >
                {STATUS_LABELS[st]}
              </button>
            );
          })}
        </div>
        <p className="text-xs text-[#787886]">
          Dondurulan veya iptal edilen abonelikler aylık/yıllık toplam yükten anında düşülür.
        </p>
      </section>

      {/* Savings Toggle */}
      <section className="bg-[#0f0f12] border border-[#26262e] rounded-2xl p-4 flex items-center justify-between gap-4">
        <div className="flex items-center gap-3 min-w-0">
          <div className="w-10 h-10 rounded-xl bg-[#0e2918] text-[#22c55e] flex items-center justify-center shrink-0">
            <PiggyBank className="w-5 h-5" />
          </div>
          <div className="min-w-0">
            <div className="text-sm font-semibold text-[#f4f4f6]">
              Tasarruf Adayı Olarak İşaretle
            </div>
            <div className="text-xs text-[#a1a1af]">
              Kullanılmıyorsa potansiyel tasarrufa dahil et
            </div>
          </div>
        </div>
        <button
          type="button"
          role="switch"
          aria-checked={subscription.isFlaggedForSavings}
          onClick={() => onToggleSavingsFlag(!subscription.isFlaggedForSavings)}
          className={`w-12 h-7 rounded-full shrink-0 p-1 transition-colors cursor-pointer flex items-center ${
            subscription.isFlaggedForSavings ? 'bg-[#22c55e] justify-end' : 'bg-[#202027] justify-start'
          }`}
        >
          <span
            className={`w-5 h-5 rounded-full transition-transform ${
              subscription.isFlaggedForSavings ? 'bg-black' : 'bg-[#a1a1af]'
            }`}
          />
        </button>
      </section>

      {/* Note */}
      <section className="space-y-2">
        <h2 className="font-display text-base font-semibold text-[#f4f4f6]">
          Not / İptal Hatırlatması
        </h2>
        <div className="bg-[#0f0f12] border border-[#26262e] rounded-2xl p-4 text-sm leading-relaxed">
          {subscription.note ? (
            <p className="text-[#f4f4f6] whitespace-pre-wrap">{subscription.note}</p>
          ) : (
            <p className="text-[#787886]">
              Henüz not eklenmedi. Düzenle düğmesine dokunarak iptal bağlantısı veya plan notu ekleyebilirsin.
            </p>
          )}
        </div>
      </section>

      {/* Price History */}
      <section className="space-y-2.5">
        <div className="flex items-center justify-between">
          <h2 className="font-display text-base font-semibold text-[#f4f4f6]">
            Fiyat Değişim Geçmişi
          </h2>
          <span className="text-xs text-[#a1a1af] tabular-nums">{priceHistory.length} kayıt</span>
        </div>

        {priceHistory.length === 0 ? (
          <div className="bg-[#0f0f12] border border-[#26262e] rounded-2xl p-4 flex items-center gap-3 text-xs text-[#a1a1af]">
            <History className="w-5 h-5 text-[#787886] shrink-0" />
            <span>
              Fiyat güncellendiğinde eski ve yeni tutar farkları otomatik olarak burada listelenir.
            </span>
          </div>
        ) : (
          <div className="space-y-2">
            {priceHistory.map((entry) => {
              const delta = calculatePriceDelta(entry.oldAmount, entry.newAmount);
              return (
                <div
                  key={entry.id}
                  className="bg-[#0f0f12] border border-[#26262e] rounded-2xl px-4 py-3.5 flex items-center justify-between gap-3"
                >
                  <div>
                    <div className="text-sm font-semibold text-[#f4f4f6] tabular-nums">
                      {formatMinor(entry.oldAmount, entry.currency, true)} →{' '}
                      {formatMinor(entry.newAmount, entry.currency, true)}
                    </div>
                    <div className="text-xs text-[#787886] mt-0.5 tabular-nums">
                      {formatFullDate(entry.changedAt)}
                    </div>
                  </div>
                  <PriceDeltaLabel delta={delta} currency={entry.currency} />
                </div>
              );
            })}
          </div>
        )}
      </section>

      {/* Linked Invoice Scans */}
      {invoiceScans.length > 0 && (
        <section className="space-y-2.5">
          <div className="flex items-center justify-between">
            <h2 className="font-display text-base font-semibold text-[#f4f4f6]">
              Fatura Tarama Geçmişi
            </h2>
            <span className="text-xs text-[#a1a1af] tabular-nums">{invoiceScans.length} tarama</span>
          </div>
          <div className="space-y-2">
            {invoiceScans.map((scan) => (
              <div
                key={scan.id}
                className="bg-[#0f0f12] border border-[#26262e] rounded-2xl px-4 py-3 flex items-center justify-between gap-3"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <FileText className="w-4 h-4 text-[#a1a1af] shrink-0" />
                  <div className="min-w-0">
                    <div className="text-sm text-[#f4f4f6] truncate tabular-nums">
                      {scan.parsedAmountMinor !== null && scan.parsedCurrency
                        ? formatMinor(scan.parsedAmountMinor, scan.parsedCurrency)
                        : 'Fatura taraması'}
                    </div>
                    <div className="text-xs text-[#787886] tabular-nums">
                      {formatFullDate(scan.scannedAt)} ·{' '}
                      {scan.appliedAction === 'UPDATED_EXISTING' ? 'Güncelleme' : 'Yeni kayıt'}
                    </div>
                  </div>
                </div>
                <span className="text-xs text-[#a1a1af] tabular-nums">
                  %{Math.round(scan.overallConfidence * 100)}
                </span>
              </div>
            ))}
          </div>
        </section>
      )}

      {/* Delete Confirmation Modal */}
      {confirmDelete && (
        <div
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-sm flex items-center justify-center p-4"
          onClick={() => setConfirmDelete(false)}
        >
          <div
            className="w-full max-w-sm bg-[#0f0f12] border border-[#26262e] rounded-3xl p-6"
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="font-display text-lg font-semibold text-[#f4f4f6]">
              Abonelik Silinsin mi?
            </h3>
            <p className="mt-2 text-sm text-[#a1a1af]">
              {subscription.name} ve fiyat geçmişi kalıcı olarak silinecek.
            </p>
            <div className="mt-5 flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmDelete(false)}
                className="min-h-[44px] px-4 rounded-xl text-sm font-medium text-[#a1a1af] hover:text-[#f4f4f6] cursor-pointer"
              >
                İptal
              </button>
              <button
                type="button"
                onClick={() => {
                  setConfirmDelete(false);
                  onDelete();
                }}
                className="min-h-[44px] px-4 rounded-xl bg-[#ff5a36] text-black font-semibold text-sm hover:bg-[#ff6e4d] cursor-pointer"
              >
                Sil
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
