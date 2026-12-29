import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { orderApi } from '../api/services';
import { getErrorMessage } from '../api/client';
import { useToast } from '../context/ToastContext';
import { ConfirmDialog } from '../components/ConfirmDialog';

export function OrderDetailPage() {
  const { orderId } = useParams<{ orderId: string }>();
  const [confirmCancel, setConfirmCancel] = useState(false);
  const { showSuccess, showError } = useToast();
  const queryClient = useQueryClient();

  const { data: order, isLoading } = useQuery({
    queryKey: ['order', orderId],
    queryFn: () => orderApi.getOrder(orderId!),
    enabled: !!orderId,
  });

  const cancelMutation = useMutation({
    mutationFn: () => orderApi.cancelOrder(orderId!, 'Cancelled by customer'),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['order', orderId] });
      queryClient.invalidateQueries({ queryKey: ['orders'] });
      setConfirmCancel(false);
      showSuccess('Order cancelled and stock released');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  if (isLoading) return <div className="p-8 text-center text-[var(--text-muted)]">Loading order details...</div>;
  if (!order) return <div className="p-8 text-center text-rose-600">Order not found.</div>;

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div className="rounded-xl border border-[var(--border-subtle)] liquid-card p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-[var(--text-primary)]">{order.orderNumber}</h1>
            <p className="text-xs text-[var(--text-muted)]">Created {new Date(order.createdAt).toLocaleString()}</p>
          </div>
          <div className="flex items-center gap-3">
            <span className="rounded-full bg-[#DAF1DE]/45 dark:bg-[#163832]/55 px-3 py-1 text-xs font-bold text-indigo-700">
              {order.status}
            </span>
            {order.status === 'PENDING_PAYMENT' && (
              <button
                onClick={() => setConfirmCancel(true)}
                className="rounded-lg border border-rose-300 px-3 py-1.5 text-xs font-semibold text-rose-600 hover:bg-rose-50"
              >
                Cancel Order
              </button>
            )}
          </div>
        </div>

        <div className="divide-y divide-slate-100 border rounded-lg">
          {order.items.map((item) => (
            <div key={item.productId} className="flex justify-between px-4 py-2.5 text-sm">
              <span>{item.productName} (x{item.quantity})</span>
              <span className="font-semibold">{order.currency} {item.lineTotal.toFixed(2)}</span>
            </div>
          ))}
        </div>

        <div className="text-sm space-y-1 text-right">
          <p className="text-[var(--text-secondary)]">Subtotal: {order.currency} {order.subtotalAmount.toFixed(2)}</p>
          <p className="text-[var(--text-secondary)]">Delivery ({order.deliveryMethodCode}): {order.currency} {order.deliveryFee.toFixed(2)}</p>
          <p className="text-base font-bold text-[var(--text-primary)]">Total: {order.currency} {order.totalAmount.toFixed(2)}</p>
        </div>
      </div>

      <div className="rounded-xl border border-[var(--border-subtle)] liquid-card p-6">
        <h2 className="text-base font-semibold text-[var(--text-primary)]">Status History</h2>
        <div className="mt-3 space-y-2 text-sm">
          {order.history?.map((h, idx) => (
            <div key={idx} className="flex justify-between border-b border-slate-100 pb-2">
              <span>
                <strong>{h.toStatus}</strong> {h.reason ? `— ${h.reason}` : ''}
              </span>
              <span className="text-xs text-[var(--text-muted)]">{new Date(h.createdAt).toLocaleString()}</span>
            </div>
          ))}
        </div>
      </div>

      <ConfirmDialog
        open={confirmCancel}
        title="Cancel Unpaid Order"
        message="Cancelling this order will immediately release your reserved inventory. Continue?"
        confirmLabel="Yes, Cancel Order"
        onConfirm={() => cancelMutation.mutate()}
        onCancel={() => setConfirmCancel(false)}
      />
    </div>
  );
}
