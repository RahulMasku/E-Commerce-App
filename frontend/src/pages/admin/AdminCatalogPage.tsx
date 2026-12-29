import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { catalogApi } from '../../api/services';
import { getErrorMessage } from '../../api/client';
import { useToast } from '../../context/ToastContext';

export function AdminCatalogPage() {
  const { showSuccess, showError } = useToast();
  const queryClient = useQueryClient();

  const [catName, setCatName] = useState('');
  const [catSlug, setCatSlug] = useState('');
  const [prodForm, setProdForm] = useState({
    sku: '', name: '', slug: '', brand: '', price: '', categoryId: '', imageUrl: '', description: '',
  });

  const { data: categories } = useQuery({ queryKey: ['categories'], queryFn: catalogApi.listCategories });
  const { data: products } = useQuery({
    queryKey: ['adminProducts'],
    queryFn: () => catalogApi.searchProducts({ includeInactive: true, size: 50 }),
  });

  const createCatMutation = useMutation({
    mutationFn: () => catalogApi.createCategory({ name: catName, slug: catSlug }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['categories'] });
      setCatName(''); setCatSlug('');
      showSuccess('Category created');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  const createProdMutation = useMutation({
    mutationFn: () => catalogApi.createProduct({
      ...prodForm,
      price: Number(prodForm.price),
      currency: 'INR',
      imageUrl: prodForm.imageUrl || undefined,
    }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['adminProducts'] });
      setProdForm({ sku: '', name: '', slug: '', brand: '', price: '', categoryId: '', imageUrl: '', description: '' });
      showSuccess('Product created');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  const toggleActiveMutation = useMutation({
    mutationFn: ({ id, active }: { id: string; active: boolean }) =>
      active ? catalogApi.deactivateProduct(id) : catalogApi.activateProduct(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['adminProducts'] });
      showSuccess('Product status updated');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <section className="rounded-xl border border-[var(--border-subtle)] liquid-card p-5 space-y-3">
          <h2 className="text-lg font-semibold">Create Category</h2>
          <form onSubmit={(e) => { e.preventDefault(); createCatMutation.mutate(); }} className="flex flex-wrap gap-2">
            <input required placeholder="Category Name" value={catName} onChange={(e) => setCatName(e.target.value)}
              className="flex-1 rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
            <input required placeholder="slug" value={catSlug} onChange={(e) => setCatSlug(e.target.value)}
              className="flex-1 rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
            <button type="submit" className="rounded-lg bg-[#0B2B26] px-4 py-1.5 text-sm font-semibold text-white">
              Add
            </button>
          </form>
          <div className="flex flex-wrap gap-2 pt-2">
            {categories?.map((c) => (
              <span key={c.id} className="rounded-full bg-[var(--bg-solid-hover)] px-3 py-1 text-xs font-medium">{c.name}</span>
            ))}
          </div>
        </section>

        <section className="rounded-xl border border-[var(--border-subtle)] liquid-card p-5 space-y-3">
          <h2 className="text-lg font-semibold">Create Product</h2>
          <form onSubmit={(e) => { e.preventDefault(); createProdMutation.mutate(); }} className="grid grid-cols-2 gap-2">
            <input required placeholder="SKU" value={prodForm.sku} onChange={(e) => setProdForm({ ...prodForm, sku: e.target.value })}
              className="rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
            <input required placeholder="Name" value={prodForm.name} onChange={(e) => setProdForm({ ...prodForm, name: e.target.value })}
              className="rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
            <input required placeholder="Slug" value={prodForm.slug} onChange={(e) => setProdForm({ ...prodForm, slug: e.target.value })}
              className="rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
            <input required type="number" step="0.01" min="0.01" placeholder="Price" value={prodForm.price}
              onChange={(e) => setProdForm({ ...prodForm, price: e.target.value })}
              className="rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
            <select required value={prodForm.categoryId} onChange={(e) => setProdForm({ ...prodForm, categoryId: e.target.value })}
              className="rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm">
              <option value="">Select Category</option>
              {categories?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
            <input placeholder="Brand" value={prodForm.brand} onChange={(e) => setProdForm({ ...prodForm, brand: e.target.value })}
              className="rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
            <input placeholder="Image URL" value={prodForm.imageUrl} onChange={(e) => setProdForm({ ...prodForm, imageUrl: e.target.value })}
              className="col-span-2 rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
            <button type="submit" className="col-span-2 rounded-lg bg-[#0B2B26] py-2 text-sm font-semibold text-white">
              Create Product
            </button>
          </form>
        </section>
      </div>

      <section className="rounded-xl border border-[var(--border-subtle)] liquid-card overflow-x-auto">
        <table className="w-full text-left text-sm">
          <thead className="bg-[var(--bg-canvas)] text-xs uppercase text-[var(--text-muted)]">
            <tr>
              <th className="px-4 py-3">SKU</th>
              <th className="px-4 py-3">Name</th>
              <th className="px-4 py-3">Price</th>
              <th className="px-4 py-3">Status</th>
              <th className="px-4 py-3">Action</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {products?.content.map((p) => (
              <tr key={p.id}>
                <td className="px-4 py-2.5 font-mono text-xs">{p.sku}</td>
                <td className="px-4 py-2.5 font-medium">{p.name}</td>
                <td className="px-4 py-2.5">{p.currency} {p.price.toFixed(2)}</td>
                <td className="px-4 py-2.5">
                  <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${p.active ? 'bg-emerald-50 text-emerald-700' : 'bg-[var(--bg-solid-hover)] text-[var(--text-secondary)]'}`}>
                    {p.active ? 'Active' : 'Inactive'}
                  </span>
                </td>
                <td className="px-4 py-2.5">
                  <button
                    onClick={() => toggleActiveMutation.mutate({ id: p.id, active: p.active })}
                    className="text-xs font-semibold text-[var(--accent-primary)] hover:underline"
                  >
                    {p.active ? 'Deactivate' : 'Activate'}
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
