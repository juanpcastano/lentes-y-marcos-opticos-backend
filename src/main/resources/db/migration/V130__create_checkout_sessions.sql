-- Sesión de checkout validada antes del pago. No es un pedido: guarda la
-- fotografía de productos, precios, disponibilidad y entrega para que la
-- creación definitiva del pedido ocurra solo cuando el pago sea confirmado.
-- La referencia es única y se reutiliza como referencia de Wompi.

CREATE TABLE checkout_sessions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    reference VARCHAR(100) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL,
    delivery_method VARCHAR(20) NOT NULL,
    recipient_name VARCHAR(150),
    contact_phone VARCHAR(20),
    softix_client_id VARCHAR(100),
    address_label VARCHAR(60),
    address_street VARCHAR(255),
    address_details VARCHAR(255),
    address_city VARCHAR(100),
    subtotal NUMERIC(14, 2) NOT NULL,
    shipping_cost NUMERIC(14, 2) NOT NULL DEFAULT 0,
    total NUMERIC(14, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'COP',
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE,
    completed_order_id UUID UNIQUE REFERENCES orders (id) ON DELETE SET NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_checkout_sessions_user ON checkout_sessions (user_id, created_at DESC);
CREATE INDEX idx_checkout_sessions_status_expires ON checkout_sessions (status, expires_at);
CREATE INDEX idx_checkout_sessions_created ON checkout_sessions (created_at);

CREATE TABLE checkout_session_items (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    session_id UUID NOT NULL REFERENCES checkout_sessions (id) ON DELETE CASCADE,
    product_id UUID REFERENCES products (id) ON DELETE SET NULL,
    sku VARCHAR(100) NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    brand VARCHAR(100),
    reference VARCHAR(100),
    color VARCHAR(100),
    image_url VARCHAR(500),
    unit_price NUMERIC(14, 2) NOT NULL,
    previous_unit_price NUMERIC(14, 2),
    quantity INT NOT NULL CHECK (quantity > 0),
    requested_quantity INT NOT NULL CHECK (requested_quantity > 0),
    available_quantity INT NOT NULL,
    line_total NUMERIC(14, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_checkout_session_items_session ON checkout_session_items (session_id);
CREATE INDEX idx_checkout_session_items_sku ON checkout_session_items (sku);
