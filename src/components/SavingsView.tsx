import React, { useRef } from 'react';
import {
  Bell,
  BellOff,
  Check,
  Download,
  Layers,
  PiggyBank,
  Upload,
} from 'lucide-react';
import {
  CurrencyLoad,
  ReminderSettings,
  Subscription,
  SubscriptionStatus,
} from '../types.ts';
import { monthlyEquivalentMinor } from '../domain/billingCalculator.ts';
import { formatDateTime, formatMinor } from '../domain/currencyFormatter.ts';
import { EmptyState } from './ui.tsx';
import { PWAInstallButton } from './PWAInstallModal.tsx';

interface SavingsViewProps {
  allSubscriptions: Subscription[];
  savingsByCurrency: CurrencyLoad[];
  overlappingCategories: Array<{ category: string; items: Subscription[] }>;
  reminderSettings: ReminderSettings;
  notificationPermission: NotificationPermission | 'unsupported';
  onRequestNotificationPermission: () => void;
  onToggleReminders: (enabled: boolean) => void;
  onSelectDaysBefore: (days: number) => void;
  onRunCheckNow: () => void;
  onToggleSavingsFlag: (id: string, flagged: boolean) => void;
  onSubscriptionClick: (id: string) => void;
  onExportBackup: () => void;
  onImportBackup: (file: File) => void;
}

