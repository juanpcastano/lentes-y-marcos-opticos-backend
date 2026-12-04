-- Pedidos y líneas de pedido. El pedido nace únicamente después de confirmar
-- el pago, por eso el estado inicial es PAID. Los datos de producto y entrega
-- se guardan como snapshots para que la historia no cambie con el catálogo.

CREATE SEQUENCE order_number_seq START WITH 1;

CREATE TABLE orders (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    order_number VARCHAR(20) NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL,
    delivery_method VARCHAR(20) NOT NULL,
    recipient_name VARCHAR(150),
    contact_phone VARCHAR(20),
    address_label VARCHAR(60),
    address_street VARCHAR(255),
    address_details VARCHAR(255),
    address_city VARCHAR(100),
    subtotal NUMERIC(14, 2) NOT NULL,
    shipping_cost NUMERIC(14, 2) NOT NULL DEFAULT 0,
    total NUMERIC(14, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'COP',
    softix_client_id VARCHAR(100),
    softix_sale_id VARCHAR(100),
    paid_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_orders_user_created ON orders (user_id, created_at DESC);
CREATE INDEX idx_orders_status_created ON orders (status, created_at DESC);

CREATE TABLE order_items (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    order_id UUID NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    product_id UUID REFERENCES products (id) ON DELETE SET NULL,
    sku VARCHAR(100) NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    brand VARCHAR(100),
    reference VARCHAR(100),
    color VARCHAR(100),
    image_url VARCHAR(500),
    unit_price NUMERIC(14, 2) NOT NULL,
    quantity INT NOT NULL CHECK (quantity > 0),
    line_total NUMERIC(14, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_order_items_order ON order_items (order_id);
CREATE INDEX idx_order_items_sku ON order_items (sku);
