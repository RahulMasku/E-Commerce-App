import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { cartApi } from '../api/services';
import { getErrorMessage } from '../api/client';
import { useToast } from '../context/ToastContext';

export function CartPage() {
  const { showSuccess, showError } = useToast();
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const [busyId, setBusyId] = useState<string | null>(null);

  const { data: cart, isLoading } = useQuery({
    queryKey: ['cart'],
    queryFn: cartApi.getCart,
  });

  const updateMutation = useMutation({
    mutationFn: ({ productId, quantity }: { productId: string; quantity: number }) =>
      cartApi.updateItem(productId, quantity),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['cart'] }),
    onError: (err) => showError(getErrorMessage(err)),
    onSettled: () => setBusyId(null),
  });

  const removeMutation = useMutation({
    mutationFn: (productId: string) => cartApi.removeItem(productId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['cart'] });
      showSuccess('Item removed');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  const clearMutation = useMutation({
    mutationFn: cartApi.clearCart,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['cart'] });
      showSuccess('Cart cleared');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  if (isLoading) return <div className="p-8 text-center text-[var(--text-muted)]">Loading cart...</div>;

  if (!cart || cart.items.length === 0) {
    return (
      <div className="rounded-2xl border border-[var(--border-subtle)] liquid-card p-10 text-center">
        <h2 className="text-lg font-semibold text-[var(--text-primary)]">Your cart is empty</h2>
        <p className="mt-1 text-sm text-[var(--text-muted)]">Browse the catalog to add items.</p>
        <Link to="/" className="mt-4 inline-block rounded-lg bg-[#0B2B26] px-4 py-2 text-sm font-semibold text-white">
          Browse Catalog
        </Link>
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
      <div className="lg:col-span-2 space-y-3">
        <div className="flex items-center justify-between">
          <h1 className="text-xl font-bold text-[var(--text-primary)]">Shopping Cart ({cart.totalQuantity} items)</h1>
          <button
            onClick={() => clearMutation.mutate()}
            className="text-sm font-medium text-rose-600 hover:underline"
          >
            Clear Cart
          </button>
        </div>

        {cart.items.map((item) => (
          <div
            key={item.productId}
            className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 rounded-xl border border-[var(--border-subtle)] liquid-card p-4"
          >
            <div>
              <Link to={`/products/${item.productId}`} className="font-semibold text-[var(--text-primary)] hover:text-[var(--accent-primary)]">
                {item.productName}
              </Link>
              <p className="text-xs text-[var(--text-muted)]">SKU: {item.sku}</p>
              <p className="mt-1 text-sm font-medium text-[var(--text-secondary)]">
                {item.currency} {item.unitPrice.toFixed(2)} each
              </p>
              {!item.available && (
                <span className="mt-1 inline-block text-xs font-medium text-rose-600">
                  Unavailable / Inactive
                </span>
              )}
            </div>

            <div className="flex items-center gap-3">
              <button
                disabled={item.quantity <= 1 || busyId === item.productId}
                onClick={() => {
                  setBusyId(item.productId);
                  updateMutation.mutate({ productId: item.productId, quantity: item.quantity - 1 });
                }}
                className="h-8 w-8 rounded border border-[var(--border-strong)] text-sm disabled:opacity-40"
              >
                -
              </button>
              <span className="w-6 text-center text-sm font-medium">{item.quantity}</span>
              <button
                disabled={busyId === item.productId}
                onClick={() => {
                  setBusyId(item.productId);
                  updateMutation.mutate({ productId: item.productId, quantity: item.quantity + 1 });
                }}
                className="h-8 w-8 rounded border border-[var(--border-strong)] text-sm"
              >
                +
              </button>
              <span className="w-24 text-right text-sm font-semibold">
                {item.currency} {item.lineTotal.toFixed(2)}
              </span>
              <button
                onClick={() => removeMutation.mutate(item.productId)}
                className="text-xs font-medium text-rose-600 hover:underline"
              >
                Remove
              </button>
            </div>
          </div>
        ))}
      </div>

      <div className="h-fit rounded-xl border border-[var(--border-subtle)] liquid-card p-5 space-y-4">
        <h2 className="text-lg font-semibold text-[var(--text-primary)]">Cart Summary</h2>
        <div className="flex justify-between text-sm text-[var(--text-secondary)]">
          <span>Subtotal</span>
          <span className="font-semibold text-[var(--text-primary)]">{cart.currency} {cart.subtotal.toFixed(2)}</span>
        </div>
        <p className="text-xs text-[var(--text-muted)]">
          Delivery fee is calculated at checkout based on your selected address.
        </p>
        <button
          type="button"
          disabled={cart.hasUnavailableItems}
          onClick={() => navigate('/checkout')}
          className="w-full rounded-lg bg-[#0B2B26] py-2.5 text-sm font-semibold text-white hover:bg-[#163832] disabled:opacity-50"
        >
          Proceed to Checkout
        </button>
      </div>
    </div>
  );
}
