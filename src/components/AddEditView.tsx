import React, { useMemo, useState } from 'react';
import { ArrowLeft, CalendarClock, Check } from 'lucide-react';
import {
  ALL_CATEGORIES,
  BILLING_CYCLE_LABELS,
  BillingCycle,
  CurrencyCode,
  STATUS_LABELS,
  SUPPORTED_CURRENCIES,
  Subscription,
  SubscriptionStatus,
  SubscriptionTemplate,
} from '../types.ts';
import { DEFAULT_TEMPLATES } from '../data/templates.ts';
import { computeNextBillingDate, getTodayIso, parseIsoDate } from '../domain/billingCalculator.ts';
import {
  formatFullDate,
  formatMinor,
  minorToInputString,
  parseAmountInputToMinor,
} from '../domain/currencyFormatter.ts';

interface AddEditViewProps {
  editingSubscription: Subscription | null;
  initialTemplate?: SubscriptionTemplate | null;
  onSave: (data: {
    name: string;
    category: string;
    amount: number;
    currency: CurrencyCode;
    billingCycle: BillingCycle;
    startDate: string;
    status: SubscriptionStatus;
    note: string | null;
    reminderDaysBefore: number | null;
    isFlaggedForSavings: boolean;
  }) => void;
  onBack: () => void;
}

