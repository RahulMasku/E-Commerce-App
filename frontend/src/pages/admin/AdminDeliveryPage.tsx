import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { deliveryApi } from '../../api/services';
import { getErrorMessage } from '../../api/client';
import { useToast } from '../../context/ToastContext';

export function AdminDeliveryPage() {
  const { showSuccess, showError } = useToast();
  const queryClient = useQueryClient();

  const [zoneName, setZoneName] = useState('');
  const [zoneCode, setZoneCode] = useState('');
  const [pcZoneId, setPcZoneId] = useState('');
  const [postalCode, setPostalCode] = useState('');
  const [ruleForm, setRuleForm] = useState({ zoneId: '', methodId: '', baseFee: '50', threshold: '1000' });

  const { data: zones } = useQuery({ queryKey: ['deliveryZones'], queryFn: deliveryApi.listZones });
  const { data: methods } = useQuery({ queryKey: ['deliveryMethods'], queryFn: deliveryApi.listMethods });
  const { data: rules } = useQuery({ queryKey: ['deliveryRules'], queryFn: deliveryApi.listFeeRules });

  const createZoneMutation = useMutation({
    mutationFn: () => deliveryApi.createZone({ name: zoneName, code: zoneCode, country: 'IN', active: true }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['deliveryZones'] });
      setZoneName(''); setZoneCode('');
      showSuccess('Delivery zone created');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  const addPcMutation = useMutation({
    mutationFn: () => deliveryApi.addPostalCode({ zoneId: pcZoneId, postalCode, country: 'IN', active: true }),
    onSuccess: () => {
      setPostalCode('');
      showSuccess('Postal code added');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  const createRuleMutation = useMutation({
    mutationFn: () => deliveryApi.createFeeRule({
      zoneId: ruleForm.zoneId,
      methodId: ruleForm.methodId,
      baseFee: Number(ruleForm.baseFee),
      freeDeliveryThreshold: ruleForm.threshold ? Number(ruleForm.threshold) : undefined,
      active: true,
    }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['deliveryRules'] });
      showSuccess('Delivery fee rule created');
    },
    onError: (err) => showError(getErrorMessage(err)),
  });

  return (
    <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
      <section className="rounded-xl border border-[var(--border-subtle)] liquid-card p-5 space-y-4">
        <h2 className="text-lg font-semibold">Delivery Zones & Postal Codes</h2>
        <form onSubmit={(e) => { e.preventDefault(); createZoneMutation.mutate(); }} className="flex gap-2">
          <input required placeholder="Zone Name" value={zoneName} onChange={(e) => setZoneName(e.target.value)}
            className="flex-1 rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
          <input required placeholder="CODE" value={zoneCode} onChange={(e) => setZoneCode(e.target.value)}
            className="w-28 rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
          <button type="submit" className="rounded-lg bg-[#0B2B26] px-3 py-1.5 text-sm font-semibold text-white">Add Zone</button>
        </form>

        <form onSubmit={(e) => { e.preventDefault(); addPcMutation.mutate(); }} className="flex gap-2">
          <select required value={pcZoneId} onChange={(e) => setPcZoneId(e.target.value)}
            className="flex-1 rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm">
            <option value="">Select Zone</option>
            {zones?.map((z) => <option key={z.id} value={z.id}>{z.name}</option>)}
          </select>
          <input required placeholder="Postal Code" value={postalCode} onChange={(e) => setPostalCode(e.target.value)}
            className="w-32 rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
          <button type="submit" className="rounded-lg bg-slate-900 px-3 py-1.5 text-sm font-semibold text-white">Add Code</button>
        </form>
      </section>

      <section className="rounded-xl border border-[var(--border-subtle)] liquid-card p-5 space-y-4">
        <h2 className="text-lg font-semibold">Delivery Fee Rules ({rules?.length ?? 0})</h2>
        <form onSubmit={(e) => { e.preventDefault(); createRuleMutation.mutate(); }} className="grid grid-cols-2 gap-2">
          <select required value={ruleForm.zoneId} onChange={(e) => setRuleForm({ ...ruleForm, zoneId: e.target.value })}
            className="rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm">
            <option value="">Select Zone</option>
            {zones?.map((z) => <option key={z.id} value={z.id}>{z.name}</option>)}
          </select>
          <select required value={ruleForm.methodId} onChange={(e) => setRuleForm({ ...ruleForm, methodId: e.target.value })}
            className="rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm">
            <option value="">Select Method</option>
            {methods?.map((m) => <option key={m.id} value={m.id}>{m.displayName}</option>)}
          </select>
          <input required type="number" step="0.01" placeholder="Base Fee" value={ruleForm.baseFee}
            onChange={(e) => setRuleForm({ ...ruleForm, baseFee: e.target.value })}
            className="rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
          <input type="number" step="0.01" placeholder="Free Threshold" value={ruleForm.threshold}
            onChange={(e) => setRuleForm({ ...ruleForm, threshold: e.target.value })}
            className="rounded-lg border border-[var(--border-strong)] px-3 py-1.5 text-sm" />
          <button type="submit" className="col-span-2 rounded-lg bg-[#0B2B26] py-2 text-sm font-semibold text-white">
            Save Fee Rule
          </button>
        </form>
      </section>
    </div>
  );
}
