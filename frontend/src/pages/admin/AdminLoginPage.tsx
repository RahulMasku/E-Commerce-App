import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { getErrorMessage } from '../../api/client';
import { BrandLogo } from '../../components/BrandLogo';

export function AdminLoginPage() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const { login, logout } = useAuth();
  const navigate = useNavigate();

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    if (!email.includes('@') || password.length < 6) {
      setError('Please enter a valid administrator email and password.');
      return;
    }
    setSubmitting(true);
    try {
      const profile = await login(email, password);
      const isAdmin = profile.roles.some((r) => r === 'ADMIN' || r === 'ROLE_ADMIN');
      if (!isAdmin) {
        await logout();
        setError('This account does not have ADMIN privileges. Please use the Customer Sign In page.');
        return;
      }
      navigate('/admin');
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center px-4 py-10 text-[var(--text-primary)]">
      <div className="liquid-card w-full max-w-md rounded-3xl p-7 sm:p-8 space-y-5">
        <div className="flex items-center justify-between">
          <BrandLogo />
          <span className="rounded-full bg-[#163832] px-3 py-1 text-[10px] font-semibold uppercase tracking-wider text-[#DAF1DE]">
            Admin Portal
          </span>
        </div>

        <div>
          <h1 className="font-heading text-2xl font-bold text-[var(--text-primary)]">Administrator Sign In</h1>
          <p className="mt-1 text-sm text-[var(--text-secondary)]">
            Sign in with an account that has the <code className="font-semibold">ADMIN</code> role.
          </p>
        </div>

        {error && (
          <div role="alert" className="rounded-xl border border-rose-500/30 bg-rose-500/15 px-3.5 py-2.5 text-sm text-rose-500">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wider text-[var(--text-secondary)]">
              Admin Email
            </label>
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="admin@example.com"
              className="mt-1.5 w-full rounded-xl solid-panel px-3.5 py-2.5 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:ring-2 focus:ring-[#235347]"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wider text-[var(--text-secondary)]">
              Password
            </label>
            <input
              type="password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="••••••••"
              className="mt-1.5 w-full rounded-xl solid-panel px-3.5 py-2.5 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:ring-2 focus:ring-[#235347]"
            />
          </div>
          <button
            type="submit"
            disabled={submitting}
            className="w-full rounded-full bg-[#0B2B26] py-3 text-sm font-semibold text-[#DAF1DE] shadow-md hover:bg-[#163832] transition-all cursor-pointer disabled:opacity-50"
          >
            {submitting ? 'Signing in...' : 'Sign In to Admin Console'}
          </button>
        </form>

        <div className="pt-2 border-t border-[var(--border-subtle)] flex items-center justify-between text-xs text-[var(--text-secondary)]">
          <Link to="/" className="hover:underline">← Back to Storefront</Link>
          <Link to="/login" className="font-semibold text-[var(--accent-primary)] hover:underline">
            Customer Sign In →
          </Link>
        </div>
      </div>
    </div>
  );
}
