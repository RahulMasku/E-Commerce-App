import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { vi, describe, it, expect, beforeEach } from 'vitest';
import { AppRoutes } from '../App';
import { ToastProvider } from '../context/ToastContext';
import { ThemeProvider } from '../context/ThemeContext';
import * as AuthModule from '../context/AuthContext';
import { catalogApi, customerApi, orderApi } from '../api/services';

vi.mock('../api/services', async () => {
  const actual = await vi.importActual<typeof import('../api/services')>('../api/services');
  return {
    ...actual,
    catalogApi: {
      ...actual.catalogApi,
      listCategories: vi.fn().mockResolvedValue([{ id: 'c1', name: 'Electronics', slug: 'electronics' }]),
      searchProducts: vi.fn().mockResolvedValue({
        content: [
          {
            id: 'p1',
            sku: 'SKU-1',
            name: 'Mechanical Keyboard',
            slug: 'mech-kb',
            price: 2999,
            currency: 'INR',
            categoryId: 'c1',
            categoryName: 'Electronics',
            active: true,
            images: [],
          },
        ],
        totalElements: 1,
        totalPages: 1,
        number: 0,
        size: 12,
      }),
    },
    orderApi: {
      ...actual.orderApi,
      listOrders: vi.fn().mockResolvedValue({ content: [], totalElements: 0, totalPages: 0, number: 0, size: 1 }),
      getOrder: vi.fn().mockResolvedValue({
        orderId: 'o1',
        orderNumber: 'ORD-TEST-99',
        customerId: 'u1',
        status: 'PENDING_PAYMENT',
        subtotalAmount: 2999,
        deliveryFee: 50,
        totalAmount: 3049,
        currency: 'INR',
        deliveryMethodCode: 'STANDARD',
        paymentExpiresAt: new Date(Date.now() + 900000).toISOString(),
        items: [
          { productId: 'p1', sku: 'SKU-1', productName: 'Mechanical Keyboard', unitPrice: 2999, quantity: 1, lineTotal: 2999 },
        ],
        history: [],
        createdAt: new Date().toISOString(),
      }),
    },
    customerApi: {
      ...actual.customerApi,
      listAllCustomers: vi.fn().mockResolvedValue({ content: [], totalElements: 0, totalPages: 0, number: 0, size: 1 }),
    },
  };
});

function renderWithAuth(initialRoute: string, authValue: Partial<ReturnType<typeof AuthModule.useAuth>>) {
  vi.spyOn(AuthModule, 'useAuth').mockReturnValue({
    user: null,
    isAuthenticated: false,
    isAdmin: false,
    loading: false,
    login: vi.fn(),
    register: vi.fn(),
    logout: vi.fn(),
    ...authValue,
  });

  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <ThemeProvider>
        <ToastProvider>
          <MemoryRouter initialEntries={[initialRoute]}>
            <AppRoutes />
          </MemoryRouter>
        </ToastProvider>
      </ThemeProvider>
    </QueryClientProvider>
  );
}

describe('E-Commerce Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders public catalog with products from API', async () => {
    renderWithAuth('/', { isAuthenticated: false });
    expect((await screen.findAllByText('Mechanical Keyboard')).length).toBeGreaterThanOrEqual(1);
    expect(screen.getByPlaceholderText(/Search products/i)).toBeInTheDocument();
  });

  it('blocks CUSTOMER from accessing /admin routes', async () => {
    renderWithAuth('/admin', {
      isAuthenticated: true,
      isAdmin: false,
      user: { userId: 'u1', email: 'cust@example.com', fullName: 'Cust', status: 'ACTIVE', roles: ['CUSTOMER'] },
    });
    expect(await screen.findByText('Access Denied')).toBeInTheDocument();
  });

  it('allows ADMIN to access /admin dashboard', async () => {
    renderWithAuth('/admin', {
      isAuthenticated: true,
      isAdmin: true,
      user: { userId: 'a1', email: 'admin@example.com', fullName: 'Admin', status: 'ACTIVE', roles: ['ADMIN'] },
    });
    expect(await screen.findByText('Admin Console')).toBeInTheDocument();
    expect(catalogApi.searchProducts).toHaveBeenCalled();
    expect(orderApi.listOrders).toHaveBeenCalled();
    expect(customerApi.listAllCustomers).toHaveBeenCalled();
  });

  it('renders order confirmation in PENDING_PAYMENT state without any payment form', async () => {
    renderWithAuth('/orders/o1/confirmation', {
      isAuthenticated: true,
      isAdmin: false,
      user: { userId: 'u1', email: 'cust@example.com', fullName: 'Cust', status: 'ACTIVE', roles: ['CUSTOMER'] },
    });
    expect(await screen.findByText('ORD-TEST-99')).toBeInTheDocument();
    expect(screen.getByText('PENDING_PAYMENT')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /pay/i })).not.toBeInTheDocument();
  });

  it('validates login form password length', async () => {
    renderWithAuth('/login', { isAuthenticated: false });
    fireEvent.change(screen.getByRole('textbox'), { target: { value: 'alice@example.com' } });
    const pwInput = document.querySelector('input[type="password"]')!;
    fireEvent.change(pwInput, { target: { value: '123' } });
    fireEvent.click(screen.getByRole('button', { name: /Sign In/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/valid email and password/i);
  });
});
