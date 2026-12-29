import { useQuery } from '@tanstack/react-query';
import { catalogApi, customerApi, orderApi } from '../../api/services';

export function AdminDashboardPage() {
  const { data: products } = useQuery({
    queryKey: ['adminProductsCount'],
    queryFn: () => catalogApi.searchProducts({ includeInactive: true, size: 1 }),
  });
  const { data: orders } = useQuery({
    queryKey: ['adminOrdersCount'],
    queryFn: () => orderApi.listOrders(0, 1),
  });
  const { data: customers } = useQuery({
    queryKey: ['adminCustomersCount'],
    queryFn: () => customerApi.listAllCustomers(0, 1),
  });

  const stats = [
    { label: 'Total Products', value: products?.totalElements ?? '—' },
    { label: 'Total Orders', value: orders?.totalElements ?? '—' },
    { label: 'Total Customers', value: customers?.totalElements ?? '—' },
  ];

  return (
    <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
      {stats.map((s) => (
        <div key={s.label} className="rounded-xl border border-[var(--border-subtle)] liquid-card p-6">
          <p className="text-sm text-[var(--text-muted)]">{s.label}</p>
          <p className="mt-2 text-3xl font-bold text-[var(--text-primary)]">{s.value}</p>
        </div>
      ))}
    </div>
  );
}
