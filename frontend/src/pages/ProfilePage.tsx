import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { customerApi } from '../api/services';
import { getErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { ConfirmDialog } from '../components/ConfirmDialog';

export function ProfilePage() {
  const { user } = useAuth();
  const { showSuccess, showError } = useToast();
  const queryClient = useQueryClient();

  const [fullName, setFullName] = useState('');
  const [phoneNumber, setPhoneNumber] = useState('');
  const [deleteTargetId, setDeleteTargetId] = useState<string | null>(null);
  const [editingAddressId, setEditingAddressId] = useState<string | null>(null);
  const [isEditingProfile, setIsEditingProfile] = useState(false);
  const [showAddressForm, setShowAddressForm] = useState(false);

  const emptyAddrForm = {
    fullName: '',
    phoneNumber: '',
    addressLine1: '',
    addressLine2: '',
    city: '',
    state: '',
    country: 'IN',
    postalCode: '',
    addressType: 'HOME' as 'HOME' | 'WORK' | 'OTHER',
    isDefault: false,
  };

  const [addrForm, setAddrForm] = useState(emptyAddrForm);

  const { data: profile, isError: profileMissing } = useQuery({
    queryKey: ['customerProfile'],
    queryFn: customerApi.getMyProfile,
    retry: false,
  });

  const { data: addresses } = useQuery({
    queryKey: ['addresses'],
    queryFn: customerApi.listAddresses,
    enabled: !!profile,
  });

  useEffect(() => {
    if (profile) {
      setFullName(profile.fullName);
      setPhoneNumber(profile.phoneNumber || '');
    } else if (user) {
      setFullName(user.fullName || '');
    }
  }, [profile, user]);

  const saveProfileMutation = useMutation({
    mutationFn: () =>
      profile
        ? customerApi.updateMyProfile({ fullName, phoneNumber: phoneNumber || undefined })
        : customerApi.createProfile({ email: user!.email, fullName, phoneNumber: phoneNumber || undefined }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['customerProfile'] });
      setIsEditingProfile(false);
      showSuccess('Profile saved');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  const saveAddressMutation = useMutation({
    mutationFn: () => {
      const payload = { ...addrForm, addressLine2: addrForm.addressLine2 || undefined };
      return editingAddressId
        ? customerApi.updateAddress(editingAddressId, payload)
        : customerApi.addAddress(payload);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['addresses'] });
      setAddrForm(emptyAddrForm);
      const wasEditing = !!editingAddressId;
      setEditingAddressId(null);
      setShowAddressForm(false);
      showSuccess(wasEditing ? 'Address updated' : 'Address added');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  const setDefaultMutation = useMutation({
    mutationFn: (id: string) => customerApi.setDefaultAddress(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['addresses'] });
      showSuccess('Default address updated');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  const deleteAddressMutation = useMutation({
    mutationFn: (id: string) => customerApi.deleteAddress(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['addresses'] });
      setDeleteTargetId(null);
      showSuccess('Address deleted');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  return (
    <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
      <section className="h-fit rounded-2xl border border-[var(--border-subtle)] liquid-card p-5 sm:p-6 space-y-4">
        <div className="flex items-center justify-between gap-2">
          <div>
            <h1 className="text-xl font-bold text-[var(--text-primary)]">
              {profileMissing ? 'Complete Your Customer Profile' : 'Customer Profile'}
            </h1>
            <p className="text-xs text-[var(--text-secondary)]">
              {profile && !isEditingProfile ? 'Your saved account details.' : 'Fill in your contact details.'}
            </p>
          </div>
          {profile && !isEditingProfile && (
            <button
              type="button"
              onClick={() => setIsEditingProfile(true)}
              className="rounded-full solid-panel px-3.5 py-1.5 text-xs font-semibold text-[var(--text-primary)] hover:border-[#235347] cursor-pointer"
            >
              Edit Profile
            </button>
          )}
        </div>

        {profile && !isEditingProfile ? (
          <div className="rounded-xl border border-[var(--border-subtle)] bg-white/45 dark:bg-[#051F20]/40 p-4 space-y-3 text-sm">
            <div>
              <span className="text-xs font-medium text-[var(--text-muted)]">Full Name</span>
              <p className="font-semibold text-[var(--text-primary)]">{profile.fullName}</p>
            </div>
            <div>
              <span className="text-xs font-medium text-[var(--text-muted)]">Email</span>
              <p className="text-[var(--text-secondary)]">{profile.email}</p>
            </div>
            <div>
              <span className="text-xs font-medium text-[var(--text-muted)]">Phone Number</span>
              <p className="text-[var(--text-secondary)]">{profile.phoneNumber || 'Not provided'}</p>
            </div>
          </div>
        ) : (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              saveProfileMutation.mutate();
            }}
            className="space-y-3"
          >
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--text-secondary)]">Email</label>
              <input disabled value={profile?.email || user?.email || ''} className="w-full rounded-xl solid-panel px-3 py-2 text-sm opacity-75" />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--text-secondary)]">Full Name *</label>
              <input
                required
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                className="w-full rounded-xl solid-panel px-3 py-2 text-sm text-[var(--text-primary)] focus:outline-none focus:ring-2 focus:ring-[#235347]/40"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--text-secondary)]">Phone Number (e.g. +919876543210)</label>
              <input
                value={phoneNumber}
                onChange={(e) => setPhoneNumber(e.target.value)}
                placeholder="+919876543210"
                className="w-full rounded-xl solid-panel px-3 py-2 text-sm text-[var(--text-primary)] focus:outline-none focus:ring-2 focus:ring-[#235347]/40"
              />
            </div>
            <div className="flex items-center gap-2 pt-1">
              <button
                type="submit"
                disabled={saveProfileMutation.isPending}
                className="rounded-full bg-[#0B2B26] px-5 py-2 text-sm font-semibold text-[#DAF1DE] hover:bg-[#163832] cursor-pointer disabled:opacity-50"
              >
                {saveProfileMutation.isPending ? 'Saving...' : 'Save Profile'}
              </button>
              {profile && (
                <button
                  type="button"
                  onClick={() => {
                    setFullName(profile.fullName);
                    setPhoneNumber(profile.phoneNumber || '');
                    setIsEditingProfile(false);
                  }}
                  className="rounded-full border border-[var(--border-strong)] px-4 py-2 text-sm font-medium text-[var(--text-primary)] hover:bg-white/15 cursor-pointer"
                >
                  Cancel
                </button>
              )}
            </div>
          </form>
        )}
      </section>

      <section className="rounded-2xl border border-[var(--border-subtle)] liquid-card p-5 sm:p-6 space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-xl font-bold text-[var(--text-primary)]">Delivery Addresses</h2>
            <p className="text-xs text-[var(--text-secondary)]">
              {addresses && addresses.length > 0
                ? `${addresses.length} saved address${addresses.length > 1 ? 'es' : ''} ready for checkout.`
                : 'Add your delivery address to continue.'}
            </p>
          </div>
          {profile && !showAddressForm && !editingAddressId && (
            <button
              type="button"
              onClick={() => {
                setAddrForm(emptyAddrForm);
                setShowAddressForm(true);
              }}
              className="rounded-full bg-[#0B2B26] px-4 py-1.5 text-xs font-semibold text-[#DAF1DE] hover:bg-[#163832] cursor-pointer"
            >
              + Add Address
            </button>
          )}
        </div>

        {profile && ((addresses && addresses.length === 0) || showAddressForm || !!editingAddressId) && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              saveAddressMutation.mutate();
            }}
            className="rounded-xl border border-[var(--border-subtle)] bg-white/50 dark:bg-[#051F20]/45 p-4 space-y-3.5"
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <span className="h-2 w-2 rounded-full bg-[#235347] dark:bg-[#8EB69B]" />
                <h3 className="text-sm font-semibold text-[var(--text-primary)]">
                  {editingAddressId ? 'Edit Delivery Address' : 'Add New Address'}
                </h3>
              </div>
              {!editingAddressId && (fullName || phoneNumber) && (
                <button
                  type="button"
                  onClick={() =>
                    setAddrForm((prev) => ({
                      ...prev,
                      fullName: fullName || prev.fullName,
                      phoneNumber: phoneNumber || prev.phoneNumber,
                    }))
                  }
                  className="text-xs font-medium text-[var(--accent-primary)] hover:underline cursor-pointer"
                >
                  Use Profile Name &amp; Phone
                </button>
              )}
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div>
                <label className="mb-1 block text-xs font-medium text-[var(--text-secondary)]">
                  Recipient Name *
                </label>
                <input
                  required
                  placeholder="Full name"
                  value={addrForm.fullName}
                  onChange={(e) => setAddrForm({ ...addrForm, fullName: e.target.value })}
                  className="w-full rounded-xl solid-panel px-3 py-2 text-sm text-[var(--text-primary)] focus:outline-none focus:ring-2 focus:ring-[#235347]/40"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[var(--text-secondary)]">
                  Phone Number *
                </label>
                <input
                  required
                  placeholder="+919876543210"
                  value={addrForm.phoneNumber}
                  onChange={(e) => setAddrForm({ ...addrForm, phoneNumber: e.target.value })}
                  className="w-full rounded-xl solid-panel px-3 py-2 text-sm text-[var(--text-primary)] focus:outline-none focus:ring-2 focus:ring-[#235347]/40"
                />
              </div>

              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs font-medium text-[var(--text-secondary)]">
                  Street / House / Building *
                </label>
                <input
                  required
                  placeholder="House no., street, area"
                  value={addrForm.addressLine1}
                  onChange={(e) => setAddrForm({ ...addrForm, addressLine1: e.target.value })}
                  className="w-full rounded-xl solid-panel px-3 py-2 text-sm text-[var(--text-primary)] focus:outline-none focus:ring-2 focus:ring-[#235347]/40"
                />
              </div>

              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs font-medium text-[var(--text-secondary)]">
                  Apartment / Landmark (optional)
                </label>
                <input
                  placeholder="Floor, apartment, or nearby landmark"
                  value={addrForm.addressLine2}
                  onChange={(e) => setAddrForm({ ...addrForm, addressLine2: e.target.value })}
                  className="w-full rounded-xl solid-panel px-3 py-2 text-sm text-[var(--text-primary)] focus:outline-none focus:ring-2 focus:ring-[#235347]/40"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-[var(--text-secondary)]">
                  City *
                </label>
                <input
                  required
                  placeholder="e.g. Bengaluru"
                  value={addrForm.city}
                  onChange={(e) => setAddrForm({ ...addrForm, city: e.target.value })}
                  className="w-full rounded-xl solid-panel px-3 py-2 text-sm text-[var(--text-primary)] focus:outline-none focus:ring-2 focus:ring-[#235347]/40"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[var(--text-secondary)]">
                  State *
                </label>
                <input
                  required
                  placeholder="e.g. Karnataka"
                  value={addrForm.state}
                  onChange={(e) => setAddrForm({ ...addrForm, state: e.target.value })}
                  className="w-full rounded-xl solid-panel px-3 py-2 text-sm text-[var(--text-primary)] focus:outline-none focus:ring-2 focus:ring-[#235347]/40"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-[var(--text-secondary)]">
                  Postal Code *
                </label>
                <input
                  required
                  placeholder="e.g. 560001"
                  value={addrForm.postalCode}
                  onChange={(e) => setAddrForm({ ...addrForm, postalCode: e.target.value })}
                  className="w-full rounded-xl solid-panel px-3 py-2 text-sm text-[var(--text-primary)] focus:outline-none focus:ring-2 focus:ring-[#235347]/40"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[var(--text-secondary)]">
                  Country Code *
                </label>
                <input
                  required
                  placeholder="IN"
                  maxLength={2}
                  value={addrForm.country}
                  onChange={(e) => setAddrForm({ ...addrForm, country: e.target.value.toUpperCase() })}
                  className="w-full rounded-xl solid-panel px-3 py-2 text-sm uppercase text-[var(--text-primary)] focus:outline-none focus:ring-2 focus:ring-[#235347]/40"
                />
              </div>

              <div className="sm:col-span-2 flex flex-wrap items-center justify-between gap-3 pt-1">
                <div className="flex items-center gap-1.5">
                  <span className="mr-1 text-xs font-medium text-[var(--text-secondary)]">Label:</span>
                  {(['HOME', 'WORK', 'OTHER'] as const).map((type) => (
                    <button
                      key={type}
                      type="button"
                      onClick={() => setAddrForm({ ...addrForm, addressType: type })}
                      className={`rounded-full px-3 py-1 text-xs font-semibold transition-all cursor-pointer ${
                        addrForm.addressType === type
                          ? 'bg-[#0B2B26] text-[#DAF1DE] shadow-xs'
                          : 'solid-panel text-[var(--text-secondary)] hover:text-[var(--text-primary)]'
                      }`}
                    >
                      {type}
                    </button>
                  ))}
                </div>

                <label className="inline-flex items-center gap-2 text-xs font-medium text-[var(--text-secondary)] cursor-pointer select-none">
                  <input
                    type="checkbox"
                    checked={addrForm.isDefault}
                    onChange={(e) => setAddrForm({ ...addrForm, isDefault: e.target.checked })}
                    className="h-4 w-4 rounded accent-[#0B2B26]"
                  />
                  Set as default
                </label>
              </div>
            </div>

            <div className="flex items-center gap-2 pt-1">
              <button
                type="submit"
                disabled={saveAddressMutation.isPending}
                className="rounded-full bg-[#0B2B26] px-5 py-2 text-sm font-semibold text-[#DAF1DE] shadow-sm hover:bg-[#163832] transition-all cursor-pointer disabled:opacity-50"
              >
                {saveAddressMutation.isPending
                  ? 'Saving...'
                  : editingAddressId
                    ? 'Save Changes'
                    : 'Add Address'}
              </button>
              {(editingAddressId || (addresses && addresses.length > 0)) && (
                <button
                  type="button"
                  onClick={() => {
                    setEditingAddressId(null);
                    setShowAddressForm(false);
                    setAddrForm(emptyAddrForm);
                  }}
                  className="rounded-full border border-[var(--border-strong)] px-4 py-2 text-sm font-medium text-[var(--text-primary)] hover:bg-white/15 transition-colors cursor-pointer"
                >
                  Cancel
                </button>
              )}
            </div>
          </form>
        )}

        {addresses && addresses.length > 0 && (
          <div className="space-y-3">
            <h3 className="text-sm font-semibold text-[var(--text-primary)]">Saved Addresses</h3>
            <div className="space-y-2.5">
              {addresses.map((a) => {
                const isEditingThis = editingAddressId === a.id;
                return (
                  <div
                    key={a.id}
                    className={`rounded-xl border p-3.5 text-sm transition-all ${
                      isEditingThis
                        ? 'border-[#235347] bg-[#DAF1DE]/40 dark:bg-[#163832]/50 ring-2 ring-[#235347]/25'
                        : 'border-[var(--border-subtle)] bg-white/40 dark:bg-[#051F20]/35'
                    }`}
                  >
                    <div className="flex flex-wrap items-start justify-between gap-2">
                      <div className="min-w-0 flex-1 space-y-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-semibold text-[var(--text-primary)]">{a.fullName}</span>
                          <span className="rounded-full solid-panel px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-[var(--text-secondary)]">
                            {a.addressType}
                          </span>
                          {a.isDefault && (
                            <span className="rounded-full bg-emerald-500/15 border border-emerald-500/30 px-2 py-0.5 text-[10px] font-semibold text-emerald-700 dark:text-emerald-300">
                              Default
                            </span>
                          )}
                          {isEditingThis && (
                            <span className="rounded-full bg-[#0B2B26] px-2 py-0.5 text-[10px] font-semibold text-[#DAF1DE]">
                              Editing
                            </span>
                          )}
                        </div>
                        <p className="text-xs sm:text-sm text-[var(--text-secondary)] break-words leading-relaxed">
                          {a.addressLine1}
                          {a.addressLine2 ? `, ${a.addressLine2}` : ''}, {a.city}, {a.state} {a.postalCode}, {a.country}
                        </p>
                        <p className="text-xs text-[var(--text-muted)]">{a.phoneNumber}</p>
                      </div>
                    </div>

                    <div className="mt-3 flex flex-wrap items-center gap-2 border-t border-[var(--border-subtle)] pt-2.5 text-xs">
                      <button
                        type="button"
                        onClick={() => {
                          setEditingAddressId(a.id);
                          setAddrForm({
                            fullName: a.fullName,
                            phoneNumber: a.phoneNumber,
                            addressLine1: a.addressLine1,
                            addressLine2: a.addressLine2 || '',
                            city: a.city,
                            state: a.state,
                            country: a.country || 'IN',
                            postalCode: a.postalCode,
                            addressType: a.addressType,
                            isDefault: a.isDefault,
                          });
                        }}
                        className="rounded-full solid-panel px-3 py-1 font-medium text-[var(--text-primary)] hover:border-[#235347] cursor-pointer"
                      >
                        Edit
                      </button>
                      {!a.isDefault && (
                        <button
                          type="button"
                          onClick={() => setDefaultMutation.mutate(a.id)}
                          className="rounded-full solid-panel px-3 py-1 font-medium text-[var(--accent-primary)] hover:border-[#235347] cursor-pointer"
                        >
                          Set Default
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={() => setDeleteTargetId(a.id)}
                        className="ml-auto rounded-full px-3 py-1 font-medium text-rose-600 hover:bg-rose-500/10 cursor-pointer"
                      >
                        Delete
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        )}
      </section>

      <ConfirmDialog
        open={!!deleteTargetId}
        title="Delete Address"
        message="Are you sure you want to remove this delivery address?"
        confirmLabel="Delete"
        onConfirm={() => deleteTargetId && deleteAddressMutation.mutate(deleteTargetId)}
        onCancel={() => setDeleteTargetId(null)}
      />
    </div>
  );
}
