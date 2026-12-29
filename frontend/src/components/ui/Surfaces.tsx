import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Button } from './Button';

export function GlassCard({
  children,
  className = '',
  hover = false,
}: {
  children: React.ReactNode;
  className?: string;
  hover?: boolean;
}) {
  return (
    <div
      className={`glass-panel rounded-2xl p-5 transition-all duration-200 ${
        hover ? 'hover:-translate-y-0.5 hover:border-[var(--accent-primary)]/50' : ''
      } ${className}`}
    >
      {children}
    </div>
  );
}

export type BadgeTone = 'neutral' | 'cyan' | 'violet' | 'green' | 'amber' | 'red';

const toneClasses: Record<BadgeTone, string> = {
  neutral: 'bg-slate-500/15 text-[var(--text-secondary)] border-slate-500/30',
  cyan: 'bg-cyan-500/15 text-cyan-400 border-cyan-500/35 [data-theme=light]:text-cyan-700',
  violet: 'bg-violet-500/15 text-violet-400 border-violet-500/35 [data-theme=light]:text-violet-700',
  green: 'bg-emerald-500/15 text-emerald-400 border-emerald-500/35 shadow-[0_0_12px_rgba(16,185,129,0.18)] [data-theme=light]:text-emerald-700',
  amber: 'bg-amber-500/15 text-amber-400 border-amber-500/35 shadow-[0_0_12px_rgba(245,158,11,0.18)] [data-theme=light]:text-amber-700',
  red: 'bg-rose-500/15 text-rose-400 border-rose-500/35 shadow-[0_0_12px_rgba(244,63,94,0.18)] [data-theme=light]:text-rose-700',
};

