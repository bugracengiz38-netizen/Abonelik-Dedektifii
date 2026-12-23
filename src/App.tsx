import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  LayoutDashboard,
  List,
  PiggyBank,
  Plus,
  ScanLine,
} from 'lucide-react';
import {
  AppTab,
  BillingCycle,
  CurrencyCode,
  InvoiceScanRecord,
  PriceHistoryEntry,
  ReminderSettings,
  STATUS_LABELS,
  Subscription,
  SubscriptionSourceType,
  SubscriptionStatus,
  SubscriptionTemplate,
} from './types.ts';
import {
  calculatePotentialSavingsByCurrency,
  calculatePriceDelta,
  calculateTotalsByCurrency,
  daysUntilRenewal,
  findOverlappingCategories,
  getTodayIso,
  getUpcomingSubscriptions,
  parseIsoDate,
} from './domain/billingCalculator.ts';
import { formatMinor, formatShortDate } from './domain/currencyFormatter.ts';
import {
  DEFAULT_REMINDER_SETTINGS,
  computeUpdatedSubscriptionWithHistory,
  createInvoiceScanRecord,
  createPriceHistoryEntry,
  createSubscriptionEntity,
  exportBackupJson,
  loadAllData,
  parseBackupJson,
  resolveInvoiceNextBilling,
  saveInvoiceScans,
  savePriceHistory,
  saveReminderSettings,
  saveSubscriptions,
} from './data/storage.ts';
import { DashboardView, PriceChangeSummary } from './components/DashboardView.tsx';
import { ListView } from './components/ListView.tsx';
import { ScanInvoiceView } from './components/ScanInvoiceView.tsx';
import { SavingsView } from './components/SavingsView.tsx';
import { DetailView } from './components/DetailView.tsx';
import { AddEditView } from './components/AddEditView.tsx';
import { OfflineNotice, PWAInstallButton } from './components/PWAInstallModal.tsx';

type OverlayRoute =
  | { type: 'none' }
  | { type: 'detail'; subscriptionId: string }
  | { type: 'add'; template?: SubscriptionTemplate | null }
  | { type: 'edit'; subscriptionId: string };

const NAV_ITEMS: Array<{ id: AppTab; label: string; icon: React.ReactNode }> = [
  { id: 'dashboard', label: 'Panel', icon: <LayoutDashboard className="w-[21px] h-[21px]" /> },
  { id: 'list', label: 'Abonelikler', icon: <List className="w-[21px] h-[21px]" /> },
  { id: 'scan', label: 'Fatura Tara', icon: <ScanLine className="w-[21px] h-[21px]" /> },
  { id: 'savings', label: 'Tasarruf', icon: <PiggyBank className="w-[21px] h-[21px]" /> },
];

function getInitialNotificationPermission(): NotificationPermission | 'unsupported' {
  if (typeof window === 'undefined' || !('Notification' in window)) {
    return 'unsupported';
  }
  return Notification.permission;
}

