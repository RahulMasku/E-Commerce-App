import { useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { useTheme } from '../../context/ThemeContext';
import { Breadcrumbs } from '../../components/ui/Surfaces';
import { CommandPalette } from '../../components/ui/CommandPalette';
import { BrandLogo } from '../../components/BrandLogo';

const sidebarLinks = [
  { to: '/admin', label: 'Dashboard', end: true },
  { to: '/admin/orders', label: 'Customers', end: false },
  { to: '/admin/catalog', label: 'Products', end: false },
  { to: '/admin/catalog?tab=categories', label: 'Categories', end: false },
  { to: '/admin/inventory', label: 'Inventory', end: false },
  { to: '/admin/delivery', label: 'Locations', end: false },
  { to: '/admin/orders?tab=orders', label: 'Orders', end: false },
];

export function AdminLayout() {
  const { user, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const [collapsed, setCollapsed] = useState(false);
  const [paletteOpen, setPaletteOpen] = useState(false);
  const location = useLocation();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/admin/login');
  };

  const currentSegment = location.pathname.replace('/admin', '').replace('/', '') || 'dashboard';
  const labelMap: Record<string, string> = {
    dashboard: 'Dashboard',
    catalog: 'Products & Categories',
    inventory: 'Inventory',
    orders: 'Customers & Orders',
    delivery: 'Locations & Delivery',
  };

  return (
    <div className="min-h-screen text-[var(--text-primary)]">
      <CommandPalette open={paletteOpen} onOpenChange={setPaletteOpen} />

      <header className="sticky top-0 z-40 glass-panel border-x-0 border-t-0">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-3 sm:px-6">
          <div className="flex items-center gap-3">
            <Link to="/admin">
              <BrandLogo />
            </Link>
            <span className="rounded-full bg-[#163832] px-2.5 py-0.5 text-[10px] font-semibold uppercase tracking-wider text-[#DAF1DE]">
              Admin Portal
            </span>
          </div>
          <div className="flex items-center gap-2.5">
            <Link
              to="/"
              className="rounded-full border border-[var(--border-subtle)] px-3 py-1.5 text-xs font-medium text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
            >
              Storefront ↗
            </Link>
            <button
              type="button"
              onClick={handleLogout}
              className="rounded-full border border-[var(--border-subtle)] px-3 py-1.5 text-xs font-medium text-rose-500 hover:bg-rose-500/10 cursor-pointer"
            >
              Logout
            </button>
          </div>
        </div>
      </header>

      <div className="mx-auto flex max-w-7xl flex-col lg:flex-row gap-6 px-4 py-6 sm:px-6">

      {/* Collapsible Left Sidebar */}
      <aside
        className={`solid-panel rounded-2xl p-3 transition-all duration-200 shrink-0 ${
          collapsed ? 'lg:w-16' : 'lg:w-56'
        }`}
      >
        <div className="flex items-center justify-between px-2 pb-3 border-b border-[var(--border-subtle)]">
          {!collapsed && (
            <span className="font-heading text-sm font-bold uppercase tracking-wider text-[var(--accent-primary)]">
              Admin Control
            </span>
          )}
          <button
            type="button"
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            onClick={() => setCollapsed(!collapsed)}
            className="rounded-lg p-1.5 text-xs text-[var(--text-secondary)] hover:bg-[var(--bg-solid-hover)] cursor-pointer"
          >
            {collapsed ? '»' : '«'}
          </button>
        </div>

        <nav aria-label="Admin sidebar" className="mt-3 flex flex-wrap lg:flex-col gap-1">
          {sidebarLinks.map((item) => (
            <NavLink
              key={item.label}
              to={item.to}
              end={item.end}
              className={({ isActive }) =>
                `flex items-center gap-2.5 rounded-xl px-3 py-2 text-xs font-medium transition-colors ${
                  isActive
                    ? 'accent-gradient text-white shadow-xs'
                    : 'text-[var(--text-secondary)] hover:bg-[var(--bg-solid-hover)] hover:text-[var(--text-primary)]'
                }`
              }
            >
              <span className="h-1.5 w-1.5 rounded-full bg-current shrink-0" aria-hidden="true" />
              {!collapsed && <span>{item.label}</span>}
            </NavLink>
          ))}
        </nav>
      </aside>

      {/* Main Admin Workspace */}
      <div className="flex-1 min-w-0 space-y-5">
        <div className="glass-panel rounded-2xl px-5 py-3.5 flex flex-wrap items-center justify-between gap-3">
          <div className="space-y-1">
            <Breadcrumbs
              items={[
                { label: 'Admin', to: '/admin' },
                { label: labelMap[currentSegment] ?? 'Overview' },
              ]}
            />
            <h1 className="text-xl font-bold text-[var(--text-primary)]">Admin Console</h1>
          </div>

          <div className="flex items-center gap-2.5">
            <button
              type="button"
              onClick={() => setPaletteOpen(true)}
              className="rounded-xl solid-panel px-3 py-1.5 text-xs font-medium text-[var(--text-secondary)] hover:border-[var(--accent-primary)] cursor-pointer"
            >
              ⌘K Search
            </button>
            <button
              type="button"
              onClick={toggleTheme}
              className="rounded-xl solid-panel px-3 py-1.5 text-xs font-medium text-[var(--text-secondary)] hover:text-[var(--text-primary)] cursor-pointer"
            >
              {theme === 'dark' ? '☀ Light' : '☾ Dark'}
            </button>
            <span className="rounded-xl border border-[var(--border-subtle)] bg-[var(--accent-primary)]/10 px-3 py-1.5 text-xs font-semibold text-[var(--accent-primary)]">
              {user?.email ?? 'Admin'}
            </span>
          </div>
        </div>

        <Outlet />
      </div>
      </div>
    </div>
  );
}
