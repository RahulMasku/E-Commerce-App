import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { cartApi, customerApi, deliveryApi, orderApi } from '../api/services';
import { getErrorMessage } from '../api/client';
import { useToast } from '../context/ToastContext';

export function CheckoutPage() {
  const [selectedAddressId, setSelectedAddressId] = useState('');
  const [deliveryMethodCode, setDeliveryMethodCode] = useState('STANDARD');
  const [idempotencyKey] = useState(() => crypto.randomUUID());
  const { showSuccess, showError } = useToast();
  const queryClient = useQueryClient();
  const navigate = useNavigate();

  const { data: cart, isLoading: cartLoading } = useQuery({
    queryKey: ['cart'],
    queryFn: cartApi.getCart,
  });

  const { data: addresses, isLoading: addrLoading } = useQuery({
    queryKey: ['addresses'],
    queryFn: customerApi.listAddresses,
  });

  useEffect(() => {
    if (addresses && addresses.length > 0 && !selectedAddressId) {
      const def = addresses.find((a) => a.isDefault) || addresses[0];
      setSelectedAddressId(def.id);
    }
  }, [addresses, selectedAddressId]);

  const selectedAddress = addresses?.find((a) => a.id === selectedAddressId);

  const { data: serviceability } = useQuery({
    queryKey: ['serviceability', selectedAddress?.postalCode, selectedAddress?.country],
    queryFn: () => deliveryApi.checkServiceability(selectedAddress!.postalCode, selectedAddress!.country),
    enabled: !!selectedAddress,
  });

  useEffect(() => {
    if (serviceability?.availableMethods?.length) {
      const exists = serviceability.availableMethods.some((m) => m.code === deliveryMethodCode);
      if (!exists) {
        setDeliveryMethodCode(serviceability.availableMethods[0].code);
      }
    }
  }, [serviceability, deliveryMethodCode]);

  const { data: quote } = useQuery({
    queryKey: ['deliveryQuote', selectedAddress?.postalCode, selectedAddress?.country, cart?.subtotal, deliveryMethodCode],
    queryFn: () =>
      deliveryApi.getQuote({
        postalCode: selectedAddress!.postalCode,
        country: selectedAddress!.country,
        orderSubtotal: cart!.subtotal,
        deliveryMethodCode,
      }),
    enabled: !!selectedAddress && !!cart && !!serviceability?.serviceable,
  });

  const checkoutMutation = useMutation({
    mutationFn: () => orderApi.checkout(selectedAddressId, deliveryMethodCode, idempotencyKey),
    onSuccess: (order) => {
      queryClient.invalidateQueries({ queryKey: ['cart'] });
      queryClient.invalidateQueries({ queryKey: ['orders'] });
      showSuccess(`Order ${order.orderNumber} created`);
      navigate(`/orders/${order.orderId}/confirmation`, { state: { order } });
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  if (cartLoading || addrLoading) {
    return <div className="p-8 text-center text-[var(--text-muted)]">Preparing checkout...</div>;
  }

  if (!cart || cart.items.length === 0) {
    return (
      <div className="rounded-xl border border-[var(--border-subtle)] liquid-card p-8 text-center">
        <p className="text-sm text-[var(--text-secondary)]">Your cart is empty.</p>
        <Link to="/" className="mt-3 inline-block text-sm font-semibold text-[var(--accent-primary)]">Back to Catalog</Link>
      </div>
    );
  }

  const deliveryFee = quote?.serviceable && quote.deliveryFee != null ? quote.deliveryFee : 0;
  const total = cart.subtotal + deliveryFee;

  return (
    <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
      <div className="lg:col-span-2 space-y-6">
        <section className="rounded-xl border border-[var(--border-subtle)] liquid-card p-5 space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-semibold">1. Delivery Address</h2>
            <Link to="/profile" className="text-sm font-medium text-[var(--accent-primary)] hover:underline">
              Manage Addresses
            </Link>
          </div>
          {!addresses || addresses.length === 0 ? (
            <p className="text-sm text-amber-700 bg-amber-50 rounded-lg p-3">
              No saved addresses. Please add a delivery address in your profile first.
            </p>
          ) : (
            <div className="space-y-2">
              {addresses.map((addr) => (
                <label
                  key={addr.id}
                  className={`flex items-start gap-3 rounded-lg border p-3 cursor-pointer ${
                    selectedAddressId === addr.id ? 'border-[#235347] bg-[#DAF1DE]/45 dark:bg-[#163832]/55/40' : 'border-[var(--border-subtle)]'
                  }`}
                >
                  <input
                    type="radio"
                    name="address"
                    checked={selectedAddressId === addr.id}
                    onChange={() => setSelectedAddressId(addr.id)}
                    className="mt-1"
                  />
                  <div className="text-sm">
                    <p className="font-semibold text-[var(--text-primary)]">
                      {addr.fullName} ({addr.addressType}) {addr.isDefault && '• Default'}
                    </p>
                    <p className="text-[var(--text-secondary)]">
                      {addr.addressLine1}, {addr.city}, {addr.state} {addr.postalCode}, {addr.country}
                    </p>
                    <p className="text-xs text-[var(--text-muted)]">Phone: {addr.phoneNumber}</p>
                  </div>
                </label>
              ))}
            </div>
          )}
        </section>

        <section className="rounded-xl border border-[var(--border-subtle)] liquid-card p-5 space-y-3">
          <h2 className="text-lg font-semibold">2. Delivery Method</h2>
          {selectedAddress && serviceability && !serviceability.serviceable && (
            <div className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">
              Postal code <strong>{selectedAddress.postalCode}</strong> is currently not serviceable.
            </div>
          )}
          {serviceability?.serviceable && (
            <div className="space-y-2">
              {serviceability.availableMethods.map((m) => (
                <label
                  key={m.code}
                  className={`flex items-center justify-between rounded-lg border p-3 cursor-pointer ${
                    deliveryMethodCode === m.code ? 'border-[#235347] bg-[#DAF1DE]/45 dark:bg-[#163832]/55/40' : 'border-[var(--border-subtle)]'
                  }`}
                >
                  <div className="flex items-center gap-3 text-sm">
                    <input
                      type="radio"
                      name="method"
                      checked={deliveryMethodCode === m.code}
                      onChange={() => setDeliveryMethodCode(m.code)}
                    />
                    <div>
                      <p className="font-semibold">{m.displayName}</p>
                      <p className="text-xs text-[var(--text-muted)]">
                        Estimated {m.estimatedMinDays}–{m.estimatedMaxDays} days
                      </p>
                    </div>
                  </div>
                </label>
              ))}
            </div>
          )}
        </section>
      </div>

      <div className="h-fit rounded-xl border border-[var(--border-subtle)] liquid-card p-5 space-y-4">
        <h2 className="text-lg font-semibold">Order Summary</h2>
        <div className="space-y-2 text-sm">
          {cart.items.map((i) => (
            <div key={i.productId} className="flex justify-between text-[var(--text-secondary)]">
              <span>{i.productName} x {i.quantity}</span>
              <span>{cart.currency} {i.lineTotal.toFixed(2)}</span>
            </div>
          ))}
        </div>
        <hr className="border-[var(--border-subtle)]" />
        <div className="space-y-1 text-sm">
          <div className="flex justify-between">
            <span>Subtotal</span>
            <span>{cart.currency} {cart.subtotal.toFixed(2)}</span>
          </div>
          <div className="flex justify-between">
            <span>Delivery Fee</span>
            <span>{quote?.serviceable ? `${cart.currency} ${deliveryFee.toFixed(2)}` : '—'}</span>
          </div>
          <div className="flex justify-between pt-2 text-base font-bold text-[var(--text-primary)]">
            <span>Total</span>
            <span>{cart.currency} {total.toFixed(2)}</span>
          </div>
        </div>
        <button
          type="button"
          disabled={!selectedAddressId || !quote?.serviceable || checkoutMutation.isPending}
          onClick={() => checkoutMutation.mutate()}
          className="w-full rounded-lg bg-[#0B2B26] py-2.5 text-sm font-semibold text-white hover:bg-[#163832] disabled:opacity-50"
        >
          {checkoutMutation.isPending ? 'Placing Order...' : 'Place Order'}
        </button>
        <p className="text-xs text-[var(--text-muted)]">
          Successful checkout reserves stock for 15 minutes and creates your order in <strong>PENDING_PAYMENT</strong> state.
        </p>
      </div>
    </div>
  );
}
