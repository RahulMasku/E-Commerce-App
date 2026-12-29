import { useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import { cartApi, notificationApi } from '../api/services';
import { CommandPalette } from './ui/CommandPalette';
import { BrandLogo } from './BrandLogo';
import { StoreChatbot } from './StoreChatbot';

export function Layout() {
  const { user, isAuthenticated, isAdmin, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [paletteOpen, setPaletteOpen] = useState(false);
  const [headerSearch, setHeaderSearch] = useState('');
  const navigate = useNavigate();
  const location = useLocation();
  const activeView = new URLSearchParams(location.search).get('view') ?? '';
  const isHomeRoot = location.pathname === '/' && activeView === '' && !location.search.includes('q=');

  const { data: cart } = useQuery({
    queryKey: ['cart'],
    queryFn: cartApi.getCart,
    enabled: isAuthenticated && !isAdmin,
  });

  const { data: notificationsPage } = useQuery({
    queryKey: ['notifications'],
    queryFn: () => notificationApi.getMyNotifications(0, 30),
    enabled: isAuthenticated && !isAdmin,
    refetchInterval: 15_000,
    retry: false,
  });

  const unreadNotifications = notificationsPage?.content?.filter((n) => !n.isRead).length ?? 0;

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  const handleHeaderSearch = (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = headerSearch.trim();
    navigate(trimmed ? `/?q=${encodeURIComponent(trimmed)}` : '/');
  };

  return (
    <div className="min-h-screen flex flex-col text-[var(--text-primary)] pb-16 md:pb-0">
      <CommandPalette open={paletteOpen} onOpenChange={setPaletteOpen} />

      {/* Main Header — Liquid Glass */}
      <header className="sticky top-0 z-40 glass-panel border-x-0 border-t-0 transition-all duration-300">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-3.5 sm:px-6">
          <div className="flex items-center gap-3">
            <Link to="/" className="group">
              <BrandLogo />
            </Link>
          </div>

          {/* Search Pill */}
          <form
            onSubmit={handleHeaderSearch}
            className="hidden md:flex flex-1 max-w-xl items-center rounded-full glass-panel pl-4 pr-1.5 py-1.5 transition-all duration-200 focus-within:ring-2 focus-within:ring-[var(--accent-primary)]/40"
          >
            <input
              type="search"
              value={headerSearch}
              onChange={(e) => setHeaderSearch(e.target.value)}
              placeholder="Search products, brands and more..."
              className="flex-1 bg-transparent text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none"
            />
            <button
              type="submit"
              aria-label="Search catalog"
              className="flex h-8 w-8 items-center justify-center rounded-full bg-[#163832] text-[#DAF1DE] hover:bg-[#235347] transition-colors cursor-pointer"
            >
              <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                <path strokeLinecap="round" strokeLinejoin="round" d="M21 21l-4.35-4.35M10.5 18a7.5 7.5 0 100-15 7.5 7.5 0 000 15z" />
              </svg>
            </button>
          </form>

          {/* Right Account / Orders / Cart / Theme */}
          <div className="flex items-center gap-3.5 text-xs font-medium">
            <button
              type="button"
              aria-label={`Switch to ${theme === 'dark' ? 'light' : 'dark'} theme`}
              onClick={toggleTheme}
              className="hidden sm:inline-flex rounded-full border border-[var(--border-subtle)] px-2.5 py-1 text-[11px] text-[var(--text-secondary)] hover:text-[var(--text-primary)] cursor-pointer"
            >
              {theme === 'dark' ? '☀ Light' : '☾ Dark'}
            </button>
            {isAuthenticated ? (
              <div className="hidden md:flex items-center gap-4">
                {!isAdmin && (
                  <>
                    <Link to="/profile" className="flex flex-col items-center gap-0.5 text-[var(--text-secondary)] hover:text-[var(--text-primary)]">
                      <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={1.7}>
                        <path strokeLinecap="round" strokeLinejoin="round" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" />
                      </svg>
                      <span>Account</span>
                    </Link>
                    <Link to="/orders" className="flex flex-col items-center gap-0.5 text-[var(--text-secondary)] hover:text-[var(--text-primary)]">
                      <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={1.7}>
                        <path strokeLinecap="round" strokeLinejoin="round" d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2" />
                      </svg>
                      <span>Orders</span>
                    </Link>
                    <Link to="/notifications" className="flex flex-col items-center gap-0.5 text-[var(--text-secondary)] hover:text-[var(--text-primary)]">
                      <span className="relative">
                        <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={1.7}>
                          <path strokeLinecap="round" strokeLinejoin="round" d="M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6 6 0 10-12 0v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9" />
                        </svg>
                        {unreadNotifications > 0 && (
                          <span className="absolute -top-1.5 -right-2 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-[#235347] px-1 text-[10px] font-bold tabular-nums text-[#DAF1DE]">
                            {unreadNotifications > 99 ? '99+' : unreadNotifications}
                          </span>
                        )}
                      </span>
                      <span>Alerts</span>
                    </Link>
                  </>
                )}
                {isAdmin && (
                  <Link to="/admin" className="rounded-full bg-[#163832] px-4 py-1.5 text-xs font-semibold text-[#DAF1DE] hover:bg-[#235347]">
                    Admin Dashboard
                  </Link>
                )}
                <span className="text-[11px] text-[var(--text-muted)] max-w-[110px] truncate">{user?.email}</span>
                <button
                  onClick={handleLogout}
                  className="rounded-full border border-[var(--border-subtle)] px-3 py-1.5 text-xs text-[var(--text-secondary)] hover:bg-[var(--bg-solid-hover)] cursor-pointer"
                >
                  Logout
                </button>
              </div>
            ) : (
              <Link
                to="/login"
                className="hidden md:flex flex-col items-center gap-0.5 text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              >
                <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={1.7}>
                  <path strokeLinecap="round" strokeLinejoin="round" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" />
                </svg>
                <span>Account</span>
              </Link>
            )}

            {!isAdmin && (
              <Link
                to={isAuthenticated ? '/cart' : '/login'}
                className="flex flex-col items-center gap-0.5 text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              >
                <span className="relative">
                  <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={1.7}>
                    <path strokeLinecap="round" strokeLinejoin="round" d="M3 3h2l.4 2M7 13h10l4-8H5.4M7 13L5.4 5M7 13l-2 9m12-9l2 9m-5-4a1 1 0 11-2 0 1 1 0 012 0zm-6 0a1 1 0 11-2 0 1 1 0 012 0z" />
                  </svg>
                  {(cart?.totalQuantity ?? 0) > 0 && (
                    <span className="absolute -top-1.5 -right-2 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-[#235347] px-1 text-[10px] font-bold tabular-nums text-[#DAF1DE]">
                      {cart?.totalQuantity}
                    </span>
                  )}
                </span>
                <span>Cart</span>
              </Link>
            )}

            <button
              type="button"
              aria-label="Toggle menu"
              onClick={() => setMobileOpen(!mobileOpen)}
              className="md:hidden rounded-lg border border-[var(--border-subtle)] p-2"
            >
              <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                <path strokeLinecap="round" strokeLinejoin="round" d="M4 6h16M4 12h16M4 18h16" />
              </svg>
            </button>
          </div>
        </div>

        {/* Sub-Nav Bar */}
        <div className="hidden md:block border-t border-[var(--border-subtle)] bg-[var(--bg-glass)]/60 backdrop-blur-md">
          <div className="mx-auto flex max-w-7xl items-center gap-4 px-6 py-2.5 text-xs font-medium text-[var(--text-secondary)]">
            <Link
              to="/?view=all"
              className={`inline-flex items-center gap-2 rounded-full px-4 py-1.5 text-xs font-semibold transition-colors ${
                activeView === 'all'
                  ? 'bg-[#0B2B26] text-[#DAF1DE]'
                  : 'bg-[#0B2B26]/10 text-[var(--text-primary)] hover:bg-[#0B2B26] hover:text-[#DAF1DE]'
              }`}
            >
              <span>☰</span>
              <span>All Products</span>
            </Link>
            <Link
              to="/"
              className={`rounded-full px-3 py-1 transition-colors ${
                isHomeRoot ? 'bg-[#163832] text-[#DAF1DE] font-semibold' : 'hover:text-[var(--text-primary)]'
              }`}
            >
              Home
            </Link>
            <Link
              to="/?view=deals"
              className={`rounded-full px-3 py-1 transition-colors ${
                activeView === 'deals' ? 'bg-[#163832] text-[#DAF1DE] font-semibold' : 'hover:text-[var(--text-primary)]'
              }`}
            >
              Top Deals
            </Link>
            <Link
              to="/?view=new"
              className={`rounded-full px-3 py-1 transition-colors ${
                activeView === 'new' ? 'bg-[#163832] text-[#DAF1DE] font-semibold' : 'hover:text-[var(--text-primary)]'
              }`}
            >
              New Arrivals
            </Link>
            <Link
              to="/?view=best-value"
              className={`rounded-full px-3 py-1 transition-colors ${
                activeView === 'best-value' ? 'bg-[#163832] text-[#DAF1DE] font-semibold' : 'hover:text-[var(--text-primary)]'
              }`}
            >
              Best Value
            </Link>
            <Link to={isAuthenticated ? '/orders' : '/login'} className="ml-auto hover:text-[var(--text-primary)]">
              Track Order
            </Link>
          </div>
        </div>

        {/* Mobile Drawer */}
        {mobileOpen && (
          <div className="md:hidden border-t border-[var(--border-subtle)] bg-[var(--bg-elevated)] px-4 py-3 flex flex-col gap-2.5 text-sm">
            <form onSubmit={handleHeaderSearch} className="flex items-center rounded-full border border-[var(--border-subtle)] bg-[var(--bg-canvas)] px-3 py-1.5">
              <input
                type="search"
                value={headerSearch}
                onChange={(e) => setHeaderSearch(e.target.value)}
                placeholder="Search products, brands and more..."
                className="flex-1 bg-transparent text-sm focus:outline-none"
              />
              <button type="submit" className="text-xs font-semibold text-[var(--accent-primary)]">Go</button>
            </form>
            <Link to="/" onClick={() => setMobileOpen(false)}>Shop</Link>
            {isAuthenticated && !isAdmin && (
              <>
                <Link to="/cart" onClick={() => setMobileOpen(false)}>Cart ({cart?.totalQuantity ?? 0})</Link>
                <Link to="/orders" onClick={() => setMobileOpen(false)}>Orders</Link>
                <Link to="/profile" onClick={() => setMobileOpen(false)}>Profile & Addresses</Link>
                <Link to="/notifications" onClick={() => setMobileOpen(false)}>
                  Notifications{unreadNotifications > 0 ? ` (${unreadNotifications})` : ''}
                </Link>
              </>
            )}
            {isAdmin && <Link to="/admin" onClick={() => setMobileOpen(false)} className="font-semibold">Admin Dashboard</Link>}
            {isAuthenticated ? (
              <button onClick={handleLogout} className="text-left text-rose-600 font-medium">Logout</button>
            ) : (
              <Link to="/login" onClick={() => setMobileOpen(false)} className="font-semibold">Sign In / Register</Link>
            )}
          </div>
        )}
      </header>

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6 animate-ui-enter">
        <Outlet />
      </main>

      {/* Deep Forest Footer */}
      <footer className="bg-[#051F20] text-[#DAF1DE] mt-14">
        <div className="mx-auto max-w-7xl px-4 py-12 sm:px-6">
          <div className="grid grid-cols-1 gap-8 md:grid-cols-4">
            <div className="space-y-3">
              <BrandLogo inverted />
              <p className="text-xs text-white/75 leading-relaxed">
                Your one-stop shop for quality products across every category with live stock &amp; transparent delivery quotes.
              </p>
            </div>
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wider text-emerald-200">Shop</h3>
              <ul className="mt-3 space-y-2 text-xs text-white/80">
                <li><Link to="/?view=all" className="hover:text-white">All Products</Link></li>
                <li><Link to="/?view=deals" className="hover:text-white">Top Deals</Link></li>
                <li><Link to="/?view=new" className="hover:text-white">New Arrivals</Link></li>
                <li><Link to="/?view=best-value" className="hover:text-white">Best Value</Link></li>
              </ul>
            </div>
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wider text-emerald-200">Customer Service</h3>
              <ul className="mt-3 space-y-2 text-xs text-white/80">
                <li><Link to="/orders" className="hover:text-white">Track Order</Link></li>
                <li><Link to="/profile" className="hover:text-white">Delivery Addresses</Link></li>
                <li><Link to="/cart" className="hover:text-white">Shopping Cart</Link></li>
                <li><Link to="/notifications" className="hover:text-white">Notifications</Link></li>
              </ul>
            </div>
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wider text-emerald-200">Download Our App</h3>
              <p className="mt-3 text-xs text-white/75">Shop on the go with real-time order updates.</p>
              <div className="mt-3 flex flex-col gap-2 max-w-[150px]">
                <span className="rounded-lg border border-white/25 bg-black/30 px-3 py-1.5 text-center text-[11px] font-semibold">App Store</span>
                <span className="rounded-lg border border-white/25 bg-black/30 px-3 py-1.5 text-center text-[11px] font-semibold">Google Play</span>
              </div>
            </div>
          </div>
          <div className="mt-10 border-t border-white/15 pt-5 flex flex-wrap items-center justify-between gap-2 text-xs text-white/70">
            <span>© {new Date().getFullYear()} blinkout E-Commerce Platform. All rights reserved.</span>
            <span>Press ⌘K for quick navigation</span>
          </div>
        </div>
      </footer>

      {/* Mobile Bottom Nav */}
      {!isAdmin && (
        <nav
          aria-label="Mobile navigation"
          className="fixed bottom-0 inset-x-0 z-40 flex md:hidden items-center justify-around border-t border-[var(--border-subtle)] bg-[var(--bg-elevated)]/95 backdrop-blur-md py-2 text-[11px] font-medium"
        >
          <NavLink to="/" end className={({ isActive }) => (isActive ? 'text-[var(--accent-primary)] font-semibold' : 'text-[var(--text-secondary)]')}>
            Home
          </NavLink>
          <NavLink to={isAuthenticated ? '/cart' : '/login'} className={({ isActive }) => (isActive ? 'text-[var(--accent-primary)] font-semibold' : 'text-[var(--text-secondary)]')}>
            Cart ({cart?.totalQuantity ?? 0})
          </NavLink>
          <NavLink to={isAuthenticated ? '/orders' : '/login'} className={({ isActive }) => (isActive ? 'text-[var(--accent-primary)] font-semibold' : 'text-[var(--text-secondary)]')}>
            Orders
          </NavLink>
          <NavLink to={isAuthenticated ? '/profile' : '/login'} className={({ isActive }) => (isActive ? 'text-[var(--accent-primary)] font-semibold' : 'text-[var(--text-secondary)]')}>
            Account
          </NavLink>
        </nav>
      )}
      {/* Floating Live-API Chatbot Assistant */}
      <StoreChatbot />
    </div>
  );
}