export function AddEditView({
  editingSubscription,
  initialTemplate,
  onSave,
  onBack,
}: AddEditViewProps) {
  const isEditing = Boolean(editingSubscription);

  const [name, setName] = useState(editingSubscription?.name ?? initialTemplate?.name ?? '');
  const [category, setCategory] = useState(
    editingSubscription?.category ?? initialTemplate?.category ?? ALL_CATEGORIES[0]
  );
  const [amountInput, setAmountInput] = useState(
    editingSubscription
      ? minorToInputString(editingSubscription.amount)
      : initialTemplate
        ? minorToInputString(initialTemplate.suggestedAmountMinor)
        : ''
  );
  const [currency, setCurrency] = useState<CurrencyCode>(
    editingSubscription?.currency ?? initialTemplate?.currency ?? 'TRY'
  );
  const [billingCycle, setBillingCycle] = useState<BillingCycle>(
    editingSubscription?.billingCycle ?? initialTemplate?.billingCycle ?? BillingCycle.MONTHLY
  );
  const [startDate, setStartDate] = useState(editingSubscription?.startDate ?? getTodayIso());
  const [status, setStatus] = useState<SubscriptionStatus>(
    editingSubscription?.status ?? SubscriptionStatus.ACTIVE
  );
  const [reminderDaysBefore, setReminderDaysBefore] = useState<number | null>(
    editingSubscription?.reminderDaysBefore ?? null
  );
  const [note, setNote] = useState(editingSubscription?.note ?? '');
  const [nameError, setNameError] = useState<string | null>(null);
  const [amountError, setAmountError] = useState<string | null>(null);

  const nextBillingPreview = useMemo(
    () => computeNextBillingDate(startDate, billingCycle),
    [startDate, billingCycle]
  );
  const startDay = parseIsoDate(startDate).day;
  const isMonthEnd = startDay >= 29;

  const applyTemplate = (t: SubscriptionTemplate) => {
    setName(t.name);
    setCategory(t.category);
    setAmountInput(minorToInputString(t.suggestedAmountMinor));
    setCurrency(t.currency);
    setBillingCycle(t.billingCycle);
    setNameError(null);
    setAmountError(null);
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = name.trim();
    const minor = parseAmountInputToMinor(amountInput);

    let hasErr = false;
    if (!trimmed) {
      setNameError('Abonelik adı gerekli.');
      hasErr = true;
    }
    if (minor === null || minor <= 0) {
      setAmountError('Geçerli bir tutar girin (ör. 189,99).');
      hasErr = true;
    }
    if (hasErr || minor === null) return;

    onSave({
      name: trimmed,
      category,
      amount: minor,
      currency,
      billingCycle,
      startDate,
      status,
      note: note.trim() || null,
      reminderDaysBefore,
      isFlaggedForSavings: editingSubscription?.isFlaggedForSavings ?? false,
    });
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-5 max-w-2xl">
      <div className="flex items-center gap-3">
        <button
          type="button"
          onClick={onBack}
          aria-label="Geri"
          className="min-h-[44px] min-w-[44px] -ml-2 rounded-xl flex items-center justify-center text-[#f4f4f6] hover:bg-[#17171c] cursor-pointer"
        >
          <ArrowLeft className="w-5 h-5" />
        </button>
        <h1 className="font-display text-xl sm:text-2xl font-semibold text-[#f4f4f6]">
          {isEditing ? 'Aboneliği Düzenle' : 'Yeni Abonelik'}
        </h1>
      </div>

      {/* Quick Templates */}
      {!isEditing && (
        <section className="space-y-2.5">
          <h2 className="text-xs font-medium text-[#a1a1af]">Hızlı Şablonlar</h2>
          <div className="flex gap-2 overflow-x-auto no-scrollbar pb-1">
            {DEFAULT_TEMPLATES.map((t) => {
              const selected = name.trim().toLowerCase() === t.name.toLowerCase();
              return (
                <button
                  key={t.id}
                  type="button"
                  onClick={() => applyTemplate(t)}
                  className={`min-h-[56px] px-3.5 py-2.5 rounded-2xl border text-left shrink-0 transition-colors cursor-pointer ${
                    selected
                      ? 'bg-[#0e2918] border-[#22c55e]/60'
                      : 'bg-[#0f0f12] border-[#26262e] hover:bg-[#17171c]'
                  }`}
                >
                  <div
                    className={`text-sm font-semibold whitespace-nowrap ${
                      selected ? 'text-[#22c55e]' : 'text-[#f4f4f6]'
                    }`}
                  >
                    {t.name}
                  </div>
                  <div className="text-xs text-[#a1a1af] tabular-nums whitespace-nowrap">
                    {formatMinor(t.suggestedAmountMinor, t.currency, true)}
                  </div>
                </button>
              );
            })}
          </div>
        </section>
      )}

      {/* Name & Category */}
      <section className="bg-[#0f0f12] border border-[#26262e] rounded-3xl p-4 sm:p-5 space-y-4">
        <div>
          <label htmlFor="sub-name" className="block text-xs font-medium text-[#a1a1af] mb-1.5">
            Abonelik Adı
          </label>
          <input
            id="sub-name"
            type="text"
            value={name}
            onChange={(e) => {
              setName(e.target.value);
              setNameError(null);
            }}
            placeholder="Örn: Netflix, Spotify, iCloud+"
            className={`w-full min-h-[48px] bg-[#17171c] border rounded-xl px-3.5 text-[#f4f4f6] placeholder:text-[#787886] focus:outline-none ${
              nameError ? 'border-[#ff5a36]' : 'border-[#26262e] focus:border-[#f4f4f6]'
            }`}
          />
          {nameError && <p className="mt-1 text-xs text-[#ff5a36]">{nameError}</p>}
        </div>

        <div>
          <label htmlFor="sub-cat" className="block text-xs font-medium text-[#a1a1af] mb-1.5">
            Kategori
          </label>
          <select
            id="sub-cat"
            value={category}
            onChange={(e) => setCategory(e.target.value)}
            className="w-full min-h-[48px] bg-[#17171c] border border-[#26262e] focus:border-[#f4f4f6] rounded-xl px-3.5 text-[#f4f4f6] focus:outline-none"
          >
            {ALL_CATEGORIES.map((cat) => (
              <option key={cat} value={cat}>
                {cat}
              </option>
            ))}
          </select>
        </div>
      </section>

      {/* Amount, Currency & Billing Cycle */}
      <section className="bg-[#0f0f12] border border-[#26262e] rounded-3xl p-4 sm:p-5 space-y-4">
        <div>
          <label htmlFor="sub-amount" className="block text-xs font-medium text-[#a1a1af] mb-1.5">
            Tutar
          </label>
          <div className="relative">
            <input
              id="sub-amount"
              type="text"
              inputMode="decimal"
              value={amountInput}
              onChange={(e) => {
                setAmountInput(e.target.value);
                setAmountError(null);
              }}
              placeholder="189,99"
              className={`w-full min-h-[48px] bg-[#17171c] border rounded-xl pl-3.5 pr-10 text-[#f4f4f6] tabular-nums placeholder:text-[#787886] focus:outline-none ${
                amountError ? 'border-[#ff5a36]' : 'border-[#26262e] focus:border-[#f4f4f6]'
              }`}
            />
            <span className="absolute right-3.5 top-1/2 -translate-y-1/2 text-base font-medium text-[#a1a1af] pointer-events-none">
              {SUPPORTED_CURRENCIES.find((c) => c.code === currency)?.symbol}
            </span>
          </div>
          {amountError && <p className="mt-1 text-xs text-[#ff5a36]">{amountError}</p>}
        </div>

        <div>
          <span className="block text-xs font-medium text-[#a1a1af] mb-1.5">Para Birimi</span>
          <div className="grid grid-cols-4 gap-2">
            {SUPPORTED_CURRENCIES.map((curr) => {
              const selected = currency === curr.code;
              return (
                <button
                  key={curr.code}
                  type="button"
                  onClick={() => setCurrency(curr.code)}
                  className={`min-h-[44px] rounded-xl border text-xs font-semibold transition-colors cursor-pointer ${
                    selected
                      ? 'bg-[#f4f4f6] text-black border-[#f4f4f6]'
                      : 'bg-[#17171c] text-[#a1a1af] border-[#26262e] hover:text-[#f4f4f6]'
                  }`}
                >
                  {curr.symbol} {curr.code}
                </button>
              );
            })}
          </div>
        </div>

        <div>
          <span className="block text-xs font-medium text-[#a1a1af] mb-1.5">Fatura Döngüsü</span>
          <div className="grid grid-cols-2 gap-2">
            {[BillingCycle.MONTHLY, BillingCycle.YEARLY].map((cycle) => {
              const selected = billingCycle === cycle;
              return (
                <button
                  key={cycle}
                  type="button"
                  onClick={() => setBillingCycle(cycle)}
                  className={`min-h-[48px] rounded-xl border text-sm font-semibold transition-colors cursor-pointer ${
                    selected
                      ? 'bg-[#0e2918] text-[#22c55e] border-[#22c55e]'
                      : 'bg-[#17171c] text-[#a1a1af] border-[#26262e] hover:text-[#f4f4f6]'
                  }`}
                >
                  {BILLING_CYCLE_LABELS[cycle].label}
                </button>
              );
            })}
          </div>
        </div>
      </section>

      {/* Start Date + Auto Next Billing Preview */}
      <section className="bg-[#0f0f12] border border-[#26262e] rounded-3xl p-4 sm:p-5 space-y-3">
        <div>
          <label htmlFor="sub-date" className="block text-xs font-medium text-[#a1a1af] mb-1.5">
            Başlangıç / İlk Ödeme Tarihi
          </label>
          <input
            id="sub-date"
            type="date"
            value={startDate}
            onChange={(e) => {
              if (e.target.value) setStartDate(e.target.value);
            }}
            className="w-full min-h-[48px] bg-[#17171c] border border-[#26262e] focus:border-[#f4f4f6] rounded-xl px-3.5 text-[#f4f4f6] tabular-nums focus:outline-none"
          />
        </div>

        <div className="bg-[#17171c] rounded-xl px-3.5 py-3 flex items-start gap-2.5">
          <CalendarClock className="w-4 h-4 text-[#22c55e] shrink-0 mt-0.5" />
          <div className="text-xs leading-relaxed">
            <div className="font-semibold text-[#f4f4f6] tabular-nums">
              Sonraki Yenileme: {formatFullDate(nextBillingPreview)}
            </div>
            {isMonthEnd && (
              <p className="text-[#a1a1af] mt-0.5">
                Kısa aylarda (ör. Şubat) son güne otomatik uyarlanır, sonraki ay {startDay}. güne döner.
              </p>
            )}
          </div>
        </div>
      </section>

      {/* Status (edit mode) + Reminder + Note */}
      <section className="bg-[#0f0f12] border border-[#26262e] rounded-3xl p-4 sm:p-5 space-y-4">
        {isEditing && (
          <div>
            <span className="block text-xs font-medium text-[#a1a1af] mb-1.5">Durum</span>
            <div className="grid grid-cols-3 gap-2">
              {Object.values(SubscriptionStatus).map((st) => {
                const selected = status === st;
                return (
                  <button
                    key={st}
                    type="button"
                    onClick={() => setStatus(st)}
                    className={`min-h-[44px] rounded-xl border text-xs font-semibold transition-colors cursor-pointer ${
                      selected
                        ? 'bg-[#f4f4f6] text-black border-[#f4f4f6]'
                        : 'bg-[#17171c] text-[#a1a1af] border-[#26262e] hover:text-[#f4f4f6]'
                    }`}
                  >
                    {STATUS_LABELS[st]}
                  </button>
                );
              })}
            </div>
          </div>
        )}

        <div>
          <span className="block text-xs font-medium text-[#a1a1af] mb-1.5">
            Bildirim Zamanı (Bu Abonelik İçin)
          </span>
          <div className="grid grid-cols-4 gap-2">
            {[
              { value: null, label: 'Genel' },
              { value: 1, label: '1 gün' },
              { value: 2, label: '2 gün' },
              { value: 3, label: '3 gün' },
            ].map((opt) => {
              const selected = reminderDaysBefore === opt.value;
              return (
                <button
                  key={opt.label}
                  type="button"
                  onClick={() => setReminderDaysBefore(opt.value)}
                  className={`min-h-[44px] rounded-xl border text-xs font-semibold transition-colors cursor-pointer ${
                    selected
                      ? 'bg-[#202027] text-[#f4f4f6] border-[#787886]'
                      : 'bg-[#17171c] text-[#a1a1af] border-[#26262e] hover:text-[#f4f4f6]'
                  }`}
                >
                  {opt.label}
                </button>
              );
            })}
          </div>
        </div>

        <div>
          <label htmlFor="sub-note" className="block text-xs font-medium text-[#a1a1af] mb-1.5">
            Not (İsteğe bağlı)
          </label>
          <textarea
            id="sub-note"
            rows={3}
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="İptal bağlantısı, aile planı detayı vb."
            className="w-full bg-[#17171c] border border-[#26262e] focus:border-[#f4f4f6] rounded-xl px-3.5 py-2.5 text-[#f4f4f6] placeholder:text-[#787886] focus:outline-none resize-y"
          />
        </div>
      </section>

      <button
        type="submit"
        className="w-full min-h-[52px] rounded-2xl bg-[#f4f4f6] hover:bg-white text-black font-semibold text-base inline-flex items-center justify-center gap-2 transition-colors cursor-pointer"
      >
        <Check className="w-5 h-5 stroke-[2.5]" />
        <span>{isEditing ? 'Güncelle' : 'Kaydet'}</span>
      </button>
    </form>
  );
}
