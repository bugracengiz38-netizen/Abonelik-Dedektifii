import React from 'react';
import { Filter, Plus, Search, X } from 'lucide-react';
import { ALL_CATEGORIES, Subscription, SubscriptionStatus } from '../types.ts';
import { EmptyState, SubscriptionRow } from './ui.tsx';

interface ListViewProps {
  allSubscriptions: Subscription[];
  filteredSubscriptions: Subscription[];
  activeCount: number;
  pausedCount: number;
  canceledCount: number;
  searchQuery: string;
  selectedStatusFilter: SubscriptionStatus | null;
  selectedCategoryFilter: string | null;
  todayIso: string;
  onSearchChange: (q: string) => void;
  onStatusFilterChange: (s: SubscriptionStatus | null) => void;
  onCategoryFilterChange: (c: string | null) => void;
  onSubscriptionClick: (id: string) => void;
  onAddClick: () => void;
}

export function ListView({
  allSubscriptions,
  filteredSubscriptions,
  activeCount,
  pausedCount,
  canceledCount,
  searchQuery,
  selectedStatusFilter,
  selectedCategoryFilter,
  todayIso,
  onSearchChange,
  onStatusFilterChange,
  onCategoryFilterChange,
  onSubscriptionClick,
  onAddClick,
}: ListViewProps) {
  const categoriesInUse = Array.from(new Set(allSubscriptions.map((s) => s.category)));
  const categoryOptions = categoriesInUse.length > 0 ? categoriesInUse : ALL_CATEGORIES.slice(0, 5);

  const statusTabs: Array<{ value: SubscriptionStatus | null; label: string; count: number }> = [
    { value: null, label: 'Tümü', count: allSubscriptions.length },
    { value: SubscriptionStatus.ACTIVE, label: 'Aktif', count: activeCount },
    { value: SubscriptionStatus.PAUSED, label: 'Donduruldu', count: pausedCount },
    { value: SubscriptionStatus.CANCELED, label: 'İptal Edildi', count: canceledCount },
  ];

  return (
    <div className="space-y-5">
      <div className="flex items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight text-[#f4f4f6]">
            Abonelikler
          </h1>
          <p className="mt-1 text-sm text-[#a1a1af] tabular-nums">
            {filteredSubscriptions.length} kayıt listeleniyor
          </p>
        </div>
        <button
          type="button"
          onClick={onAddClick}
          className="min-h-[44px] inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-[#22c55e] hover:bg-[#1fb355] text-black font-semibold text-sm transition-colors cursor-pointer whitespace-nowrap shrink-0"
        >
          <Plus className="w-4 h-4 stroke-[2.5]" />
          <span>Ekle</span>
        </button>
      </div>

      {/* Search */}
      <div className="relative">
        <Search className="w-4 h-4 text-[#a1a1af] absolute left-4 top-1/2 -translate-y-1/2 pointer-events-none" />
        <input
          type="search"
          value={searchQuery}
          onChange={(e) => onSearchChange(e.target.value)}
          placeholder="Abonelik ara..."
          className="w-full min-h-[48px] bg-[#0f0f12] border border-[#26262e] focus:border-[#a1a1af] rounded-2xl pl-11 pr-11 text-[#f4f4f6] placeholder:text-[#787886] focus:outline-none transition-colors"
        />
        {searchQuery && (
          <button
            type="button"
            onClick={() => onSearchChange('')}
            aria-label="Aramayı temizle"
            className="w-10 h-10 absolute right-1 top-1/2 -translate-y-1/2 rounded-xl flex items-center justify-center text-[#a1a1af] hover:text-[#f4f4f6] cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        )}
      </div>

      {/* Status Filter Bar */}
      <div className="flex gap-2 overflow-x-auto no-scrollbar pb-0.5">
        {statusTabs.map((tab) => {
          const selected = selectedStatusFilter === tab.value;
          return (
            <button
              key={tab.label}
              type="button"
              onClick={() => onStatusFilterChange(tab.value)}
              className={`min-h-[44px] px-4 py-2 rounded-xl text-sm font-medium whitespace-nowrap shrink-0 transition-colors cursor-pointer tabular-nums border ${
                selected
                  ? 'bg-[#f4f4f6] text-black border-[#f4f4f6]'
                  : 'bg-[#0f0f12] text-[#a1a1af] border-[#26262e] hover:text-[#f4f4f6]'
              }`}
            >
              {tab.label} ({tab.count})
            </button>
          );
        })}
      </div>

      {/* Category Filter Strip */}
      <div className="flex gap-2 overflow-x-auto no-scrollbar pb-0.5">
        <button
          type="button"
          onClick={() => onCategoryFilterChange(null)}
          className={`min-h-[40px] px-3.5 py-1.5 rounded-xl text-xs font-medium whitespace-nowrap shrink-0 transition-colors cursor-pointer border ${
            selectedCategoryFilter === null
              ? 'bg-[#202027] text-[#f4f4f6] border-[#787886]'
              : 'bg-transparent text-[#a1a1af] border-[#26262e] hover:text-[#f4f4f6]'
          }`}
        >
          Tüm Kategoriler
        </button>
        {categoryOptions.map((cat) => {
          const selected = selectedCategoryFilter === cat;
          return (
            <button
              key={cat}
              type="button"
              onClick={() => onCategoryFilterChange(selected ? null : cat)}
              className={`min-h-[40px] px-3.5 py-1.5 rounded-xl text-xs font-medium whitespace-nowrap shrink-0 transition-colors cursor-pointer border ${
                selected
                  ? 'bg-[#202027] text-[#f4f4f6] border-[#787886]'
                  : 'bg-transparent text-[#a1a1af] border-[#26262e] hover:text-[#f4f4f6]'
              }`}
            >
              {cat}
            </button>
          );
        })}
      </div>

      {/* Subscription Grid */}
      {filteredSubscriptions.length === 0 ? (
        <EmptyState
          icon={<Filter className="w-7 h-7" />}
          title={
            allSubscriptions.length === 0 ? 'Liste henüz boş' : 'Eşleşen abonelik bulunamadı'
          }
          subtitle={
            allSubscriptions.length === 0
              ? 'Sağ üstteki Ekle düğmesiyle yeni bir abonelik ekle.'
              : 'Farklı bir kategori, durum veya arama terimi dene.'
          }
          action={
            allSubscriptions.length === 0 ? (
              <button
                type="button"
                onClick={onAddClick}
                className="min-h-[48px] px-5 py-2.5 rounded-2xl bg-[#f4f4f6] text-black font-semibold text-sm cursor-pointer"
              >
                Abonelik Ekle
              </button>
            ) : undefined
          }
        />
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-3">
          {filteredSubscriptions.map((sub) => (
            <SubscriptionRow
              key={sub.id}
              subscription={sub}
              todayIso={todayIso}
              showStatus
              onClick={() => onSubscriptionClick(sub.id)}
            />
          ))}
        </div>
      )}
    </div>
  );
}
