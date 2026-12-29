import React, { useState } from 'react';
import { EmptyState, Pagination, Skeleton } from './Surfaces';

export interface DataColumn<T> {
  key: string;
  header: string;
  sortable?: boolean;
  filterable?: boolean;
  align?: 'left' | 'right';
  render: (row: T) => React.ReactNode;
}

interface DataTableProps<T> {
  rows: T[];
  columns: DataColumn<T>[];
  getRowId: (row: T) => string;
  loading?: boolean;
  emptyTitle?: string;
  emptyDescription?: string;
  sortKey?: string;
  sortDir?: 'asc' | 'desc';
  onSortChange?: (key: string) => void;
  columnFilters?: Record<string, string>;
  onColumnFilterChange?: (key: string, value: string) => void;
  page?: number;
  totalPages?: number;
  onPageChange?: (page: number) => void;
  selectable?: boolean;
  selectedIds?: string[];
  onSelectionChange?: (ids: string[]) => void;
  rowActions?: (row: T) => React.ReactNode;
}

export function DataTable<T>({
  rows,
  columns,
  getRowId,
  loading = false,
  emptyTitle = 'No records found',
  emptyDescription = 'Try adjusting your filters or create a new item.',
  sortKey,
  sortDir = 'asc',
  onSortChange,
  columnFilters,
  onColumnFilterChange,
  page = 0,
  totalPages = 1,
  onPageChange,
  selectable = false,
  selectedIds = [],
  onSelectionChange,
  rowActions,
}: DataTableProps<T>) {
  const [localSelected, setLocalSelected] = useState<string[]>([]);
  const activeSelected = onSelectionChange ? selectedIds : localSelected;
  const setSelected = onSelectionChange ?? setLocalSelected;

  const allSelected = rows.length > 0 && rows.every((r) => activeSelected.includes(getRowId(r)));

  const toggleAll = () => {
    if (allSelected) {
      setSelected([]);
    } else {
      setSelected(rows.map(getRowId));
    }
  };

  const toggleRow = (id: string) => {
    setSelected(
      activeSelected.includes(id)
        ? activeSelected.filter((x) => x !== id)
        : [...activeSelected, id]
    );
  };

  if (loading) {
    return (
      <div className="solid-panel rounded-2xl p-4 space-y-3">
        <Skeleton className="h-9 w-full" />
        <Skeleton className="h-11 w-full" />
        <Skeleton className="h-11 w-full" />
        <Skeleton className="h-11 w-full" />
      </div>
    );
  }

  if (rows.length === 0) {
    return <EmptyState title={emptyTitle} description={emptyDescription} />;
  }

  return (
    <div className="space-y-3">
      <div className="solid-panel overflow-hidden rounded-2xl shadow-sm">
        <div className="max-h-[540px] overflow-auto">
          <table className="w-full border-collapse text-left text-sm">
            <thead className="sticky top-0 z-10 bg-[var(--bg-elevated)] border-b border-[var(--border-subtle)] text-xs uppercase tracking-wider text-[var(--text-secondary)]">
              <tr>
                {selectable && (
                  <th className="w-10 px-4 py-3">
                    <input
                      type="checkbox"
                      aria-label="Select all rows"
                      checked={allSelected}
                      onChange={toggleAll}
                      className="h-4 w-4 accent-[var(--accent-primary)]"
                    />
                  </th>
                )}
                {columns.map((col) => (
                  <th key={col.key} className={`px-4 py-3 font-semibold ${col.align === 'right' ? 'text-right' : ''}`}>
                    {col.sortable && onSortChange ? (
                      <button
                        type="button"
                        onClick={() => onSortChange(col.key)}
                        className="inline-flex items-center gap-1 hover:text-[var(--text-primary)] cursor-pointer"
                      >
                        <span>{col.header}</span>
                        {sortKey === col.key && <span>{sortDir === 'asc' ? '▲' : '▼'}</span>}
                      </button>
                    ) : (
                      col.header
                    )}
                    {col.filterable && onColumnFilterChange && (
                      <input
                        type="text"
                        value={columnFilters?.[col.key] ?? ''}
                        onChange={(e) => onColumnFilterChange(col.key, e.target.value)}
                        placeholder={`Filter ${col.header.toLowerCase()}...`}
                        className="mt-1.5 block w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-canvas)] px-2 py-1 text-xs font-normal normal-case text-[var(--text-primary)] focus:outline-none focus:ring-1 focus:ring-[var(--accent-primary)]"
                      />
                    )}
                  </th>
                ))}
                {rowActions && <th className="px-4 py-3 text-right font-semibold">Actions</th>}
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--border-subtle)]">
              {rows.map((row) => {
                const id = getRowId(row);
                const checked = activeSelected.includes(id);
                return (
                  <tr
                    key={id}
                    className={`transition-colors hover:bg-[var(--bg-solid-hover)] ${
                      checked ? 'bg-[var(--accent-primary)]/10' : ''
                    }`}
                  >
                    {selectable && (
                      <td className="px-4 py-3">
                        <input
                          type="checkbox"
                          aria-label={`Select row ${id}`}
                          checked={checked}
                          onChange={() => toggleRow(id)}
                          className="h-4 w-4 accent-[var(--accent-primary)]"
                        />
                      </td>
                    )}
                    {columns.map((col) => (
                      <td key={col.key} className={`px-4 py-3 text-[var(--text-primary)] ${col.align === 'right' ? 'text-right tabular-nums' : ''}`}>
                        {col.render(row)}
                      </td>
                    ))}
                    {rowActions && <td className="px-4 py-3 text-right">{rowActions(row)}</td>}
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>

      {onPageChange && (
        <Pagination page={page} totalPages={totalPages} onPageChange={onPageChange} />
      )}
    </div>
  );
}
