import { useState } from 'react';
import { useTheme } from '../context/ThemeContext';
import { useToast } from '../context/ToastContext';
import { ConfirmDialog } from '../components/ConfirmDialog';
import {
  Badge,
  Breadcrumbs,
  Button,
  Checkbox,
  Combobox,
  DataTable,
  Drawer,
  EmptyState,
  FilterBar,
  GlassCard,
  IconButton,
  Input,
  Modal,
  Pagination,
  SearchInput,
  Select,
  Skeleton,
  StatCard,
  StockBadge,
  Switch,
  Tabs,
  type DataColumn,
} from '../components/ui';

interface DemoRow {
  id: string;
  sku: string;
  name: string;
  price: string;
  stock: 'IN_STOCK' | 'LOW_STOCK' | 'OUT_OF_STOCK' | 'NOT_AVAILABLE_IN_LOCATION' | 'UNAVAILABLE';
}

const DEMO_ROWS: DemoRow[] = [
  { id: '1', sku: 'MM-101', name: 'Quantum Smart Watch', price: '14999.00', stock: 'IN_STOCK' },
  { id: '2', sku: 'MM-102', name: 'Aero ANC Headphones', price: '8999.00', stock: 'LOW_STOCK' },
  { id: '3', sku: 'MM-103', name: 'Nova Mechanical Keyboard', price: '4499.00', stock: 'OUT_OF_STOCK' },
  { id: '4', sku: 'MM-104', name: 'Flux USB-C Hub', price: '1999.00', stock: 'NOT_AVAILABLE_IN_LOCATION' },
];