export function SavingsView({
  allSubscriptions,
  savingsByCurrency,
  overlappingCategories,
  reminderSettings,
  notificationPermission,
  onRequestNotificationPermission,
  onToggleReminders,
  onSelectDaysBefore,
  onRunCheckNow,
  onToggleSavingsFlag,
  onSubscriptionClick,
  onExportBackup,
  onImportBackup,
}: SavingsViewProps) {
  const importInputRef = useRef<HTMLInputElement>(null);
  const activeSubs = allSubscriptions.filter((s) => s.status === SubscriptionStatus.ACTIVE);
  const overlappingSet = new Set(overlappingCategories.map((c) => c.category));
  const flaggedCount = activeSubs.filter((s) => s.isFlaggedForSavings).length;

  return (
    <div className="space-y-5 max-w-4xl">
      <div>
        <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight text-[#f4f4f6]">
          Hatırlatıcı & Tasarruf
        </h1>
        <p className="mt-1 text-sm text-[#a1a1af]">
          Yenileme bildirimlerini, çakışan kategorileri ve veri yedeğini yönet
        </p>
      </div>

      {/* Top Grid: Savings Card + Reminder Controls */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 items-stretch">
        {/* Potential Savings Card */}
        <section
          className={`rounded-3xl p-5 sm:p-6 border flex flex-col justify-between ${
            savingsByCurrency.length > 0
              ? 'bg-[#0e2918] border-[#22c55e]/35'
              : 'bg-[#0f0f12] border-[#26262e]'
          }`}
        >
          <div className="flex items-center gap-2 text-sm font-semibold text-[#22c55e]">
            <PiggyBank className="w-5 h-5" />
            <span>Tahmini Tasarruf Potansiyeli</span>
          </div>

          <div className="mt-4">
            {savingsByCurrency.length === 0 ? (
              <>
                <div className="font-display text-4xl font-bold text-[#f4f4f6] tabular-nums">
                  0,00 ₺
                </div>
                <p className="mt-2 text-xs text-[#a1a1af]">
                  Aşağıdaki listeden kullanmadığın veya çakışan abonelikleri işaretle.
                </p>
              </>
            ) : (
              <div className="space-y-3">
                {savingsByCurrency.map((saving) => (
                  <div
                    key={saving.currency}
                    className="flex items-end justify-between gap-4"
                  >
                    <div>
                      <div className="font-display text-3xl font-bold text-[#f4f4f6] tabular-nums">
                        {formatMinor(saving.monthlyTotalMinor, saving.currency, true)}
                      </div>
                      <div className="text-xs text-[#a1a1af] tabular-nums">
                        Aylık ({saving.activeCount} abonelik)
                      </div>
                    </div>
                    <div className="text-right">
                      <div className="font-display text-xl font-bold text-[#22c55e] tabular-nums">
                        {formatMinor(saving.yearlyTotalMinor, saving.currency, true)}
                      </div>
                      <div className="text-xs text-[#22c55e]">Yıllık tasarruf</div>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </section>

        {/* Reminder Settings Card */}
        <section className="bg-[#0f0f12] border border-[#26262e] rounded-3xl p-5 sm:p-6 space-y-4">
          <div className="flex items-center justify-between gap-3">
            <div className="flex items-center gap-3 min-w-0">
              {reminderSettings.enabled ? (
                <Bell className="w-5 h-5 text-[#22c55e] shrink-0" />
              ) : (
                <BellOff className="w-5 h-5 text-[#787886] shrink-0" />
              )}
              <div className="min-w-0">
                <div className="text-sm font-semibold text-[#f4f4f6]">
                  Yenileme Bildirimi
                </div>
                <div className="text-xs text-[#a1a1af]">
                  Uygulama kontrolünde yaklaşan ödemeleri bildir
                </div>
              </div>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={reminderSettings.enabled}
              onClick={() => onToggleReminders(!reminderSettings.enabled)}
              className={`w-12 h-7 rounded-full shrink-0 p-1 transition-colors cursor-pointer flex items-center ${
                reminderSettings.enabled ? 'bg-[#22c55e] justify-end' : 'bg-[#202027] justify-start'
              }`}
            >
              <span
                className={`w-5 h-5 rounded-full ${
                  reminderSettings.enabled ? 'bg-black' : 'bg-[#a1a1af]'
                }`}
              />
            </button>
          </div>

          <div>
            <span className="block text-xs font-medium text-[#a1a1af] mb-2">
              Kaç gün önce hatırlatılsın?
            </span>
            <div className="grid grid-cols-3 gap-2">
              {[1, 2, 3].map((days) => {
                const selected = reminderSettings.daysBefore === days;
                return (
                  <button
                    key={days}
                    type="button"
                    onClick={() => onSelectDaysBefore(days)}
                    className={`min-h-[44px] rounded-xl border text-xs font-semibold transition-colors cursor-pointer ${
                      selected
                        ? 'bg-[#f4f4f6] text-black border-[#f4f4f6]'
                        : 'bg-[#17171c] text-[#a1a1af] border-[#26262e] hover:text-[#f4f4f6]'
                    }`}
                  >
                    {days} gün önce
                  </button>
                );
              })}
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
            <span className="text-xs text-[#787886] tabular-nums">
              {reminderSettings.lastCheckEpochMillis > 0
                ? `Son kontrol: ${formatDateTime(reminderSettings.lastCheckEpochMillis)}`
                : 'Son kontrol: Bekleniyor'}
            </span>
            <button
              type="button"
              onClick={onRunCheckNow}
              className="min-h-[44px] px-4 rounded-xl bg-[#17171c] hover:bg-[#202027] border border-[#26262e] text-xs font-semibold text-[#f4f4f6] cursor-pointer"
            >
              Şimdi Kontrol Et
            </button>
          </div>
        </section>
      </div>

      {/* Browser Notification Permission Notice */}
      {notificationPermission !== 'granted' && (
        <section className="bg-[#2a1e09] border border-[#f59e0b]/40 rounded-2xl p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-start gap-3">
            <BellOff className="w-5 h-5 text-[#f59e0b] shrink-0 mt-0.5" />
            <div>
              <h3 className="text-sm font-semibold text-[#f59e0b]">
                {notificationPermission === 'unsupported'
                  ? 'Bu Safari sekmesinde bildirimler kapalı'
                  : 'Bildirim izni kapalı'}
              </h3>
              <p className="text-xs text-[#f4f4f6]/90 mt-0.5 leading-relaxed">
                {notificationPermission === 'unsupported'
                  ? "iPhone'da web bildirimleri için uygulamayı Safari Paylaş menüsünden Ana Ekrana Ekle."
                  : 'Yenileme tarihlerinden önce uyarı almak için tarayıcı bildirim izni ver.'}
              </p>
            </div>
          </div>
          {notificationPermission === 'default' && (
            <button
              type="button"
              onClick={onRequestNotificationPermission}
              className="min-h-[44px] px-4 rounded-xl bg-[#f59e0b] text-black text-xs font-semibold shrink-0 cursor-pointer"
            >
              İzin Ver
            </button>
          )}
        </section>
      )}

      {/* Overlapping Categories */}
      {overlappingCategories.length > 0 && (
        <section className="space-y-2.5">
          <h2 className="font-display text-base font-semibold text-[#f4f4f6]">
            Çakışan Kategoriler
          </h2>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            {overlappingCategories.map(({ category, items }) => (
              <div
                key={category}
                className="bg-[#0f0f12] border border-[#f59e0b]/35 rounded-2xl p-4 flex items-start gap-3"
              >
                <Layers className="w-5 h-5 text-[#f59e0b] shrink-0 mt-0.5" />
                <div>
                  <div className="text-sm font-semibold text-[#f4f4f6]">
                    {category} ({items.length} aktif abonelik)
                  </div>
                  <div className="text-xs text-[#a1a1af] mt-0.5">
                    {items.map((i) => i.name).join(', ')}
                  </div>
                </div>
              </div>
            ))}
          </div>
        </section>
      )}

      {/* Flag Unused Subscriptions */}
      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="font-display text-base font-semibold text-[#f4f4f6]">
            Kullanılmayanları İşaretle
          </h2>
          <span className="text-xs text-[#a1a1af] tabular-nums">{flaggedCount} seçili</span>
        </div>

        {activeSubs.length === 0 ? (
          <EmptyState
            icon={<PiggyBank className="w-7 h-7" />}
            title="Aktif abonelik yok"
            subtitle="Aktif abonelik eklediğinde kullanmadıklarını işaretleyerek yıllık tasarruf hesabını görebilirsin."
          />
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5">
            {activeSubs.map((sub) => {
              const monthlyEq = monthlyEquivalentMinor(sub.amount, sub.billingCycle);
              const isOverlapping = overlappingSet.has(sub.category);
              return (
                <div
                  key={sub.id}
                  className={`rounded-2xl border p-3 flex items-center gap-3 transition-colors ${
                    sub.isFlaggedForSavings
                      ? 'bg-[#0e2918]/70 border-[#22c55e]/45'
                      : 'bg-[#0f0f12] border-[#26262e]'
                  }`}
                >
                  <button
                    type="button"
                    role="checkbox"
                    aria-checked={sub.isFlaggedForSavings}
                    aria-label={`${sub.name} tasarruf adayı`}
                    onClick={() => onToggleSavingsFlag(sub.id, !sub.isFlaggedForSavings)}
                    className={`w-11 h-11 rounded-xl flex items-center justify-center shrink-0 cursor-pointer transition-colors ${
                      sub.isFlaggedForSavings
                        ? 'bg-[#22c55e] text-black'
                        : 'bg-[#17171c] border border-[#26262e] text-transparent hover:border-[#a1a1af]'
                    }`}
                  >
                    <Check className="w-5 h-5 stroke-[2.5]" />
                  </button>

                  <button
                    type="button"
                    onClick={() => onSubscriptionClick(sub.id)}
                    className="flex-1 min-w-0 text-left cursor-pointer"
                  >
                    <div className="text-sm font-semibold text-[#f4f4f6] truncate">
                      {sub.name}
                    </div>
                    <div className="text-xs text-[#a1a1af] flex items-center gap-1.5 mt-0.5">
                      <span className="truncate">{sub.category}</span>
                      {isOverlapping && (
                        <>
                          <span aria-hidden="true">·</span>
                          <span className="text-[#f59e0b] font-medium whitespace-nowrap">
                            Çakışma
                          </span>
                        </>
                      )}
                    </div>
                  </button>

                  <div className="text-right shrink-0 pr-1">
                    <div
                      className={`text-sm font-semibold tabular-nums ${
                        sub.isFlaggedForSavings ? 'text-[#22c55e]' : 'text-[#f4f4f6]'
                      }`}
                    >
                      {formatMinor(monthlyEq, sub.currency, true)}
                    </div>
                    <div className="text-xs text-[#787886]">/ay</div>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </section>

      {/* Local Data Backup & iPhone Home Screen Install */}
      <section className="space-y-3 pt-2">
        <h2 className="font-display text-base font-semibold text-[#f4f4f6]">
          Veri Yedeği & Kurulum
        </h2>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <button
            type="button"
            onClick={onExportBackup}
            className="min-h-[52px] rounded-2xl bg-[#0f0f12] hover:bg-[#17171c] border border-[#26262e] px-4 py-3 flex items-center gap-3 text-left transition-colors cursor-pointer"
          >
            <Download className="w-5 h-5 text-[#22c55e] shrink-0" />
            <div>
              <div className="text-sm font-semibold text-[#f4f4f6]">Yedek İndir (JSON)</div>
              <div className="text-xs text-[#a1a1af]">Tüm kayıtları dosyaya aktar</div>
            </div>
          </button>

          <button
            type="button"
            onClick={() => importInputRef.current?.click()}
            className="min-h-[52px] rounded-2xl bg-[#0f0f12] hover:bg-[#17171c] border border-[#26262e] px-4 py-3 flex items-center gap-3 text-left transition-colors cursor-pointer"
          >
            <Upload className="w-5 h-5 text-[#60a5fa] shrink-0" />
            <div>
              <div className="text-sm font-semibold text-[#f4f4f6]">Yedek Geri Yükle</div>
              <div className="text-xs text-[#a1a1af]">Önceki JSON dosyasını içe aktar</div>
            </div>
          </button>
          <input
            ref={importInputRef}
            type="file"
            accept="application/json,.json"
            className="hidden"
            onChange={(e) => {
              const f = e.target.files?.[0];
              if (f) onImportBackup(f);
              e.target.value = '';
            }}
          />
        </div>

        <PWAInstallButton variant="card" />
      </section>
    </div>
  );
}
