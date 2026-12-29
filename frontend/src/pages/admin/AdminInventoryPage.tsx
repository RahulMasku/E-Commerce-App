import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { catalogApi, inventoryApi } from '../../api/services';
import { getErrorMessage } from '../../api/client';
import { useToast } from '../../context/ToastContext';

export function AdminInventoryPage() {
  const { showSuccess, showError } = useToast();
  const queryClient = useQueryClient();
  const [selectedProductId, setSelectedProductId] = useState('');
  const [qty, setQty] = useState(10);

  const { data: products } = useQuery({
    queryKey: ['adminProducts'],
    queryFn: () => catalogApi.searchProducts({ includeInactive: true, size: 50 }),
  });

  const { data: stock, isError: noInventory } = useQuery({
    queryKey: ['inventory', selectedProductId],
    queryFn: () => inventoryApi.getStock(selectedProductId),
    enabled: !!selectedProductId,
    retry: false,
  });

  const createInvMutation = useMutation({
    mutationFn: () => inventoryApi.createInventory({ productId: selectedProductId, totalQuantity: qty, lowStockThreshold: 5 }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['inventory', selectedProductId] });
      showSuccess('Inventory record created');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  const addStockMutation = useMutation({
    mutationFn: () => inventoryApi.addStock(selectedProductId, qty, 'Admin restock'),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['inventory', selectedProductId] });
      showSuccess('Stock added');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  return (
    <div className="rounded-xl border border-[var(--border-subtle)] liquid-card p-6 space-y-4 max-w-2xl">
      <h2 className="text-lg font-semibold">Inventory & Stock Management</h2>
      <select
        value={selectedProductId}
        onChange={(e) => setSelectedProductId(e.target.value)}
        className="w-full rounded-lg border border-[var(--border-strong)] px-3 py-2 text-sm"
      >
        <option value="">Select a Product</option>
        {products?.content.map((p) => (
          <option key={p.id} value={p.id}>{p.name} ({p.sku})</option>
        ))}
      </select>

      {selectedProductId && stock && (
        <div className="grid grid-cols-3 gap-3 rounded-lg bg-[var(--bg-canvas)] p-4 text-center text-sm">
          <div><p className="text-xs text-[var(--text-muted)]">Total</p><p className="text-lg font-bold">{stock.totalQuantity}</p></div>
          <div><p className="text-xs text-[var(--text-muted)]">Reserved</p><p className="text-lg font-bold">{stock.reservedQuantity}</p></div>
          <div><p className="text-xs text-[var(--text-muted)]">Available</p><p className="text-lg font-bold text-[var(--accent-primary)]">{stock.availableQuantity}</p></div>
        </div>
      )}

      {selectedProductId && (
        <div className="flex items-center gap-3">
          <input
            type="number"
            min={1}
            value={qty}
            onChange={(e) => setQty(Math.max(1, Number(e.target.value)))}
            className="w-28 rounded-lg border border-[var(--border-strong)] px-3 py-2 text-sm"
          />
          {noInventory ? (
            <button onClick={() => createInvMutation.mutate()} className="rounded-lg bg-[#0B2B26] px-4 py-2 text-sm font-semibold text-white">
              Initialize Stock
            </button>
          ) : (
            <button onClick={() => addStockMutation.mutate()} className="rounded-lg bg-[#0B2B26] px-4 py-2 text-sm font-semibold text-white">
              Add Stock
            </button>
          )}
        </div>
      )}
    </div>
  );
}
