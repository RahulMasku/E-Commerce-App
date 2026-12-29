import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { cartApi, catalogApi, deliveryApi, inventoryApi } from '../api/services';
import { getErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export function ProductDetailPage() {
  const { productId } = useParams<{ productId: string }>();
  const [quantity, setQuantity] = useState(1);
  const [postalCode, setPostalCode] = useState('560001');
  const { isAuthenticated, isAdmin } = useAuth();
  const { showSuccess, showError } = useToast();
  const queryClient = useQueryClient();
  const navigate = useNavigate();

  const { data: product, isLoading, isError } = useQuery({
    queryKey: ['product', productId],
    queryFn: () => catalogApi.getProduct(productId!),
    enabled: !!productId,
  });

  const { data: stock } = useQuery({
    queryKey: ['inventory', productId],
    queryFn: () => inventoryApi.getStock(productId!),
    enabled: !!productId,
    retry: false,
  });

  const { data: deliveryCheck, isFetching: checkingDelivery } = useQuery({
    queryKey: ['serviceability', postalCode],
    queryFn: () => deliveryApi.checkServiceability(postalCode, 'IN'),
    enabled: postalCode.trim().length >= 5,
    retry: false,
  });

  const addToCartMutation = useMutation({
    mutationFn: () => cartApi.addItem(productId!, quantity),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['cart'] });
      showSuccess('Added to cart');
      navigate('/cart');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  if (isLoading) return <div className="p-8 text-center text-[var(--text-secondary)]">Loading product...</div>;
  if (isError || !product) return <div className="p-8 text-center text-rose-500">Product not found.</div>;

  const handleAdd = () => {
    if (!isAuthenticated) {
      navigate('/login');
      return;
    }
    addToCartMutation.mutate();
  };

  return (
    <div className="mx-auto max-w-4xl space-y-4">
      <Link to="/" className="inline-flex items-center gap-1.5 text-xs font-medium text-[var(--text-secondary)] hover:text-[var(--accent-primary)]">
        ← Back to Store
      </Link>

      <div className="liquid-card grid grid-cols-1 md:grid-cols-12 gap-6 rounded-3xl p-5 sm:p-7 items-center">
        <div className="md:col-span-5 space-y-3">
          <div className="flex h-60 sm:h-64 items-center justify-center rounded-2xl bg-white/75 p-4 overflow-hidden">
            {product.imageUrl ? (
              <img src={product.imageUrl} alt={product.name} className="h-full w-full object-contain" />
            ) : (
              <span className="text-2xl font-bold text-[#051F20]">{product.name.slice(0, 2).toUpperCase()}</span>
            )}
          </div>
          {product.images?.length > 0 && (
            <div className="flex gap-2 overflow-x-auto">
              {product.images.map((img) => (
                <img
                  key={img.id}
                  src={img.imageUrl}
                  alt={img.altText || product.name}
                  className="h-14 w-14 rounded-xl border border-[var(--border-subtle)] object-cover"
                />
              ))}
            </div>
          )}
        </div>

        <div className="md:col-span-7 flex flex-col justify-between space-y-4">
          <div>
            {product.brand && (
              <span className="inline-block rounded-full bg-[#235347]/15 dark:bg-[#8EB69B]/20 px-2.5 py-0.5 text-[11px] font-semibold uppercase tracking-wide text-[var(--accent-primary)]">
                {product.brand}
              </span>
            )}
            <h1 className="mt-2 font-editorial text-2xl sm:text-3xl font-bold text-[var(--text-primary)]">
              {product.name}
            </h1>
            <p className="mt-1 text-xs text-[var(--text-muted)]">SKU: {product.sku}</p>

            <p className="mt-3 text-2xl sm:text-3xl font-bold tabular-nums text-[var(--text-primary)]">
              {product.currency} {product.price.toFixed(2)}
            </p>

            <div className="mt-2.5">
              {stock ? (
                stock.inStock ? (
                  <span className="inline-flex items-center rounded-full bg-emerald-500/15 border border-emerald-500/30 px-2.5 py-0.5 text-xs font-semibold text-emerald-600 dark:text-emerald-300">
                    In Stock ({stock.availableQuantity} available)
                  </span>
                ) : (
                  <span className="inline-flex items-center rounded-full bg-rose-500/15 border border-rose-500/30 px-2.5 py-0.5 text-xs font-semibold text-rose-600 dark:text-rose-300">
                    Out of Stock
                  </span>
                )
              ) : (
                <span className="text-xs text-[var(--text-muted)]">Stock status unavailable</span>
              )}
            </div>

            <p className="mt-3 text-sm leading-relaxed text-[var(--text-secondary)]">
              {product.description || 'Quality verified product ready for instant checkout.'}
            </p>
          </div>

          {!isAdmin && (
            <div className="flex items-center gap-3 pt-4 border-t border-[var(--border-subtle)]">
              <input
                type="number"
                min={1}
                max={stock?.availableQuantity || 99}
                value={quantity}
                onChange={(e) => setQuantity(Math.max(1, Number(e.target.value)))}
                className="w-20 rounded-xl solid-panel px-3 py-2 text-sm text-[var(--text-primary)]"
              />
              <button
                type="button"
                disabled={addToCartMutation.isPending || (stock ? !stock.inStock : false)}
                onClick={handleAdd}
                className="flex-1 rounded-full bg-[#0B2B26] py-2.5 text-sm font-semibold text-[#DAF1DE] shadow-md hover:bg-[#163832] transition-all active:scale-[0.98] disabled:opacity-50 cursor-pointer"
              >
                {addToCartMutation.isPending ? 'Adding...' : 'Add to Cart'}
              </button>
            </div>
          )}

          {/* Demo Delivery Location Availability Checker */}
          <div className="pt-3 border-t border-[var(--border-subtle)] space-y-2">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-xs font-semibold text-[var(--text-secondary)]">
                Check Delivery Availability
              </span>
              <div className="flex flex-wrap gap-1">
                {['560001', '110001', '400001', '500001', '600001'].map((pin) => (
                  <button
                    key={pin}
                    type="button"
                    onClick={() => setPostalCode(pin)}
                    className={`rounded-full px-2 py-0.5 text-[10px] font-medium cursor-pointer ${
                      postalCode === pin
                        ? 'bg-[#0B2B26] text-[#DAF1DE]'
                        : 'solid-panel text-[var(--text-secondary)] hover:text-[var(--text-primary)]'
                    }`}
                  >
                    {pin}
                  </button>
                ))}
              </div>
            </div>
            <div className="flex items-center gap-2">
              <input
                type="text"
                value={postalCode}
                onChange={(e) => setPostalCode(e.target.value)}
                placeholder="Enter postal code (e.g. 560001)"
                className="w-40 rounded-xl solid-panel px-3 py-1.5 text-xs text-[var(--text-primary)]"
              />
              {checkingDelivery ? (
                <span className="text-xs text-[var(--text-muted)]">Checking...</span>
              ) : deliveryCheck ? (
                deliveryCheck.serviceable ? (
                  <span className="text-xs font-medium text-emerald-600 dark:text-emerald-300">
                    ✓ Deliverable ({deliveryCheck.availableMethods.map((m) => m.displayName).join(', ')})
                  </span>
                ) : (
                  <span className="text-xs font-medium text-rose-500">Not serviceable at {postalCode}</span>
                )
              ) : null}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
