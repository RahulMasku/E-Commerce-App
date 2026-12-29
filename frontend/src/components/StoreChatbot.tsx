import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { cartApi, catalogApi, deliveryApi, notificationApi, orderApi } from '../api/services';
import { getErrorMessage } from '../api/client';

interface ChatLink {
  label: string;
  to: string;
}

interface ChatMessage {
  id: number;
  sender: 'bot' | 'user';
  text: string;
  links?: ChatLink[];
}

export function StoreChatbot() {
  const { isAuthenticated, isAdmin } = useAuth();
  const [open, setOpen] = useState(false);
  const [input, setInput] = useState('');
  const [busy, setBusy] = useState(false);
  const [messages, setMessages] = useState<ChatMessage[]>([
    {
      id: 1,
      sender: 'bot',
      text: 'Hi! I am the blinkout assistant. Ask me about your orders, alerts, cart, delivery postal codes (e.g. "check 560001"), or search products.',
    },
  ]);

  const pushMessage = (sender: 'bot' | 'user', text: string, links?: ChatLink[]) => {
    setMessages((prev) => [...prev, { id: Date.now() + Math.random(), sender, text, links }]);
  };

  const handlePrompt = async (rawPrompt: string) => {
    const prompt = rawPrompt.trim();
    if (!prompt || busy) return;
    pushMessage('user', prompt);
    setInput('');
    setBusy(true);

    const lower = prompt.toLowerCase();
    try {
      if (lower.includes('order')) {
        if (!isAuthenticated) {
          pushMessage('bot', 'Please sign in to view your order details and live status.', [
            { label: 'Sign In', to: '/login' },
          ]);
          return;
        }
        const page = await orderApi.listOrders(0, 3);
        if (page.content.length === 0) {
          pushMessage('bot', 'You have no orders yet. Browse products to place an order (final state: PENDING_PAYMENT).', [
            { label: 'Browse Products', to: '/' },
          ]);
        } else {
          const summary = page.content
            .map((o) => `${o.orderNumber} (${o.status}) — ${o.currency} ${Number(o.totalAmount).toFixed(2)}`)
            .join('\n');
          pushMessage(
            'bot',
            `Your latest orders:\n${summary}`,
            page.content.map((o) => ({ label: `Open ${o.orderNumber}`, to: `/orders/${o.orderId}` }))
          );
        }
        return;
      }

      if (lower.includes('notif') || lower.includes('alert') || lower.includes('email')) {
        if (!isAuthenticated) {
          pushMessage('bot', 'Sign in to check your live notification updates and order alerts.', [
            { label: 'Sign In', to: '/login' },
          ]);
          return;
        }
        const page = await notificationApi.getMyNotifications(0, 3);
        if (page.content.length === 0) {
          pushMessage('bot', 'You have no notifications yet.', [{ label: 'Open Alerts', to: '/notifications' }]);
        } else {
          const summary = page.content
            .map((n) => `• ${n.subject} [${n.status}]${n.isRead ? '' : ' (Unread)'}`)
            .join('\n');
          pushMessage('bot', `Latest notifications:\n${summary}`, [
            { label: 'View All Notifications', to: '/notifications' },
          ]);
        }
        return;
      }

      if (lower.includes('cart')) {
        if (!isAuthenticated) {
          pushMessage('bot', 'Sign in to inspect your shopping cart.', [{ label: 'Sign In', to: '/login' }]);
          return;
        }
        const cart = await cartApi.getCart();
        pushMessage(
          'bot',
          `Your cart has ${cart.totalQuantity} item(s), subtotal ${cart.currency} ${Number(cart.subtotal).toFixed(2)}.`,
          [
            { label: 'Open Cart', to: '/cart' },
            ...(cart.totalQuantity > 0 ? [{ label: 'Go to Checkout', to: '/checkout' }] : []),
          ]
        );
        return;
      }

      const postalMatch = prompt.match(/\b(\d{5,6})\b/);
      if (lower.includes('deliver') || lower.includes('postal') || lower.includes('check') || postalMatch) {
        if (!isAuthenticated) {
          pushMessage('bot', 'Sign in to check postal code delivery serviceability and fee quotes.', [
            { label: 'Sign In', to: '/login' },
          ]);
          return;
        }
        const code = postalMatch ? postalMatch[1] : '560001';
        const svc = await deliveryApi.checkServiceability(code, 'IN');
        pushMessage(
          'bot',
          svc.serviceable
            ? `Postal code ${code} is serviceable! Available methods: ${svc.availableMethods.map((m) => m.displayName).join(', ')}.`
            : `Postal code ${code} is currently not serviceable.`,
          [{ label: 'Manage Addresses', to: '/profile' }]
        );
        return;
      }

      if (lower.includes('admin') && isAdmin) {
        pushMessage('bot', 'Opening Admin Console shortcuts:', [
          { label: 'Admin Dashboard', to: '/admin' },
          { label: 'Catalog', to: '/admin/catalog' },
          { label: 'Inventory', to: '/admin/inventory' },
          { label: 'Orders', to: '/admin/orders' },
        ]);
        return;
      }

      // Default: search live products
      const query = lower.includes('best value') ? '' : prompt;
      const res = await catalogApi.searchProducts({
        q: query || undefined,
        sort: lower.includes('best value') ? 'price,asc' : 'createdAt,desc',
        page: 0,
        size: 3,
      });
      if (res.content.length === 0) {
        pushMessage('bot', `No products matched "${prompt}". Try "best value" or browse the catalog.`, [
          { label: 'Browse All', to: '/' },
        ]);
      } else {
        pushMessage(
          'bot',
          `Found ${res.content.length} product(s):`,
          res.content.map((p) => ({
            label: `${p.name} (${p.currency} ${Number(p.price).toFixed(2)})`,
            to: `/products/${p.id}`,
          }))
        );
      }
    } catch (err) {
      pushMessage('bot', `Could not complete request: ${getErrorMessage(err)}`);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="fixed bottom-20 right-4 md:bottom-5 md:right-5 z-50">
      {open ? (
        <div className="liquid-card flex h-[440px] w-[330px] sm:w-[360px] flex-col overflow-hidden rounded-3xl shadow-2xl animate-ui-enter">
          <div className="flex items-center justify-between bg-[#051F20] px-4 py-3 text-[#DAF1DE]">
            <div>
              <p className="font-heading text-sm font-bold">blinkout Assistant</p>
              <p className="text-[10px] text-[#8EB69B]">Live orders, alerts &amp; catalog access</p>
            </div>
            <button
              type="button"
              aria-label="Close assistant"
              onClick={() => setOpen(false)}
              className="rounded-lg px-2 py-1 text-xs hover:bg-white/10 cursor-pointer"
            >
              ✕
            </button>
          </div>

          <div className="flex flex-wrap gap-1.5 border-b border-[var(--border-subtle)] px-3 py-2">
            {['My Orders', 'My Alerts', 'My Cart', 'Best Value', 'Check 560001'].map((chip) => (
              <button
                key={chip}
                type="button"
                onClick={() => handlePrompt(chip)}
                className="rounded-full bg-[#DAF1DE]/70 dark:bg-[#163832] px-2.5 py-0.5 text-[11px] font-medium text-[#051F20] dark:text-[#DAF1DE] hover:brightness-95 cursor-pointer"
              >
                {chip}
              </button>
            ))}
          </div>

          <div className="flex-1 space-y-3 overflow-y-auto p-3.5 text-xs">
            {messages.map((m) => (
              <div key={m.id} className={`flex flex-col ${m.sender === 'user' ? 'items-end' : 'items-start'}`}>
                <div
                  className={`max-w-[85%] whitespace-pre-line rounded-2xl px-3.5 py-2 ${
                    m.sender === 'user'
                      ? 'bg-[#0B2B26] text-[#DAF1DE]'
                      : 'solid-panel text-[var(--text-primary)]'
                  }`}
                >
                  {m.text}
                </div>
                {m.links && m.links.length > 0 && (
                  <div className="mt-1.5 flex flex-wrap gap-1.5">
                    {m.links.map((lnk) => (
                      <Link
                        key={lnk.to + lnk.label}
                        to={lnk.to}
                        onClick={() => setOpen(false)}
                        className="rounded-full border border-[var(--border-strong)] bg-[var(--bg-elevated)] px-2.5 py-1 text-[11px] font-semibold text-[var(--accent-primary)] hover:underline"
                      >
                        {lnk.label} →
                      </Link>
                    ))}
                  </div>
                )}
              </div>
            ))}
            {busy && <p className="text-[11px] text-[var(--text-muted)]">Checking live services...</p>}
          </div>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              handlePrompt(input);
            }}
            className="flex items-center gap-2 border-t border-[var(--border-subtle)] p-2.5"
          >
            <input
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="Ask about orders, alerts, or products..."
              className="flex-1 rounded-full solid-panel px-3 py-1.5 text-xs text-[var(--text-primary)] focus:outline-none focus:ring-1 focus:ring-[#235347]"
            />
            <button
              type="submit"
              disabled={busy}
              className="rounded-full bg-[#0B2B26] px-3.5 py-1.5 text-xs font-semibold text-[#DAF1DE] hover:bg-[#163832] disabled:opacity-50 cursor-pointer"
            >
              Send
            </button>
          </form>
        </div>
      ) : (
        <button
          type="button"
          onClick={() => setOpen(true)}
          aria-label="Open blinkout assistant"
          className="flex items-center gap-2 rounded-full bg-[#0B2B26] px-4 py-3 text-xs font-semibold text-[#DAF1DE] shadow-xl ring-1 ring-[#8EB69B]/40 hover:bg-[#163832] transition-all duration-200 hover:-translate-y-0.5 cursor-pointer"
        >
          <span className="h-2 w-2 rounded-full bg-[#8EB69B] animate-pulse" aria-hidden="true" />
          <span>Assistant</span>
        </button>
      )}
    </div>
  );
}