export function DevUiPage() {
  const { theme, toggleTheme } = useTheme();
  const { showSuccess, showError } = useToast();

  const [tab, setTab] = useState('controls');
  const [search, setSearch] = useState('');
  const [selectVal, setSelectVal] = useState('IN');
  const [comboVal, setComboVal] = useState('560001');
  const [checked, setChecked] = useState(true);
  const [switchOn, setSwitchOn] = useState(true);
  const [modalOpen, setModalOpen] = useState(false);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [page, setPage] = useState(0);
  const [selectedIds, setSelectedIds] = useState<string[]>(['1']);
  const [chips, setChips] = useState([
    { key: 'cat', label: 'Category', value: 'Electronics' },
    { key: 'loc', label: 'Location', value: '560001' },
  ]);

  const columns: DataColumn<DemoRow>[] = [
    { key: 'sku', header: 'SKU', sortable: true, filterable: true, render: (r) => <span className="font-mono text-xs">{r.sku}</span> },
    { key: 'name', header: 'Product', sortable: true, render: (r) => <span className="font-medium">{r.name}</span> },
    { key: 'price', header: 'Price (INR)', align: 'right', render: (r) => <span className="tabular-nums">{r.price}</span> },
    { key: 'stock', header: 'Availability', render: (r) => <StockBadge status={r.stock} /> },
  ];

  return (
    <div className="space-y-8">
      <GlassCard className="flex flex-wrap items-center justify-between gap-4">
        <div className="space-y-1">
          <Breadcrumbs items={[{ label: 'Dev', to: '/' }, { label: 'UI Design System' }]} />
          <h1 className="text-2xl font-bold">MegaMart Design System Showcase</h1>
          <p className="text-sm text-[var(--text-secondary)]">
            Active Theme: <strong className="text-[var(--accent-primary)] uppercase">{theme}</strong> · Press <kbd className="rounded border border-[var(--border-subtle)] px-1.5 py-0.5 text-xs">⌘K</kbd> or <kbd className="rounded border border-[var(--border-subtle)] px-1.5 py-0.5 text-xs">?</kbd>
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button variant="secondary" onClick={toggleTheme}>
            Toggle {theme === 'dark' ? 'Light' : 'Dark'} Theme
          </Button>
          <Button onClick={() => showSuccess('Saved preferences', { label: 'Undo', onClick: () => showError('Reverted') })}>
            Toast + Undo
          </Button>
        </div>
      </GlassCard>

      {/* Stat Cards */}
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard label="Active SKUs" value={1284} delta="+14% this week" sparkline={[12, 18, 15, 24, 22, 31, 38]} />
        <StatCard label="Pending Payment" value={42} delta="15m hold window" sparkline={[8, 6, 9, 11, 7, 10, 12]} />
        <StatCard label="Low Stock Alerts" value={7} delta="2 locations" />
        <StatCard label="Serviceable Zones" value={18} delta="99.4% SLA" />
      </section>

      {/* Badges & Buttons */}
      <GlassCard className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-lg font-semibold">Buttons, Badges & StockBadge</h2>
          <Tabs
            tabs={[
              { id: 'controls', label: 'Controls' },
              { id: 'table', label: 'DataTable' },
              { id: 'states', label: 'States' },
            ]}
            activeId={tab}
            onChange={setTab}
          />
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <Button variant="primary">Primary Action</Button>
          <Button variant="secondary">Secondary</Button>
          <Button variant="ghost">Ghost</Button>
          <Button variant="danger" onClick={() => setConfirmOpen(true)}>Deactivate</Button>
          <Button loading>Saving...</Button>
          <IconButton label="Open drawer" onClick={() => setDrawerOpen(true)}>☰</IconButton>
          <Button variant="secondary" onClick={() => setModalOpen(true)}>Open Modal</Button>
        </div>

        <div className="flex flex-wrap items-center gap-2.5 pt-2 border-t border-[var(--border-subtle)]">
          <Badge tone="cyan">Cyan Accent</Badge>
          <Badge tone="violet">Violet Accent</Badge>
          <StockBadge status="IN_STOCK" />
          <StockBadge status="LOW_STOCK" />
          <StockBadge status="OUT_OF_STOCK" />
          <StockBadge status="NOT_AVAILABLE_IN_LOCATION" />
          <StockBadge status="UNAVAILABLE" />
        </div>
      </GlassCard>

      {/* Form Controls & FilterBar */}
      <GlassCard className="space-y-5">
        <h2 className="text-lg font-semibold">Form Controls & FilterBar</h2>
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Input label="Product Name" placeholder="e.g. Smart Watch" hint="Shown in catalog & checkout" />
          <Input label="Unit Price" defaultValue="1499.00" error="Price must be positive" />
          <Select
            label="Country"
            value={selectVal}
            onChange={(e) => setSelectVal(e.target.value)}
            options={[
              { value: 'IN', label: 'India (IN)' },
              { value: 'US', label: 'United States (US)' },
            ]}
          />
          <Combobox
            label="Delivery Location"
            value={comboVal}
            onChange={setComboVal}
            options={[
              { value: '560001', label: '560001 — Bengaluru Central' },
              { value: '560103', label: '560103 — Bellandur' },
              { value: '400001', label: '400001 — Mumbai Fort' },
            ]}
          />
        </div>
        <div className="flex flex-wrap items-center gap-6">
          <Checkbox label="Enable in selected location" checked={checked} onChange={(e) => setChecked(e.target.checked)} />
          <Switch label="Auto-expire unpaid orders" checked={switchOn} onChange={setSwitchOn} />
          <SearchInput value={search} onChange={setSearch} placeholder="Debounced search..." className="w-64" />
        </div>
        <FilterBar
          chips={chips}
          onRemove={(k) => setChips((prev) => prev.filter((c) => c.key !== k))}
          onClearAll={() => setChips([])}
        />
      </GlassCard>

      {/* Solid Surface DataTable */}
      <section className="space-y-3">
        <h2 className="text-lg font-semibold">Dense Admin DataTable (Solid Surface)</h2>
        <DataTable
          rows={DEMO_ROWS}
          columns={columns}
          getRowId={(r) => r.id}
          selectable
          selectedIds={selectedIds}
          onSelectionChange={setSelectedIds}
          page={page}
          totalPages={3}
          onPageChange={setPage}
          rowActions={() => (
            <Button size="sm" variant="ghost" onClick={() => setDrawerOpen(true)}>
              Inspect
            </Button>
          )}
        />
      </section>

      {/* Skeleton, EmptyState & Pagination */}
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <GlassCard className="space-y-3">
          <h3 className="text-sm font-semibold">Skeleton Loaders</h3>
          <Skeleton className="h-6 w-1/3" />
          <Skeleton className="h-16 w-full" />
          <Pagination page={1} totalPages={5} onPageChange={() => {}} />
        </GlassCard>
        <EmptyState
          title="No items in this location"
          description="Assign stock to this delivery zone or switch to another warehouse."
          actionLabel="Assign Stock"
          onAction={() => showSuccess('Ready to assign stock')}
        />
      </div>

      <Modal
        open={modalOpen}
        title="Glass Modal Preview"
        onClose={() => setModalOpen(false)}
        footer={
          <>
            <Button variant="secondary" onClick={() => setModalOpen(false)}>Close</Button>
            <Button onClick={() => { setModalOpen(false); showSuccess('Modal confirmed'); }}>Confirm</Button>
          </>
        }
      >
        <p className="text-sm text-[var(--text-secondary)]">
          Glass modals maintain WCAG AA contrast in both dark and light themes and close on Escape.
        </p>
      </Modal>

      <Drawer open={drawerOpen} title="Glass Drawer Preview" onClose={() => setDrawerOpen(false)}>
        <p className="text-sm text-[var(--text-secondary)]">
          Use drawers for quick item inspection, stock adjustments, or filter panels.
        </p>
      </Drawer>

      <ConfirmDialog
        open={confirmOpen}
        title="Deactivate product?"
        message="Deactivating hides this product from customer search and prevents new cart additions. Existing orders are unaffected."
        confirmLabel="Deactivate"
        onConfirm={() => {
          setConfirmOpen(false);
          showSuccess('Product deactivated');
        }}
        onCancel={() => setConfirmOpen(false)}
      />
    </div>
  );
}
