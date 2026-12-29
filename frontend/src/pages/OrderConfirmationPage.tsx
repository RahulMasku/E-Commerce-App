import { Link, useLocation, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { orderApi } from '../api/services';
import type { Order } from '../types/api';

export function OrderConfirmationPage() {
  const { orderId } = useParams<{ orderId: string }>();
  const location = useLocation();
  const stateOrder = (location.state as { order?: Order } | null)?.order;

  const { data: fetchedOrder, isLoading } = useQuery({
    queryKey: ['order', orderId],
    queryFn: () => orderApi.getOrder(orderId!),
    enabled: !stateOrder && !!orderId,
  });

  const order = stateOrder || fetchedOrder;

  if (isLoading) return <div className="p-8 text-center text-[var(--text-muted)]">Loading confirmation...</div>;
  if (!order) return <div className="p-8 text-center text-rose-600">Order not found.</div>;

  return (
    <div className="mx-auto max-w-2xl rounded-2xl border border-[var(--border-subtle)] liquid-card p-6 shadow-sm space-y-6">
      <div className="flex items-start justify-between gap-4 border-b border-slate-100 pb-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wide text-emerald-600">Order Created</p>
          <h1 className="mt-1 text-2xl font-bold text-[var(--text-primary)]">{order.orderNumber}</h1>
          <p className="mt-1 text-xs text-[var(--text-muted)]">
            Reservation valid until {new Date(order.paymentExpiresAt).toLocaleString()}
          </p>
        </div>
        <span className="rounded-full bg-amber-100 px-3 py-1 text-xs font-bold text-amber-800">
          {order.status}
        </span>
      </div>

      <div>
        <h2 className="text-sm font-semibold text-[var(--text-primary)]">Purchased Items</h2>
        <div className="mt-2 divide-y divide-slate-100 border rounded-lg">
          {order.items.map((item) => (
            <div key={item.productId} className="flex justify-between px-4 py-2.5 text-sm">
              <div>
                <p className="font-medium text-[var(--text-primary)]">{item.productName}</p>
                <p className="text-xs text-[var(--text-muted)]">SKU: {item.sku} &bull; Qty: {item.quantity}</p>
              </div>
              <span className="font-semibold">{order.currency} {item.lineTotal.toFixed(2)}</span>
            </div>
          ))}
        </div>
      </div>

      <div className="rounded-lg bg-[var(--bg-canvas)] p-4 text-sm space-y-1">
        <div className="flex justify-between">
          <span className="text-[var(--text-secondary)]">Delivery Method</span>
          <span className="font-medium">{order.deliveryMethodCode}</span>
        </div>
        <div className="flex justify-between">
          <span className="text-[var(--text-secondary)]">Subtotal</span>
          <span>{order.currency} {order.subtotalAmount.toFixed(2)}</span>
        </div>
        <div className="flex justify-between">
          <span className="text-[var(--text-secondary)]">Delivery Fee</span>
          <span>{order.currency} {order.deliveryFee.toFixed(2)}</span>
        </div>
        <div className="flex justify-between pt-2 border-t border-[var(--border-subtle)] text-base font-bold">
          <span>Order Total</span>
          <span>{order.currency} {order.totalAmount.toFixed(2)}</span>
        </div>
      </div>

      <div className="flex flex-wrap gap-3">
        <Link
          to={`/orders/${order.orderId}`}
          className="rounded-lg bg-[#0B2B26] px-4 py-2 text-sm font-semibold text-white hover:bg-[#163832]"
        >
          View Order Details
        </Link>
        <Link
          to="/"
          className="rounded-lg border border-[var(--border-strong)] px-4 py-2 text-sm font-medium text-[var(--text-secondary)] hover:bg-[var(--bg-canvas)]"
        >
          Continue Shopping
        </Link>
      </div>
    </div>
  );
}
