export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
  correlationId?: string;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface AuthResponse {
  userId: string;
  email: string;
  fullName: string;
  roles: string[];
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresInSeconds: number;
}

export interface UserProfile {
  userId: string;
  email: string;
  fullName: string;
  status: string;
  roles: string[];
}

export interface Category {
  id: string;
  name: string;
  slug: string;
  description?: string;
  parentId?: string;
}

export interface ProductImage {
  id: string;
  imageUrl: string;
  altText?: string;
  displayOrder: number;
  primary: boolean;
}

export interface Product {
  id: string;
  sku: string;
  name: string;
  slug: string;
  description?: string;
  brand?: string;
  price: number;
  currency: string;
  categoryId: string;
  categoryName: string;
  imageUrl?: string;
  active: boolean;
  images: ProductImage[];
}

export interface InventoryInfo {
  productId: string;
  totalQuantity: number;
  reservedQuantity: number;
  availableQuantity: number;
  lowStockThreshold: number;
  inStock: boolean;
  lowStock: boolean;
}

export interface CustomerProfile {
  id: string;
  email: string;
  fullName: string;
  phoneNumber?: string;
  status: 'ACTIVE' | 'INACTIVE' | 'SUSPENDED';
}

export interface CustomerAddress {
  id: string;
  customerId: string;
  fullName: string;
  phoneNumber: string;
  addressLine1: string;
  addressLine2?: string;
  city: string;
  state: string;
  country: string;
  postalCode: string;
  addressType: 'HOME' | 'WORK' | 'OTHER';
  isDefault: boolean;
}

export interface CartItem {
  productId: string;
  sku: string;
  productName: string;
  unitPrice: number;
  currency: string;
  imageUrl?: string;
  quantity: number;
  lineTotal: number;
  available: boolean;
}

export interface Cart {
  customerId: string;
  items: CartItem[];
  itemCount: number;
  totalQuantity: number;
  subtotal: number;
  currency: string;
  hasUnavailableItems: boolean;
}

export interface Serviceability {
  serviceable: boolean;
  postalCode: string;
  country: string;
  zoneCode?: string;
  availableMethods: {
    code: string;
    displayName: string;
    estimatedMinDays: number;
    estimatedMaxDays: number;
  }[];
}

export interface DeliveryQuote {
  quoteId: string;
  serviceable: boolean;
  postalCode: string;
  country: string;
  deliveryMethodCode: string;
  deliveryMethodName?: string;
  deliveryFee?: number;
  estimatedMinDays?: number;
  estimatedMaxDays?: number;
  expiresAt: string;
}

export interface OrderItem {
  productId: string;
  sku: string;
  productName: string;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
}

export interface OrderHistory {
  fromStatus?: string;
  toStatus: string;
  reason?: string;
  changedBy?: string;
  createdAt: string;
}

export interface Order {
  orderId: string;
  orderNumber: string;
  customerId: string;
  status: 'PENDING_INVENTORY' | 'PENDING_PAYMENT' | 'OUT_OF_STOCK' | 'CANCELLED' | 'EXPIRED';
  subtotalAmount: number;
  deliveryFee: number;
  totalAmount: number;
  currency: string;
  deliveryMethodCode: string;
  deliveryQuoteId?: string;
  paymentExpiresAt: string;
  items: OrderItem[];
  history: OrderHistory[];
  createdAt: string;
}

export interface NotificationItem {
  id: string;
  customerId: string;
  recipientEmail: string;
  eventType: string;
  referenceId?: string;
  subject: string;
  htmlBody?: string;
  status: 'PENDING' | 'SENT' | 'FAILED';
  isRead: boolean;
  createdAt: string;
}
