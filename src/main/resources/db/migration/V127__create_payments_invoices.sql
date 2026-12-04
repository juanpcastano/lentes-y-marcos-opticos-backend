-- Pagos y facturas.
-- `payments.order_id` es nullable porque la referencia de Wompi nace antes de
-- que exista el pedido. La referencia y la transacción del proveedor son
-- únicas para hacer idempotente el webhook.
-- `provider = MOCK` identifica el pago simulado de esta fase; se retira cuando
-- entre Wompi real.

CREATE TABLE payments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    order_id UUID UNIQUE REFERENCES orders (id) ON DELETE SET NULL,
    provider VARCHAR(20) NOT NULL,
    reference VARCHAR(100) NOT NULL UNIQUE,
    provider_transaction_id VARCHAR(100) UNIQUE,
    status VARCHAR(30) NOT NULL,
    amount NUMERIC(14, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'COP',
    paid_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_payments_order ON payments (order_id);
CREATE INDEX idx_payments_status ON payments (status);

CREATE TABLE invoices (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    order_id UUID NOT NULL UNIQUE REFERENCES orders (id) ON DELETE CASCADE,
    s3_key VARCHAR(500) NOT NULL,
    file_name VARCHAR(255),
    content_type VARCHAR(100),
    invoice_number VARCHAR(100),
    uploaded_by UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_invoices_order ON invoices (order_id);
