import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { orderApi } from '../api/services';

export function OrdersPage() {
  const { data: ordersPage, isLoading } = useQuery({
    queryKey: ['orders'],
    queryFn: () => orderApi.listOrders(0, 20),
  });

  if (isLoading) return <div className="p-8 text-center text-[var(--text-muted)]">Loading orders...</div>;

  if (!ordersPage || ordersPage.content.length === 0) {
    return (
      <div className="rounded-xl border border-[var(--border-subtle)] liquid-card p-10 text-center text-sm text-[var(--text-muted)]">
        You have not placed any orders yet.
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <h1 className="text-xl font-bold text-[var(--text-primary)]">Order History</h1>
      <div className="space-y-3">
        {ordersPage.content.map((o) => (
          <Link
            key={o.orderId}
            to={`/orders/${o.orderId}`}
            className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 rounded-xl border border-[var(--border-subtle)] liquid-card p-4 hover:border-indigo-300"
          >
            <div>
              <p className="font-semibold text-[var(--text-primary)]">{o.orderNumber}</p>
              <p className="text-xs text-[var(--text-muted)]">
                Placed {new Date(o.createdAt).toLocaleString()} &bull; {o.items.length} item(s)
              </p>
            </div>
            <div className="flex items-center gap-4">
              <span className="rounded-full bg-[var(--bg-solid-hover)] px-3 py-1 text-xs font-semibold text-[var(--text-primary)]">
                {o.status}
              </span>
              <span className="font-bold text-[var(--text-primary)]">
                {o.currency} {o.totalAmount.toFixed(2)}
              </span>
            </div>
          </Link>
        ))}
      </div>
    </div>
  );
}
