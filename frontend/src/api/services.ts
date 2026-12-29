import { apiClient } from './client';
import type {
  ApiResponse,
  AuthResponse,
  Cart,
  Category,
  CustomerAddress,
  CustomerProfile,
  DeliveryQuote,
  InventoryInfo,
  NotificationItem,
  Order,
  PageResponse,
  Product,
  Serviceability,
  UserProfile,
} from '../types/api';

export const authApi = {
  register: async (payload: { email: string; password: string; fullName: string }) =>
    (await apiClient.post<ApiResponse<AuthResponse>>('/auth/register', payload)).data.data,
  login: async (payload: { email: string; password: string }) =>
    (await apiClient.post<ApiResponse<AuthResponse>>('/auth/login', payload)).data.data,
  logout: async (refreshToken: string) =>
    (await apiClient.post<ApiResponse<void>>('/auth/logout', { refreshToken })).data,
  me: async () =>
    (await apiClient.get<ApiResponse<UserProfile>>('/auth/me')).data.data,
};

export const catalogApi = {
  listCategories: async () =>
    (await apiClient.get<ApiResponse<Category[]>>('/categories')).data.data,
  createCategory: async (payload: { name: string; slug: string; description?: string }) =>
    (await apiClient.post<ApiResponse<Category>>('/categories', payload)).data.data,
  updateCategory: async (id: string, payload: { name: string; slug: string; description?: string }) =>
    (await apiClient.put<ApiResponse<Category>>(`/categories/${id}`, payload)).data.data,
  deleteCategory: async (id: string) =>
    (await apiClient.delete<ApiResponse<void>>(`/categories/${id}`)).data,

  searchProducts: async (params: {
    q?: string;
    categoryId?: string;
    brand?: string;
    minPrice?: string;
    maxPrice?: string;
    includeInactive?: boolean;
    page?: number;
    size?: number;
    sort?: string;
  }) =>
    (await apiClient.get<ApiResponse<PageResponse<Product>>>('/products', { params })).data.data,
  getProduct: async (id: string) =>
    (await apiClient.get<ApiResponse<Product>>(`/products/${id}`)).data.data,
  createProduct: async (payload: Record<string, unknown>) =>
    (await apiClient.post<ApiResponse<Product>>('/products', payload)).data.data,
  updateProduct: async (id: string, payload: Record<string, unknown>) =>
    (await apiClient.put<ApiResponse<Product>>(`/products/${id}`, payload)).data.data,
  activateProduct: async (id: string) =>
    (await apiClient.patch<ApiResponse<Product>>(`/products/${id}/activate`)).data.data,
  deactivateProduct: async (id: string) =>
    (await apiClient.patch<ApiResponse<Product>>(`/products/${id}/deactivate`)).data.data,
  deleteProduct: async (id: string) =>
    (await apiClient.delete<ApiResponse<void>>(`/products/${id}`)).data,
};

export const inventoryApi = {
  getStock: async (productId: string) =>
    (await apiClient.get<ApiResponse<InventoryInfo>>(`/inventory/${productId}`)).data.data,
  createInventory: async (payload: { productId: string; totalQuantity: number; lowStockThreshold: number }) =>
    (await apiClient.post<ApiResponse<InventoryInfo>>('/inventory', payload)).data.data,
  addStock: async (productId: string, quantity: number, reason: string) =>
    (await apiClient.post<ApiResponse<InventoryInfo>>(`/inventory/${productId}/add`, { quantity, reason })).data.data,
  reduceStock: async (productId: string, quantity: number, reason: string) =>
    (await apiClient.post<ApiResponse<InventoryInfo>>(`/inventory/${productId}/reduce`, { quantity, reason })).data.data,
  updateStock: async (productId: string, quantity: number, reason: string) =>
    (await apiClient.put<ApiResponse<InventoryInfo>>(`/inventory/${productId}`, { quantity, reason })).data.data,
};

