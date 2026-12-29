# MegaMart Design System

**Aesthetic:** Clean sci-fi control panel — high-clarity glass surfaces, subtle radial cyan/violet atmosphere, crisp 1px borders, tabular numbers, and fast 150–250ms micro-interactions. Readability always wins over decoration.

---

## 1. Themes & Color Tokens

Both themes are defined via CSS variables in `frontend/src/index.css` (`[data-theme="dark"]` default and `[data-theme="light"]`) and toggled via `ThemeContext` (persisted per user in `localStorage`).

| Token | Dark Theme (Default) | Light Theme | Usage |
|---|---|---|---|
| `--bg-canvas` | `#070b14` | `#f4f7fb` | Root page background |
| `--bg-elevated` | `#0d1424` | `#ffffff` | Solid admin tables & inputs |
| `--bg-glass` | `rgba(13, 20, 36, 0.72)` | `rgba(255, 255, 255, 0.82)` | Cards, panels, modals, drawers |
| `--border-subtle` | `rgba(148, 163, 184, 0.18)` | `rgba(15, 23, 42, 0.12)` | 1px card/table/input borders |
| `--text-primary` | `#f1f5f9` | `#0f172a` | Headings & primary copy (WCAG AA+) |
| `--text-secondary` | `#94a3b8` | `#475569` | Labels, metadata, captions (WCAG AA+) |
| `--accent-primary` | `#06b6d4` (Cyan 500) | `#0891b2` (Cyan 600) | Primary CTAs, focus rings, active nav |
| `--accent-secondary` | `#8b5cf6` (Violet 500) | `#7c3aed` (Violet 600) | Gradients & secondary highlights |

### Background Atmosphere
- **Dark:** Deep navy/near-black `#070b14` with subtle top-left cyan and top-right violet radial glows + faint 32px grid lines (`rgba(148, 163, 184, 0.05)`).
- **Light:** Crisp cool slate `#f4f7fb` with soft cyan/violet ambient tint + faint 32px grid lines (`rgba(15, 23, 42, 0.035)`).

---

## 2. Typography & Spacing
- **Headings:** `'Space Grotesk', ui-sans-serif, system-ui, sans-serif`
- **Body:** `'Inter', ui-sans-serif, system-ui, sans-serif`
- **Numeric Alignment:** `.tabular-nums` (`font-variant-numeric: tabular-nums`) on all prices, stock quantities, order totals, and dashboard KPIs.
- **Radius:** `12px` (`rounded-xl`) for controls/inputs/buttons; `16px` (`rounded-2xl`) for cards, modals, and drawers.
- **Spacing:** 8px grid (`gap-2`, `gap-4`, `gap-6`, `p-4`, `p-6`).
- **Motion:** `150ms–250ms` cubic-bezier transitions on hover lift, button active press (`active:scale-[0.98]`), and modal/drawer entry; disabled automatically under `@media (prefers-reduced-motion: reduce)`.

---

## 3. Stock & Domain Status Badges

All stock status codes map through **one** component (`StockBadge` in `frontend/src/components/ui/StockBadge.tsx`):

| Backend Status | Label | Color |
|---|---|---|
| `IN_STOCK` | `In Stock` | Emerald (green glow) |
| `LOW_STOCK` | `Low Stock` | Amber (amber glow) |
| `OUT_OF_STOCK` | `Out of Stock` | Rose (red glow) |
| `NOT_AVAILABLE_IN_LOCATION` | `Not Available Here` | Slate (gray) |
| `UNAVAILABLE` | `Unavailable` | Slate (gray) |

---

## 4. Shared Component Library (`frontend/src/components/ui/`)

- **Actions:** `Button`, `IconButton`
- **Form Controls:** `Input`, `Select`, `Combobox`, `Checkbox`, `Switch`, `SearchInput` (debounced)
- **Surfaces & Display:** `GlassCard`, `Badge`, `StockBadge`, `StatCard` (optional SVG sparkline), `Skeleton`, `EmptyState`, `Breadcrumbs`, `Pagination`
- **Data & Filtering:** `DataTable` (sorting, server-side pagination, column filters, row actions, sticky header, bulk select), `FilterBar` (with removable chips)
- **Overlays & Navigation:** `Modal`, `ConfirmDialog` (explicit consequence text), `Drawer`, `Tabs`, `Toast` (success, error, optional Undo action), `CommandPalette` (`Ctrl/Cmd+K` + `?` keyboard shortcut help)

---

## 5. App Shells
- **`CustomerLayout` (`frontend/src/components/Layout.tsx`):** Top bar with MegaMart logo, debounced search input, `Deliver to <location>` pill, theme toggle, command palette trigger, cart icon with live count, and profile menu; mobile-first bottom navigation bar (`Home`, `Cart`, `Orders`, `Profile`).
- **`AdminLayout` (`frontend/src/pages/admin/AdminLayout.tsx`):** Collapsible left sidebar (`Dashboard`, `Customers`, `Products`, `Categories`, `Inventory`, `Locations`, `Orders`, `Settings`), top bar with `Ctrl/Cmd+K` trigger, theme toggle, admin profile, and dynamic breadcrumbs.