export function Badge({
  children,
  tone = 'neutral',
  className = '',
}: {
  children: React.ReactNode;
  tone?: BadgeTone;
  className?: string;
}) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-semibold ${toneClasses[tone]} ${className}`}
    >
      {children}
    </span>
  );
}

export type StockStatusCode =
  | 'IN_STOCK'
  | 'LOW_STOCK'
  | 'OUT_OF_STOCK'
  | 'NOT_AVAILABLE_IN_LOCATION'
  | 'UNAVAILABLE';

const STOCK_STATUS_MAP: Record<StockStatusCode, { label: string; tone: BadgeTone }> = {
  IN_STOCK: { label: 'In Stock', tone: 'green' },
  LOW_STOCK: { label: 'Low Stock', tone: 'amber' },
  OUT_OF_STOCK: { label: 'Out of Stock', tone: 'red' },
  NOT_AVAILABLE_IN_LOCATION: { label: 'Not Available Here', tone: 'neutral' },
  UNAVAILABLE: { label: 'Unavailable', tone: 'neutral' },
};

export function StockBadge({ status }: { status: StockStatusCode | string }) {
  const mapped = STOCK_STATUS_MAP[status as StockStatusCode] ?? STOCK_STATUS_MAP.UNAVAILABLE;
  return (
    <Badge tone={mapped.tone}>
      <span aria-hidden="true" className="h-1.5 w-1.5 rounded-full bg-current" />
      {mapped.label}
    </Badge>
  );
}

interface StatCardProps {
  label: string;
  value: number | string;
  delta?: string;
  sparkline?: number[];
}

export function StatCard({ label, value, delta, sparkline }: StatCardProps) {
  const numericTarget = typeof value === 'number' ? value : null;
  const [displayNum, setDisplayNum] = useState<number>(numericTarget ?? 0);

  useEffect(() => {
    if (numericTarget === null) return;
    let frame = 0;
    const steps = 12;
    const timer = setInterval(() => {
      frame += 1;
      setDisplayNum(Math.round((numericTarget * frame) / steps));
      if (frame >= steps) clearInterval(timer);
    }, 16);
    return () => clearInterval(timer);
  }, [numericTarget]);

  const points = sparkline && sparkline.length > 1
    ? (() => {
        const min = Math.min(...sparkline);
        const max = Math.max(...sparkline);
        const span = max - min || 1;
        return sparkline
          .map((v, i) => `${(i / (sparkline.length - 1)) * 100},${28 - ((v - min) / span) * 24}`)
          .join(' ');
      })()
    : null;

  return (
    <GlassCard className="flex flex-col justify-between gap-3">
      <div className="flex items-start justify-between gap-3">
        <div>
          <p className="text-xs font-medium uppercase tracking-wider text-[var(--text-secondary)]">{label}</p>
          <p className="mt-1.5 font-heading text-2xl font-bold tabular-nums text-[var(--text-primary)]">
            {numericTarget !== null ? displayNum.toLocaleString() : value}
          </p>
        </div>
        {points && (
          <svg viewBox="0 0 100 32" className="h-8 w-20 shrink-0" aria-hidden="true">
            <polyline
              fill="none"
              stroke="var(--accent-primary)"
              strokeWidth="2.5"
              strokeLinecap="round"
              strokeLinejoin="round"
              points={points}
            />
          </svg>
        )}
      </div>
      {delta && <p className="text-xs font-medium text-[var(--accent-primary)]">{delta}</p>}
    </GlassCard>
  );
}

export function Skeleton({ className = 'h-4 w-full' }: { className?: string }) {
  return <div aria-hidden="true" className={`animate-pulse rounded-xl bg-slate-500/20 ${className}`} />;
}

export function EmptyState({
  title,
  description,
  actionLabel,
  onAction,
}: {
  title: string;
  description: string;
  actionLabel?: string;
  onAction?: () => void;
}) {
  return (
    <GlassCard className="flex flex-col items-center justify-center py-10 text-center">
      <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-[var(--accent-primary)]/15 text-[var(--accent-primary)]">
        <svg className="h-6 w-6" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={1.8}>
          <path strokeLinecap="round" strokeLinejoin="round" d="M20 13V6a2 2 0 00-2-2H6a2 2 0 00-2 2v7m16 0v5a2 2 0 01-2 2H6a2 2 0 01-2-2v-5m16 0h-2.586a1 1 0 00-.707.293l-2.414 2.414a1 1 0 01-.707.293h-3.172a1 1 0 01-.707-.293l-2.414-2.414A1 1 0 006.586 13H4" />
        </svg>
      </div>
      <h3 className="mt-3 text-base font-semibold text-[var(--text-primary)]">{title}</h3>
      <p className="mt-1 max-w-md text-sm text-[var(--text-secondary)]">{description}</p>
      {actionLabel && onAction && (
        <Button onClick={onAction} size="sm" className="mt-4">
          {actionLabel}
        </Button>
      )}
    </GlassCard>
  );
}

export function Pagination({
  page,
  totalPages,
  onPageChange,
}: {
  page: number;
  totalPages: number;
  onPageChange: (nextPage: number) => void;
}) {
  if (totalPages <= 1) return null;
  return (
    <div className="flex items-center justify-between gap-3 pt-2">
      <Button variant="secondary" size="sm" disabled={page <= 0} onClick={() => onPageChange(page - 1)}>
        Previous
      </Button>
      <span className="text-xs font-medium tabular-nums text-[var(--text-secondary)]">
        Page {page + 1} of {totalPages}
      </span>
      <Button variant="secondary" size="sm" disabled={page + 1 >= totalPages} onClick={() => onPageChange(page + 1)}>
        Next
      </Button>
    </div>
  );
}

export interface BreadcrumbItem {
  label: string;
  to?: string;
}

export function Breadcrumbs({ items }: { items: BreadcrumbItem[] }) {
  return (
    <nav aria-label="Breadcrumb" className="flex items-center gap-2 text-xs text-[var(--text-secondary)]">
      {items.map((item, idx) => (
        <React.Fragment key={item.label}>
          {idx > 0 && <span aria-hidden="true">/</span>}
          {item.to ? (
            <Link to={item.to} className="hover:text-[var(--accent-primary)] transition-colors">
              {item.label}
            </Link>
          ) : (
            <span className="font-semibold text-[var(--text-primary)]">{item.label}</span>
          )}
        </React.Fragment>
      ))}
    </nav>
  );
}
