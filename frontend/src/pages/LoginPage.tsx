import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { getErrorMessage } from '../api/client';
import { BrandLogo } from '../components/BrandLogo';

export function LoginPage() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const { login } = useAuth();
  const navigate = useNavigate();

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    if (!email.includes('@') || password.length < 6) {
      setError('Please enter a valid email and password.');
      return;
    }
    setSubmitting(true);
    try {
      const profile = await login(email, password);
      const isAdmin = profile.roles.some((r) => r === 'ADMIN' || r === 'ROLE_ADMIN');
      navigate(isAdmin ? '/admin' : '/');
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="relative flex min-h-[70vh] items-center justify-center py-8 px-2">
      <div className="pointer-events-none absolute inset-0 -z-10 overflow-hidden">
        <div className="mx-auto h-72 w-72 rounded-full bg-[#8EB69B]/25 blur-3xl" />
      </div>

      <div className="liquid-card w-full max-w-md rounded-3xl p-7 sm:p-8">
        <div className="mb-5">
          <BrandLogo />
        </div>
        <h1 className="font-heading text-2xl font-bold text-[var(--text-primary)]">Sign In</h1>
        <p className="mt-1 text-sm text-[var(--text-secondary)]">
          Access your customer or administrator account.
        </p>

        {error && (
          <div role="alert" className="mt-4 rounded-xl border border-rose-500/30 bg-rose-500/15 px-3.5 py-2.5 text-sm text-rose-500">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wider text-[var(--text-secondary)]">
              Email
            </label>
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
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
            className="w-full rounded-full bg-[#0B2B26] py-3 text-sm font-semibold text-[#DAF1DE] shadow-md hover:bg-[#163832] transition-all duration-150 active:scale-[0.98] disabled:opacity-50 cursor-pointer"
          >
            {submitting ? 'Signing in...' : 'Sign In'}
          </button>
        </form>

        <p className="mt-5 text-center text-sm text-[var(--text-secondary)]">
          New customer?{' '}
          <Link to="/register" className="font-semibold text-[var(--accent-primary)] hover:underline">
            Create account
          </Link>
        </p>
        <p className="mt-2 text-center text-xs text-[var(--text-muted)]">
          Store administrator?{' '}
          <Link to="/admin/login" className="font-semibold text-[var(--accent-primary)] hover:underline">
            Open Admin Portal →
          </Link>
        </p>
      </div>
    </div>
  );
}