export const customerApi = {
  createProfile: async (payload: { email: string; fullName: string; phoneNumber?: string }) =>
    (await apiClient.post<ApiResponse<CustomerProfile>>('/customers/me', payload)).data.data,
  getMyProfile: async () =>
    (await apiClient.get<ApiResponse<CustomerProfile>>('/customers/me')).data.data,
  updateMyProfile: async (payload: { fullName: string; phoneNumber?: string }) =>
    (await apiClient.put<ApiResponse<CustomerProfile>>('/customers/me', payload)).data.data,
  listAddresses: async () =>
    (await apiClient.get<ApiResponse<CustomerAddress[]>>('/customers/me/addresses')).data.data,
  addAddress: async (payload: Omit<CustomerAddress, 'id' | 'customerId'>) =>
    (await apiClient.post<ApiResponse<CustomerAddress>>('/customers/me/addresses', payload)).data.data,
  updateAddress: async (id: string, payload: Omit<CustomerAddress, 'id' | 'customerId'>) =>
    (await apiClient.put<ApiResponse<CustomerAddress>>(`/customers/me/addresses/${id}`, payload)).data.data,
  setDefaultAddress: async (id: string) =>
    (await apiClient.patch<ApiResponse<CustomerAddress>>(`/customers/me/addresses/${id}/default`)).data.data,
  deleteAddress: async (id: string) =>
    (await apiClient.delete<ApiResponse<void>>(`/customers/me/addresses/${id}`)).data,
  listAllCustomers: async (page = 0, size = 20) =>
    (await apiClient.get<ApiResponse<PageResponse<CustomerProfile>>>('/customers', { params: { page, size } })).data.data,
  updateStatus: async (customerId: string, status: string) =>
    (await apiClient.patch<ApiResponse<CustomerProfile>>(`/customers/${customerId}/status`, { status })).data.data,
};

export const cartApi = {
  getCart: async () =>
    (await apiClient.get<ApiResponse<Cart>>('/cart')).data.data,
  addItem: async (productId: string, quantity: number) =>
    (await apiClient.post<ApiResponse<Cart>>('/cart/items', { productId, quantity })).data.data,
  updateItem: async (productId: string, quantity: number) =>
    (await apiClient.put<ApiResponse<Cart>>(`/cart/items/${productId}`, { quantity })).data.data,
  removeItem: async (productId: string) =>
    (await apiClient.delete<ApiResponse<Cart>>(`/cart/items/${productId}`)).data.data,
  clearCart: async () =>
    (await apiClient.delete<ApiResponse<void>>('/cart')).data,
};

export const deliveryApi = {
  checkServiceability: async (postalCode: string, country = 'IN') =>
    (await apiClient.get<ApiResponse<Serviceability>>('/delivery/serviceability', { params: { postalCode, country } })).data.data,
  getQuote: async (payload: { postalCode: string; country: string; orderSubtotal: number; deliveryMethodCode: string }) =>
    (await apiClient.post<ApiResponse<DeliveryQuote>>('/delivery/quote', payload)).data.data,
  listZones: async () =>
    (await apiClient.get<ApiResponse<any[]>>('/delivery/zones')).data.data,
  createZone: async (payload: { name: string; code: string; country: string; active: boolean }) =>
    (await apiClient.post<ApiResponse<any>>('/delivery/zones', payload)).data.data,
  addPostalCode: async (payload: { zoneId: string; postalCode: string; country: string; active: boolean }) =>
    (await apiClient.post<ApiResponse<any>>('/delivery/postal-codes', payload)).data.data,
  listMethods: async () =>
    (await apiClient.get<ApiResponse<any[]>>('/delivery/methods')).data.data,
  createMethod: async (payload: { code: string; displayName: string; estimatedMinDays: number; estimatedMaxDays: number; active: boolean }) =>
    (await apiClient.post<ApiResponse<any>>('/delivery/methods', payload)).data.data,
  listFeeRules: async () =>
    (await apiClient.get<ApiResponse<any[]>>('/delivery/fee-rules')).data.data,
  createFeeRule: async (payload: { zoneId: string; methodId: string; baseFee: number; freeDeliveryThreshold?: number; active: boolean }) =>
    (await apiClient.post<ApiResponse<any>>('/delivery/fee-rules', payload)).data.data,
};

export const orderApi = {
  checkout: async (addressId: string, deliveryMethodCode: string, idempotencyKey: string) =>
    (await apiClient.post<ApiResponse<Order>>(
      '/orders/checkout',
      { addressId, deliveryMethodCode },
      { headers: { 'Idempotency-Key': idempotencyKey } }
    )).data.data,
  listOrders: async (page = 0, size = 20) =>
    (await apiClient.get<ApiResponse<PageResponse<Order>>>('/orders', { params: { page, size } })).data.data,
  getOrder: async (orderId: string) =>
    (await apiClient.get<ApiResponse<Order>>(`/orders/${orderId}`)).data.data,
  cancelOrder: async (orderId: string, reason?: string) =>
    (await apiClient.post<ApiResponse<Order>>(`/orders/${orderId}/cancel`, { reason })).data.data,
};

export const notificationApi = {
  getMyNotifications: async (page = 0, size = 20) =>
    (await apiClient.get<ApiResponse<PageResponse<NotificationItem>>>('/notifications/me', { params: { page, size } })).data.data,
  markAsRead: async (id: string) =>
    (await apiClient.patch<ApiResponse<NotificationItem>>(`/notifications/${id}/read`)).data.data,
};
