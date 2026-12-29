CREATE TABLE notification_templates (
    id UUID PRIMARY KEY,
    code VARCHAR(64) NOT NULL UNIQUE,
    subject_template VARCHAR(255) NOT NULL,
    html_template TEXT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    customer_id UUID NOT NULL,
    recipient_email VARCHAR(255) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    reference_id VARCHAR(100),
    subject VARCHAR(255) NOT NULL,
    html_body TEXT NOT NULL,
    status VARCHAR(30) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE notification_delivery_attempts (
    id UUID PRIMARY KEY,
    notification_id UUID NOT NULL REFERENCES notifications(id) ON DELETE CASCADE,
    attempt_number INT NOT NULL,
    status VARCHAR(30) NOT NULL,
    error_message TEXT,
    attempted_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE processed_events (
    event_id VARCHAR(128) PRIMARY KEY,
    event_type VARCHAR(100) NOT NULL,
    correlation_id VARCHAR(100),
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notifications_customer_created ON notifications(customer_id, created_at DESC);
CREATE INDEX idx_notifications_status ON notifications(status);
CREATE INDEX idx_delivery_attempts_notif_id ON notification_delivery_attempts(notification_id);

INSERT INTO notification_templates (id, code, subject_template, html_template, active) VALUES
('10000000-0000-0000-0000-000000000001', 'CUSTOMER_REGISTERED',
 'Welcome to E-Commerce Platform, {{fullName}}!',
 '<html><body style="font-family:Arial,sans-serif;color:#1e293b;"><h2>Welcome, {{fullName}}!</h2><p>Your account has been registered successfully. Start exploring our catalog today.</p></body></html>',
 TRUE),
('10000000-0000-0000-0000-000000000002', 'ORDER_CREATED',
 'Order Confirmation - {{orderNumber}} ({{status}})',
 '<html><body style="font-family:Arial,sans-serif;color:#1e293b;"><h2>Thank you for your order!</h2><p><strong>Order Number:</strong> {{orderNumber}}</p><p><strong>Status:</strong> {{status}}</p><table border="1" cellpadding="6" cellspacing="0" style="border-collapse:collapse;"><thead><tr><th>Product</th><th>Qty</th><th>Unit Price</th><th>Line Total</th></tr></thead><tbody>{{itemsRows}}</tbody></table><p><strong>Subtotal:</strong> {{subtotalAmount}} {{currency}}</p><p><strong>Delivery Fee:</strong> {{deliveryFee}} {{currency}}</p><p><strong>Total:</strong> {{totalAmount}} {{currency}}</p></body></html>',
 TRUE),
('10000000-0000-0000-0000-000000000003', 'ORDER_CANCELLED',
 'Order Cancelled - {{orderNumber}}',
 '<html><body style="font-family:Arial,sans-serif;color:#1e293b;"><h2>Order Cancelled</h2><p>Your order <strong>{{orderNumber}}</strong> has been cancelled ({{reason}}). Any reserved inventory has been released.</p></body></html>',
 TRUE),
('10000000-0000-0000-0000-000000000004', 'ORDER_EXPIRED',
 'Order Expired - {{orderNumber}}',
 '<html><body style="font-family:Arial,sans-serif;color:#1e293b;"><h2>Order Reservation Expired</h2><p>Your unpaid order <strong>{{orderNumber}}</strong> has expired and reserved stock has been released.</p></body></html>',
 TRUE),
('10000000-0000-0000-0000-000000000005', 'ORDER_STATUS_UPDATED',
 'Order Update - {{orderNumber}} is now {{status}}',
 '<html><body style="font-family:Arial,sans-serif;color:#1e293b;"><h2>Order Status Updated</h2><p>Order <strong>{{orderNumber}}</strong> is now in status <strong>{{status}}</strong>.</p></body></html>',
 TRUE);
