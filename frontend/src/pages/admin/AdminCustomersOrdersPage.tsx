import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { customerApi, orderApi } from '../../api/services';
import { getErrorMessage } from '../../api/client';
import { useToast } from '../../context/ToastContext';

export function AdminCustomersOrdersPage() {
  const { showSuccess, showError } = useToast();
  const queryClient = useQueryClient();

  const { data: orders } = useQuery({ queryKey: ['adminOrders'], queryFn: () => orderApi.listOrders(0, 30) });
  const { data: customers } = useQuery({ queryKey: ['adminCustomers'], queryFn: () => customerApi.listAllCustomers(0, 30) });

  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: string; status: string }) => customerApi.updateStatus(id, status),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['adminCustomers'] });
      showSuccess('Customer status updated');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  return (
    <div className="space-y-6">
      <section className="rounded-xl border border-[var(--border-subtle)] liquid-card overflow-x-auto">
        <h2 className="p-4 text-lg font-semibold border-b border-slate-100">All Orders</h2>
        <table className="w-full text-left text-sm">
          <thead className="bg-[var(--bg-canvas)] text-xs uppercase text-[var(--text-muted)]">
            <tr>
              <th className="px-4 py-3">Order #</th>
              <th className="px-4 py-3">Status</th>
              <th className="px-4 py-3">Total</th>
              <th className="px-4 py-3">Created</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {orders?.content.map((o) => (
              <tr key={o.orderId}>
                <td className="px-4 py-2.5 font-medium">{o.orderNumber}</td>
                <td className="px-4 py-2.5">{o.status}</td>
                <td className="px-4 py-2.5">{o.currency} {o.totalAmount.toFixed(2)}</td>
                <td className="px-4 py-2.5 text-xs text-[var(--text-muted)]">{new Date(o.createdAt).toLocaleString()}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      <section className="rounded-xl border border-[var(--border-subtle)] liquid-card overflow-x-auto">
        <h2 className="p-4 text-lg font-semibold border-b border-slate-100">Customers</h2>
        <table className="w-full text-left text-sm">
          <thead className="bg-[var(--bg-canvas)] text-xs uppercase text-[var(--text-muted)]">
            <tr>
              <th className="px-4 py-3">Name</th>
              <th className="px-4 py-3">Email</th>
              <th className="px-4 py-3">Status</th>
              <th className="px-4 py-3">Action</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {customers?.content.map((c) => (
              <tr key={c.id}>
                <td className="px-4 py-2.5 font-medium">{c.fullName}</td>
                <td className="px-4 py-2.5">{c.email}</td>
                <td className="px-4 py-2.5">{c.status}</td>
                <td className="px-4 py-2.5">
                  <button
                    onClick={() => statusMutation.mutate({ id: c.id, status: c.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE' })}
                    className="text-xs font-semibold text-[var(--accent-primary)] hover:underline"
                  >
                    {c.status === 'ACTIVE' ? 'Suspend' : 'Activate'}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </div>
  );
}
