import React from 'react';
import {
  Briefcase,
  Cloud,
  Dumbbell,
  Gamepad2,
  Music,
  Newspaper,
  Repeat,
  ShoppingBag,
  Sparkles,
  Tv,
} from 'lucide-react';
import {
  BILLING_CYCLE_LABELS,
  PriceDelta,
  STATUS_LABELS,
  Subscription,
  SubscriptionCategories,
  SubscriptionStatus,
} from '../types.ts';
import { daysUntilRenewal } from '../domain/billingCalculator.ts';
import {
  formatDaysRemaining,
  formatMinor,
  formatPercent,
  formatShortDate,
  formatSignedDelta,
} from '../domain/currencyFormatter.ts';

export function CategoryIcon({
  category,
  className = 'w-5 h-5',
}: {
  category: string;
  className?: string;
}) {
  switch (category) {
    case SubscriptionCategories.STREAMING:
      return <Tv className={className} />;
    case SubscriptionCategories.MUSIC:
      return <Music className={className} />;
    case SubscriptionCategories.CLOUD:
      return <Cloud className={className} />;
    case SubscriptionCategories.AI:
      return <Sparkles className={className} />;
    case SubscriptionCategories.GAMING:
      return <Gamepad2 className={className} />;
    case SubscriptionCategories.FITNESS:
      return <Dumbbell className={className} />;
    case SubscriptionCategories.PRODUCTIVITY:
      return <Briefcase className={className} />;
    case SubscriptionCategories.SHOPPING:
      return <ShoppingBag className={className} />;
    case SubscriptionCategories.NEWS:
      return <Newspaper className={className} />;
    default:
      return <Repeat className={className} />;
  }
}

export function CategoryBadge({
  category,
  highlighted = false,
  size = 'md',
}: {
  category: string;
  highlighted?: boolean;
  size?: 'md' | 'lg';
}) {
  const box = size === 'lg' ? 'w-12 h-12 rounded-2xl' : 'w-10 h-10 rounded-xl';
  const iconSize = size === 'lg' ? 'w-6 h-6' : 'w-5 h-5';
  return (
    <div
      className={`${box} shrink-0 flex items-center justify-center ${
        highlighted ? 'bg-[#0e2918] text-[#22c55e]' : 'bg-[#17171c] text-[#f4f4f6]'
      }`}
      aria-hidden="true"
    >
      <CategoryIcon category={category} className={iconSize} />
    </div>
  );
}

export function StatusLabel({ status }: { status: SubscriptionStatus }) {
  const color =
    status === SubscriptionStatus.ACTIVE
      ? 'text-[#22c55e]'
      : status === SubscriptionStatus.PAUSED
        ? 'text-[#f59e0b]'
        : 'text-[#a1a1af]';
  return <span className={`text-xs font-medium ${color}`}>{STATUS_LABELS[status]}</span>;
}

export function DaysRemainingLabel({ days }: { days: number }) {
  const color =
    days <= 2 ? 'text-[#ff5a36]' : days <= 7 ? 'text-[#f59e0b]' : 'text-[#60a5fa]';
  return (
    <span className={`text-xs font-medium tabular-nums whitespace-nowrap ${color}`}>
      {formatDaysRemaining(days)}
    </span>
  );
}

export function PriceDeltaLabel({
  delta,
  currency,
}: {
  delta: PriceDelta;
  currency: string;
}) {
  const color = delta.isIncrease
    ? 'text-[#ff5a36]'
    : delta.isDecrease
      ? 'text-[#22c55e]'
      : 'text-[#a1a1af]';
  return (
    <span className={`text-xs font-semibold tabular-nums whitespace-nowrap ${color}`}>
      {formatSignedDelta(delta.diffMinor, currency)} ({formatPercent(delta.percentChange)})
    </span>
  );
}

export function SubscriptionRow({
  subscription,
  todayIso,
  onClick,
  showStatus = false,
}: {
  subscription: Subscription;
  todayIso: string;
  onClick: () => void;
  showStatus?: boolean;
}) {
  const days = daysUntilRenewal(subscription.nextBillingDate, todayIso);
  const isActive = subscription.status === SubscriptionStatus.ACTIVE;

  return (
    <button
      type="button"
      onClick={onClick}
      className="w-full min-h-[68px] text-left bg-[#0f0f12] hover:bg-[#17171c] active:bg-[#1d1d24] border border-[#26262e] rounded-2xl px-4 py-3.5 flex items-center gap-3.5 transition-colors cursor-pointer focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#22c55e]"
    >
      <CategoryBadge
        category={subscription.category}
        highlighted={subscription.isFlaggedForSavings && isActive}
      />

      <div className="min-w-0 flex-1">
        <div className="flex items-center gap-2 min-w-0">
          <span
            className={`text-[15px] font-semibold truncate ${
              isActive ? 'text-[#f4f4f6]' : 'text-[#a1a1af]'
            }`}
          >
            {subscription.name}
          </span>
        </div>
        <div className="mt-0.5 flex flex-wrap items-center gap-x-1.5 gap-y-0.5 text-xs text-[#a1a1af]">
          <span className="truncate">{subscription.category}</span>
          <span aria-hidden="true">·</span>
          <span className="tabular-nums whitespace-nowrap">
            {formatShortDate(subscription.nextBillingDate)}
          </span>
          {showStatus && !isActive && (
            <>
              <span aria-hidden="true">·</span>
              <StatusLabel status={subscription.status} />
            </>
          )}
          {subscription.isFlaggedForSavings && isActive && (
            <>
              <span aria-hidden="true">·</span>
              <span className="text-[#22c55e] font-medium whitespace-nowrap">Tasarruf adayı</span>
            </>
          )}
        </div>
      </div>

      <div className="shrink-0 text-right flex flex-col items-end">
        <span
          className={`text-[15px] font-semibold tabular-nums whitespace-nowrap ${
            isActive ? 'text-[#f4f4f6]' : 'text-[#787886]'
          }`}
        >
          {formatMinor(subscription.amount, subscription.currency, true)}
        </span>
        <div className="mt-0.5">
          {isActive ? (
            <DaysRemainingLabel days={days} />
          ) : (
            <span className="text-xs text-[#787886] tabular-nums">
              {BILLING_CYCLE_LABELS[subscription.billingCycle].shortLabel}
            </span>
          )}
        </div>
      </div>
    </button>
  );
}

export function EmptyState({
  icon,
  title,
  subtitle,
  action,
}: {
  icon: React.ReactNode;
  title: string;
  subtitle: string;
  action?: React.ReactNode;
}) {
  return (
    <div className="bg-[#0f0f12] border border-[#26262e] rounded-3xl px-6 py-10 flex flex-col items-center text-center">
      <div className="w-14 h-14 rounded-2xl bg-[#17171c] text-[#a1a1af] flex items-center justify-center mb-4">
        {icon}
      </div>
      <h3 className="font-display text-lg font-semibold text-[#f4f4f6] text-balance">{title}</h3>
      <p className="mt-1.5 text-sm text-[#a1a1af] max-w-sm leading-relaxed">{subtitle}</p>
      {action && <div className="mt-5">{action}</div>}
    </div>
  );
}
