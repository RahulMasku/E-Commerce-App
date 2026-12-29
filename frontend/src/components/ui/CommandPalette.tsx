import React, { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { useTheme } from '../../context/ThemeContext';

interface PaletteItem {
  id: string;
  label: string;
  group: string;
  shortcut?: string;
  action: () => void;
}

export function CommandPalette({
  open,
  onOpenChange,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
}) {
  const { isAdmin, isAuthenticated } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const navigate = useNavigate();
  const [query, setQuery] = useState('');
  const [activeIdx, setActiveIdx] = useState(0);
  const [showHelp, setShowHelp] = useState(false);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setShowHelp(false);
        onOpenChange(!open);
        return;
      }
      const target = e.target as HTMLElement | null;
      const isTyping =
        target &&
        (target.tagName === 'INPUT' ||
          target.tagName === 'TEXTAREA' ||
          target.tagName === 'SELECT' ||
          target.isContentEditable);

      if (!isTyping && e.key === '?') {
        e.preventDefault();
        onOpenChange(false);
        setShowHelp((prev) => !prev);
      } else if (e.key === 'Escape') {
        onOpenChange(false);
        setShowHelp(false);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onOpenChange]);

  const items = useMemo<PaletteItem[]>(() => {
    const go = (path: string) => () => {
      navigate(path);
      onOpenChange(false);
    };

    const base: PaletteItem[] = [
      {
        id: 'theme',
        label: `Switch to ${theme === 'dark' ? 'Light' : 'Dark'} Theme`,
        group: 'Preferences',
        action: () => {
          toggleTheme();
          onOpenChange(false);
        },
      },
      {
        id: 'shortcuts',
        label: 'Show Keyboard Shortcuts',
        group: 'Preferences',
        shortcut: '?',
        action: () => {
          onOpenChange(false);
          setShowHelp(true);
        },
      },
    ];

    if (isAdmin) {
      return [
        { id: 'adm-dash', label: 'Admin Dashboard', group: 'Admin Navigation', action: go('/admin') },
        { id: 'adm-cat', label: 'Manage Products & Categories', group: 'Admin Navigation', action: go('/admin/catalog') },
        { id: 'adm-inv', label: 'Manage Inventory & Stock', group: 'Admin Navigation', action: go('/admin/inventory') },
        { id: 'adm-ord', label: 'Manage Orders & Customers', group: 'Admin Navigation', action: go('/admin/orders') },
        { id: 'adm-del', label: 'Manage Locations & Delivery Fees', group: 'Admin Navigation', action: go('/admin/delivery') },
        { id: 'adm-new-prod', label: 'Quick Action: New Product', group: 'Quick Actions', action: go('/admin/catalog') },
        { id: 'adm-adj-stock', label: 'Quick Action: Adjust Stock', group: 'Quick Actions', action: go('/admin/inventory') },
        ...base,
      ];
    }

    const customerItems: PaletteItem[] = [
      { id: 'cust-home', label: 'Browse Catalog', group: 'Customer Navigation', action: go('/') },
      {
        id: 'cust-cart',
        label: 'Open Shopping Cart',
        group: 'Customer Navigation',
        action: go(isAuthenticated ? '/cart' : '/login'),
      },
      {
        id: 'cust-orders',
        label: 'View My Orders',
        group: 'Customer Navigation',
        action: go(isAuthenticated ? '/orders' : '/login'),
      },
      {
        id: 'cust-addr',
        label: 'Manage Profile & Addresses',
        group: 'Customer Navigation',
        action: go(isAuthenticated ? '/profile' : '/login'),
      },
    ];

    if (query.trim().length > 0) {
      customerItems.unshift({
        id: 'search-catalog',
        label: `Search products for "${query.trim()}"`,
        group: 'Search',
        action: go(`/?q=${encodeURIComponent(query.trim())}`),
      });
    }

    return [...customerItems, ...base];
  }, [isAdmin, isAuthenticated, navigate, onOpenChange, query, theme, toggleTheme]);

  const filtered = items.filter((it) => it.label.toLowerCase().includes(query.toLowerCase()));

  useEffect(() => {
    setActiveIdx(0);
  }, [query, open]);

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setActiveIdx((prev) => (filtered.length ? (prev + 1) % filtered.length : 0));
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setActiveIdx((prev) => (filtered.length ? (prev - 1 + filtered.length) % filtered.length : 0));
    } else if (e.key === 'Enter' && filtered[activeIdx]) {
      e.preventDefault();
      filtered[activeIdx].action();
    }
  };

  return (
    <>
      {open && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Command palette"
          className="fixed inset-0 z-50 flex items-start justify-center bg-slate-950/70 pt-20 p-4 backdrop-blur-xs"
          onClick={() => onOpenChange(false)}
        >
          <div
            className="w-full max-w-xl rounded-2xl glass-panel p-3 shadow-2xl animate-ui-enter"
            onClick={(e) => e.stopPropagation()}
            onKeyDown={handleKeyDown}
          >
            <div className="flex items-center gap-2 border-b border-[var(--border-subtle)] px-2 pb-2.5">
              <span className="text-xs font-semibold text-[var(--accent-primary)]">⌘K</span>
              <input
                type="search"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder={isAdmin ? 'Jump to admin page, search, or run quick action...' : 'Search products or jump to cart, orders, addresses...'}
                autoFocus
                className="flex-1 bg-transparent text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none"
              />
              <button
                type="button"
                onClick={() => onOpenChange(false)}
                className="rounded-lg px-2 py-0.5 text-xs text-[var(--text-muted)] hover:text-[var(--text-primary)]"
              >
                ESC
              </button>
            </div>
            <ul className="mt-2 max-h-72 overflow-y-auto space-y-1">
              {filtered.length === 0 ? (
                <li className="px-3 py-6 text-center text-xs text-[var(--text-muted)]">No matching commands</li>
              ) : (
                filtered.map((item, idx) => (
                  <li key={item.id}>
                    <button
                      type="button"
                      onClick={item.action}
                      className={`flex w-full items-center justify-between rounded-xl px-3 py-2 text-left text-sm transition-colors cursor-pointer ${
                        idx === activeIdx
                          ? 'bg-[var(--accent-primary)]/20 text-[var(--accent-primary)]'
                          : 'text-[var(--text-primary)] hover:bg-[var(--bg-solid-hover)]'
                      }`}
                    >
                      <span>{item.label}</span>
                      <span className="text-[11px] text-[var(--text-muted)]">
                        {item.shortcut ?? item.group}
                      </span>
                    </button>
                  </li>
                ))
              )}
            </ul>
          </div>
        </div>
      )}

      {showHelp && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Keyboard shortcuts"
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 p-4 backdrop-blur-xs"
          onClick={() => setShowHelp(false)}
        >
          <div
            className="w-full max-w-md rounded-2xl glass-panel p-6 shadow-2xl animate-ui-enter"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between border-b border-[var(--border-subtle)] pb-3">
              <h3 className="text-base font-semibold text-[var(--text-primary)]">Keyboard Shortcuts</h3>
              <button type="button" onClick={() => setShowHelp(false)} className="text-sm text-[var(--text-secondary)]">
                ✕
              </button>
            </div>
            <dl className="mt-4 space-y-2.5 text-sm">
              <div className="flex justify-between">
                <dt className="text-[var(--text-secondary)]">Open Command Palette</dt>
                <dd className="rounded-lg solid-panel px-2 py-0.5 text-xs font-mono">Ctrl / Cmd + K</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-[var(--text-secondary)]">Navigate Results</dt>
                <dd className="rounded-lg solid-panel px-2 py-0.5 text-xs font-mono">↑ / ↓ / Enter</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-[var(--text-secondary)]">Show This Help</dt>
                <dd className="rounded-lg solid-panel px-2 py-0.5 text-xs font-mono">?</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-[var(--text-secondary)]">Close Modal / Drawer</dt>
                <dd className="rounded-lg solid-panel px-2 py-0.5 text-xs font-mono">Esc</dd>
              </div>
            </dl>
          </div>
        </div>
      )}
    </>
  );
}
