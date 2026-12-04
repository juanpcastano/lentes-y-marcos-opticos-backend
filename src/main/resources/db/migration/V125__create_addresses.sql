-- Direcciones locales del cliente. La ciudad se elige de la lista administrada
-- en `cities`; una sola dirección puede ser la predeterminada por usuario.

CREATE TABLE addresses (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    city_id UUID NOT NULL REFERENCES cities (id) ON DELETE RESTRICT,
    label VARCHAR(60) NOT NULL,
    street VARCHAR(255) NOT NULL,
    details VARCHAR(255),
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_addresses_user ON addresses (user_id);
CREATE INDEX idx_addresses_city ON addresses (city_id);

-- Solo una dirección predeterminada por usuario.
CREATE UNIQUE INDEX uq_addresses_default_per_user
    ON addresses (user_id)
    WHERE is_default;
