-- Cantidad de productos (líneas) del pedido, desnormalizada para poder
-- ordenar y paginar en la tabla de administración sin cargar cada línea.

ALTER TABLE orders ADD COLUMN item_count INTEGER NOT NULL DEFAULT 0;

UPDATE orders o
SET item_count = (
    SELECT COUNT(*) FROM order_items oi WHERE oi.order_id = o.id
);

CREATE INDEX idx_orders_item_count ON orders (item_count);
CREATE INDEX idx_orders_created_item_count ON orders (created_at DESC, item_count);