export default function App() {
  const [subscriptions, setSubscriptions] = useState<Subscription[]>([]);
  const [priceHistory, setPriceHistory] = useState<PriceHistoryEntry[]>([]);
  const [invoiceScans, setInvoiceScans] = useState<InvoiceScanRecord[]>([]);
  const [reminderSettings, setReminderSettings] = useState<ReminderSettings>(
    DEFAULT_REMINDER_SETTINGS
  );
  const [hydrated, setHydrated] = useState(false);

  const [activeTab, setActiveTab] = useState<AppTab>('dashboard');
  const [overlay, setOverlay] = useState<OverlayRoute>({ type: 'none' });

  const [searchQuery, setSearchQuery] = useState('');
  const [selectedCategoryFilter, setSelectedCategoryFilter] = useState<string | null>(null);
  const [selectedStatusFilter, setSelectedStatusFilter] = useState<SubscriptionStatus | null>(null);

  const [notificationPermission, setNotificationPermission] = useState<
    NotificationPermission | 'unsupported'
  >(getInitialNotificationPermission);

  const [toast, setToast] = useState<string | null>(null);
  const toastTimerRef = useRef<number | null>(null);

  const notify = useCallback((message: string) => {
    setToast(message);
    if (toastTimerRef.current !== null) {
      window.clearTimeout(toastTimerRef.current);
    }
    toastTimerRef.current = window.setTimeout(() => {
      setToast(null);
      toastTimerRef.current = null;
    }, 3200);
  }, []);

  useEffect(() => {
    const loaded = loadAllData();
    setSubscriptions(loaded.subscriptions);
    setPriceHistory(loaded.priceHistory);
    setInvoiceScans(loaded.invoiceScans);
    setReminderSettings(loaded.reminderSettings);
    setHydrated(true);
    return () => {
      if (toastTimerRef.current !== null) window.clearTimeout(toastTimerRef.current);
    };
  }, []);

  useEffect(() => {
    if (!hydrated) return;
    saveSubscriptions(subscriptions);
  }, [subscriptions, hydrated]);

  useEffect(() => {
    if (!hydrated) return;
    savePriceHistory(priceHistory);
  }, [priceHistory, hydrated]);

  useEffect(() => {
    if (!hydrated) return;
    saveInvoiceScans(invoiceScans);
  }, [invoiceScans, hydrated]);

  useEffect(() => {
    if (!hydrated) return;
    saveReminderSettings(reminderSettings);
  }, [reminderSettings, hydrated]);

  const todayIso = getTodayIso();

  const sortSubscriptions = (list: Subscription[]) =>
    [...list].sort(
      (a, b) => a.nextBillingDate.localeCompare(b.nextBillingDate) || a.name.localeCompare(b.name, 'tr')
    );

  const activeCount = useMemo(
    () => subscriptions.filter((s) => s.status === SubscriptionStatus.ACTIVE).length,
    [subscriptions]
  );
  const pausedCount = useMemo(
    () => subscriptions.filter((s) => s.status === SubscriptionStatus.PAUSED).length,
    [subscriptions]
  );
  const canceledCount = useMemo(
    () => subscriptions.filter((s) => s.status === SubscriptionStatus.CANCELED).length,
    [subscriptions]
  );

  const totalsByCurrency = useMemo(
    () => calculateTotalsByCurrency(subscriptions),
    [subscriptions]
  );

  const selectedDisplayCurrency: CurrencyCode = useMemo(() => {
    if (totalsByCurrency.some((t) => t.currency === reminderSettings.primaryCurrency)) {
      return reminderSettings.primaryCurrency;
    }
    return totalsByCurrency[0]?.currency ?? reminderSettings.primaryCurrency;
  }, [totalsByCurrency, reminderSettings.primaryCurrency]);

  const upcoming7Days = useMemo(
    () => getUpcomingSubscriptions(subscriptions, todayIso, 7),
    [subscriptions, todayIso]
  );

  const savingsByCurrency = useMemo(
    () => calculatePotentialSavingsByCurrency(subscriptions),
    [subscriptions]
  );

  const overlappingCategories = useMemo(
    () => findOverlappingCategories(subscriptions),
    [subscriptions]
  );

  const filteredSubscriptions = useMemo(() => {
    const q = searchQuery.trim().toLocaleLowerCase('tr-TR');
    return subscriptions.filter((sub) => {
      const matchCat = !selectedCategoryFilter || sub.category === selectedCategoryFilter;
      const matchStatus = !selectedStatusFilter || sub.status === selectedStatusFilter;
      const matchQuery =
        !q ||
        sub.name.toLocaleLowerCase('tr-TR').includes(q) ||
        sub.category.toLocaleLowerCase('tr-TR').includes(q);
      return matchCat && matchStatus && matchQuery;
    });
  }, [subscriptions, searchQuery, selectedCategoryFilter, selectedStatusFilter]);

  const latestPriceChange: PriceChangeSummary | null = useMemo(() => {
    const latest = priceHistory[0];
    if (!latest) return null;
    const sub = subscriptions.find((s) => s.id === latest.subscriptionId);
    if (!sub) return null;
    return {
      subscriptionId: sub.id,
      subscriptionName: sub.name,
      entry: latest,
      delta: calculatePriceDelta(latest.oldAmount, latest.newAmount),
    };
  }, [priceHistory, subscriptions]);

  // --- Actions ---
  const navigateTab = (tab: AppTab) => {
    setActiveTab(tab);
    setOverlay({ type: 'none' });
    window.scrollTo({ top: 0, behavior: 'auto' });
  };

  const openDetail = (id: string) => {
    setOverlay({ type: 'detail', subscriptionId: id });
    window.scrollTo({ top: 0, behavior: 'auto' });
  };

  const openAdd = (template?: SubscriptionTemplate) => {
    setOverlay({ type: 'add', template: template ?? null });
    window.scrollTo({ top: 0, behavior: 'auto' });
  };

  const openEdit = (sub: Subscription) => {
    setOverlay({ type: 'edit', subscriptionId: sub.id });
    window.scrollTo({ top: 0, behavior: 'auto' });
  };

  const handleSaveForm = (formData: {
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
  }) => {
    if (overlay.type === 'edit') {
      const existing = subscriptions.find((s) => s.id === overlay.subscriptionId);
      if (existing) {
        const { updated, historyEntry } = computeUpdatedSubscriptionWithHistory(existing, formData);
        setSubscriptions((prev) =>
          sortSubscriptions(prev.map((s) => (s.id === existing.id ? updated : s)))
        );
        if (historyEntry) {
          setPriceHistory((prev) => [historyEntry, ...prev]);
        }
        notify(`${updated.name} güncellendi.`);
        setOverlay({ type: 'detail', subscriptionId: updated.id });
        return;
      }
    }

    const created = createSubscriptionEntity({
      ...formData,
      sourceType: SubscriptionSourceType.MANUAL,
    });
    setSubscriptions((prev) => sortSubscriptions([...prev, created]));
    notify(`${created.name} eklendi.`);
    setOverlay({ type: 'none' });
  };

  const handleStatusChange = (id: string, status: SubscriptionStatus) => {
    setSubscriptions((prev) =>
      prev.map((s) => (s.id === id ? { ...s, status, updatedAtEpochMillis: Date.now() } : s))
    );
    notify(`Durum: ${STATUS_LABELS[status]}`);
  };

  const handleToggleSavingsFlag = (id: string, flagged: boolean) => {
    setSubscriptions((prev) =>
      prev.map((s) =>
        s.id === id ? { ...s, isFlaggedForSavings: flagged, updatedAtEpochMillis: Date.now() } : s
      )
    );
  };

  const handleDelete = (id: string) => {
    setSubscriptions((prev) => prev.filter((s) => s.id !== id));
    setPriceHistory((prev) => prev.filter((h) => h.subscriptionId !== id));
    notify('Abonelik silindi.');
    setOverlay({ type: 'none' });
  };

  const handleConfirmInvoiceCreate = (payload: {
    name: string;
    category: string;
    amountMinor: number;
    currency: CurrencyCode;
    billingCycle: BillingCycle;
    invoiceDate: string;
    note: string | null;
    rawText: string;
    overallConfidence: number;
  }) => {
    const nextBillingDate = resolveInvoiceNextBilling(payload.invoiceDate, payload.billingCycle);
    const created: Subscription = {
      id:
        typeof crypto !== 'undefined' && crypto.randomUUID
          ? crypto.randomUUID()
          : `${Date.now()}-${Math.random().toString(36).slice(2)}`,
      name: payload.name.trim(),
      category: payload.category,
      amount: payload.amountMinor,
      currency: payload.currency,
      billingCycle: payload.billingCycle,
      startDate: payload.invoiceDate,
      nextBillingDate,
      anchorDay: parseIsoDate(payload.invoiceDate).day,
      status: SubscriptionStatus.ACTIVE,
      sourceType: SubscriptionSourceType.INVOICE_OCR,
      note: payload.note,
      reminderDaysBefore: null,
      isFlaggedForSavings: false,
      updatedAtEpochMillis: Date.now(),
    };
    const scanRecord = createInvoiceScanRecord({
      linkedSubscriptionId: created.id,
      rawText: payload.rawText,
      parsedServiceName: created.name,
      parsedAmountMinor: payload.amountMinor,
      parsedCurrency: payload.currency,
      parsedBillingDate: payload.invoiceDate,
      overallConfidence: payload.overallConfidence,
      appliedAction: 'CREATED_NEW',
    });

    setSubscriptions((prev) => sortSubscriptions([...prev, created]));
    setInvoiceScans((prev) => [scanRecord, ...prev]);
    notify(`${created.name} fatura üzerinden eklendi.`);
    openDetail(created.id);
  };

  const handleConfirmInvoiceUpdate = (payload: {
    existingSubscriptionId: string;
    newAmountMinor: number;
    currency: CurrencyCode;
    billingCycle: BillingCycle;
    invoiceDate: string;
    note: string | null;
    rawText: string;
    overallConfidence: number;
  }) => {
    const existing = subscriptions.find((s) => s.id === payload.existingSubscriptionId);
    if (!existing) {
      notify('Eşleşen abonelik bulunamadı.');
      return;
    }

    const nextBillingDate = resolveInvoiceNextBilling(payload.invoiceDate, payload.billingCycle);
    const updated: Subscription = {
      ...existing,
      amount: payload.newAmountMinor,
      currency: payload.currency,
      billingCycle: payload.billingCycle,
      anchorDay: parseIsoDate(payload.invoiceDate).day,
      nextBillingDate,
      status: SubscriptionStatus.ACTIVE,
      sourceType: SubscriptionSourceType.INVOICE_OCR,
      note: payload.note ?? existing.note,
      updatedAtEpochMillis: Date.now(),
    };

    const scanRecord = createInvoiceScanRecord({
      linkedSubscriptionId: existing.id,
      rawText: payload.rawText,
      parsedServiceName: existing.name,
      parsedAmountMinor: payload.newAmountMinor,
      parsedCurrency: payload.currency,
      parsedBillingDate: payload.invoiceDate,
      overallConfidence: payload.overallConfidence,
      appliedAction: 'UPDATED_EXISTING',
    });

    setSubscriptions((prev) =>
      sortSubscriptions(prev.map((s) => (s.id === existing.id ? updated : s)))
    );
    setInvoiceScans((prev) => [scanRecord, ...prev]);

    if (existing.currency === payload.currency && existing.amount !== payload.newAmountMinor) {
      const historyEntry = createPriceHistoryEntry({
        subscriptionId: existing.id,
        oldAmount: existing.amount,
        newAmount: payload.newAmountMinor,
        currency: payload.currency,
        changedAt: payload.invoiceDate,
      });
      setPriceHistory((prev) => [historyEntry, ...prev]);
    }

    notify(`${existing.name} güncellendi ve tarama kaydedildi.`);
    openDetail(existing.id);
  };

  const handleRequestNotificationPermission = async () => {
    if (typeof window === 'undefined' || !('Notification' in window)) {
      setNotificationPermission('unsupported');
      return;
    }
    try {
      const result = await Notification.requestPermission();
      setNotificationPermission(result);
      if (result === 'granted') {
        notify('Bildirim izni etkinleştirildi.');
      }
    } catch {
      setNotificationPermission('unsupported');
    }
  };

  const handleRunCheckNow = () => {
    const now = Date.now();
    setReminderSettings((prev) => ({ ...prev, lastCheckEpochMillis: now }));

    const due = subscriptions.filter((sub) => {
      if (sub.status !== SubscriptionStatus.ACTIVE) return false;
      const daysBefore = sub.reminderDaysBefore ?? reminderSettings.daysBefore;
      const remaining = daysUntilRenewal(sub.nextBillingDate, todayIso);
      return remaining >= 0 && remaining <= daysBefore;
    });

    if (
      reminderSettings.enabled &&
      typeof window !== 'undefined' &&
      'Notification' in window &&
      Notification.permission === 'granted' &&
      due.length > 0
    ) {
      due.forEach((sub) => {
        const remaining = daysUntilRenewal(sub.nextBillingDate, todayIso);
        const dayText =
          remaining === 0
            ? 'bugün yenileniyor'
            : remaining === 1
              ? 'yarın yenileniyor'
              : `${remaining} gün sonra yenileniyor`;
        try {
          new Notification(`${sub.name} ${dayText}`, {
            body: `Tahmini tutar: ${formatMinor(sub.amount, sub.currency)} · ${formatShortDate(sub.nextBillingDate)}`,
            icon: '/pwa-192x192.png',
          });
        } catch {
          // Ignore notification constructor failures on restricted mobile contexts
        }
      });
    }

    if (due.length === 0) {
      notify('Kontrol tamamlandı — yaklaşan ödeme yok.');
    } else {
      notify(`${due.length} yaklaşan abonelik bulundu.`);
    }
  };

  const handleExportBackup = () => {
    exportBackupJson({ subscriptions, priceHistory, invoiceScans, reminderSettings });
    notify('Yedek dosyası indirildi.');
  };

  const handleImportBackup = async (file: File) => {
    try {
      const text = await file.text();
      const parsed = parseBackupJson(text);
      if (!parsed) {
        notify('Geçersiz yedek dosyası.');
        return;
      }
      setSubscriptions(sortSubscriptions(parsed.subscriptions));
      setPriceHistory(parsed.priceHistory);
      setInvoiceScans(parsed.invoiceScans);
      setReminderSettings(parsed.reminderSettings);
      notify(`${parsed.subscriptions.length} abonelik geri yüklendi.`);
    } catch {
      notify('Yedek dosyası okunamadı.');
    }
  };

  // --- Content Resolution ---
  const renderMainContent = () => {
    if (overlay.type === 'add') {
      return (
        <AddEditView
          editingSubscription={null}
          initialTemplate={overlay.template}
          onSave={handleSaveForm}
          onBack={() => setOverlay({ type: 'none' })}
        />
      );
    }

    if (overlay.type === 'edit') {
      const sub = subscriptions.find((s) => s.id === overlay.subscriptionId) ?? null;
      if (!sub) {
        return null;
      }
      return (
        <AddEditView
          editingSubscription={sub}
          onSave={handleSaveForm}
          onBack={() => setOverlay({ type: 'detail', subscriptionId: sub.id })}
        />
      );
    }

    if (overlay.type === 'detail') {
      const sub = subscriptions.find((s) => s.id === overlay.subscriptionId);
      if (!sub) {
        return (
          <div className="py-12 text-center text-sm text-[#a1a1af]">
            Abonelik bulunamadı.
          </div>
        );
      }
      return (
        <DetailView
          subscription={sub}
          priceHistory={priceHistory.filter((h) => h.subscriptionId === sub.id)}
          invoiceScans={invoiceScans.filter((sc) => sc.linkedSubscriptionId === sub.id)}
          todayIso={todayIso}
          onBack={() => setOverlay({ type: 'none' })}
          onEdit={openEdit}
          onStatusChange={(st) => handleStatusChange(sub.id, st)}
          onToggleSavingsFlag={(flag) => handleToggleSavingsFlag(sub.id, flag)}
          onDelete={() => handleDelete(sub.id)}
        />
      );
    }

    switch (activeTab) {
      case 'dashboard':
        return (
          <DashboardView
            allSubscriptions={subscriptions}
            activeCount={activeCount}
            pausedCount={pausedCount}
            canceledCount={canceledCount}
            totalsByCurrency={totalsByCurrency}
            selectedDisplayCurrency={selectedDisplayCurrency}
            upcoming7Days={upcoming7Days}
            latestPriceChange={latestPriceChange}
            savingsByCurrency={savingsByCurrency}
            todayIso={todayIso}
            onSelectCurrency={(code) =>
              setReminderSettings((prev) => ({ ...prev, primaryCurrency: code }))
            }
            onAddClick={openAdd}
            onSubscriptionClick={openDetail}
            onViewAllClick={() => navigateTab('list')}
            onOpenSavingsClick={() => navigateTab('savings')}
          />
        );
      case 'list':
        return (
          <ListView
            allSubscriptions={subscriptions}
            filteredSubscriptions={filteredSubscriptions}
            activeCount={activeCount}
            pausedCount={pausedCount}
            canceledCount={canceledCount}
            searchQuery={searchQuery}
            selectedStatusFilter={selectedStatusFilter}
            selectedCategoryFilter={selectedCategoryFilter}
            todayIso={todayIso}
            onSearchChange={setSearchQuery}
            onStatusFilterChange={setSelectedStatusFilter}
            onCategoryFilterChange={setSelectedCategoryFilter}
            onSubscriptionClick={openDetail}
            onAddClick={() => openAdd()}
          />
        );
      case 'scan':
        return (
          <ScanInvoiceView
            existingSubscriptions={subscriptions}
            onOpenManualFallback={() => openAdd()}
            onConfirmCreate={handleConfirmInvoiceCreate}
            onConfirmUpdate={handleConfirmInvoiceUpdate}
            onNotify={notify}
          />
        );
      case 'savings':
        return (
          <SavingsView
            allSubscriptions={subscriptions}
            savingsByCurrency={savingsByCurrency}
            overlappingCategories={overlappingCategories}
            reminderSettings={reminderSettings}
            notificationPermission={notificationPermission}
            onRequestNotificationPermission={() => {
              void handleRequestNotificationPermission();
            }}
            onToggleReminders={(enabled) =>
              setReminderSettings((prev) => ({ ...prev, enabled }))
            }
            onSelectDaysBefore={(daysBefore) =>
              setReminderSettings((prev) => ({ ...prev, daysBefore }))
            }
            onRunCheckNow={handleRunCheckNow}
            onToggleSavingsFlag={handleToggleSavingsFlag}
            onSubscriptionClick={openDetail}
            onExportBackup={handleExportBackup}
            onImportBackup={(f) => {
              void handleImportBackup(f);
            }}
          />
        );
    }
  };

  return (
    <div className="min-h-screen bg-black text-[#f4f4f6] flex">
      {/* Desktop Left Sidebar */}
      <aside className="hidden md:flex md:flex-col md:w-60 lg:w-64 shrink-0 bg-[#0f0f12] border-r border-[#26262e] sticky top-0 h-screen p-5">
        <button
          type="button"
          onClick={() => navigateTab('dashboard')}
          className="flex items-center gap-3 text-left cursor-pointer group"
        >
          <img
            src="/pwa-192x192.png"
            alt="Abonelik Dedektifi"
            className="w-9 h-9 rounded-xl shrink-0"
          />
          <span className="font-display text-base font-semibold text-[#f4f4f6] whitespace-nowrap">
            Abonelik Dedektifi
          </span>
        </button>

        <nav className="mt-8 space-y-1 flex-1" aria-label="Ana menü">
          {NAV_ITEMS.map((item) => {
            const active = overlay.type === 'none' && activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => navigateTab(item.id)}
                className={`w-full min-h-[44px] px-3.5 py-2.5 rounded-xl flex items-center gap-3 text-sm font-medium transition-colors cursor-pointer whitespace-nowrap ${
                  active
                    ? 'bg-[#f4f4f6] text-black font-semibold'
                    : 'text-[#a1a1af] hover:text-[#f4f4f6] hover:bg-[#17171c]'
                }`}
              >
                {item.icon}
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>

        <div className="space-y-2.5 pt-4 border-t border-[#26262e]">
          <button
            type="button"
            onClick={() => openAdd()}
            className="w-full min-h-[44px] px-4 rounded-xl bg-[#22c55e] hover:bg-[#1fb355] text-black font-semibold text-sm flex items-center justify-center gap-2 transition-colors cursor-pointer whitespace-nowrap"
          >
            <Plus className="w-4 h-4 stroke-[2.5]" />
            <span>Abonelik Ekle</span>
          </button>
          <PWAInstallButton variant="button" />
        </div>
      </aside>

      {/* Main Column */}
      <div className="flex-1 min-w-0 flex flex-col min-h-screen">
        {/* Mobile Compact Top Header (iPhone Safari Safe Area) */}
        <header className="md:hidden sticky top-0 z-30 bg-black/85 backdrop-blur-md border-b border-[#26262e] pt-safe">
          <div className="h-12 px-4 flex items-center justify-between gap-3">
            <button
              type="button"
              onClick={() => navigateTab('dashboard')}
              className="flex items-center gap-2.5 min-w-0 cursor-pointer"
            >
              <img
                src="/pwa-192x192.png"
                alt="Abonelik Dedektifi"
                className="w-7 h-7 rounded-lg shrink-0"
              />
              <span className="font-display text-[15px] font-semibold text-[#f4f4f6] truncate whitespace-nowrap">
                Abonelik Dedektifi
              </span>
            </button>
            <PWAInstallButton variant="button" />
          </div>
        </header>

        {/* Scrollable Content */}
        <main className="flex-1 w-full max-w-5xl mx-auto px-4 sm:px-6 lg:px-10 pt-5 md:pt-8 pb-nav-safe md:pb-12">
          {renderMainContent()}
        </main>
      </div>

      {/* Mobile Fixed Bottom Tab Bar (Thumb Zone) */}
      <nav
        aria-label="Alt menü"
        className="md:hidden fixed bottom-0 left-0 right-0 z-40 bg-[#0f0f12]/92 backdrop-blur-md border-t border-[#26262e] pb-safe"
      >
        <div className="grid grid-cols-4 h-[60px] items-center">
          {NAV_ITEMS.map((item) => {
            const active = overlay.type === 'none' && activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => navigateTab(item.id)}
                className={`h-full min-h-[48px] flex flex-col items-center justify-center gap-1 transition-colors cursor-pointer ${
                  active ? 'text-[#22c55e]' : 'text-[#a1a1af] hover:text-[#f4f4f6]'
                }`}
              >
                {item.icon}
                <span className="text-[11px] font-medium tracking-tight leading-none whitespace-nowrap">
                  {item.label}
                </span>
              </button>
            );
          })}
        </div>
      </nav>

      {/* Toast Feedback */}
      {toast && (
        <div
          role="status"
          aria-live="polite"
          className="fixed bottom-[calc(4.75rem+env(safe-area-inset-bottom))] md:bottom-6 left-1/2 -translate-x-1/2 z-50 max-w-[90vw] bg-[#17171c] border border-[#26262e] text-[#f4f4f6] px-4 py-2.5 rounded-2xl text-sm font-medium shadow-2xl whitespace-nowrap truncate"
        >
          {toast}
        </div>
      )}

      <OfflineNotice />
    </div>
  );
}
