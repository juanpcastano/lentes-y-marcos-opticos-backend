-- Cali queda como ciudad predeterminada y se muestra primero. El resto se
-- ordena alfabéticamente; ya no existe una posición manual.
ALTER TABLE cities ADD COLUMN is_default BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE cities SET is_default = TRUE WHERE name = 'Cali';
CREATE UNIQUE INDEX uq_cities_single_default ON cities (is_default) WHERE is_default;

DROP INDEX IF EXISTS idx_cities_active_sort;
ALTER TABLE cities DROP COLUMN sort_order;
CREATE INDEX idx_cities_active_name ON cities (is_active, name);

-- Eliminar una ciudad elimina sus direcciones asociadas. Los pedidos no se
-- ven afectados porque guardan una copia de la dirección.
ALTER TABLE addresses DROP CONSTRAINT addresses_city_id_fkey;
ALTER TABLE addresses ADD CONSTRAINT addresses_city_id_fkey
    FOREIGN KEY (city_id) REFERENCES cities (id) ON DELETE CASCADE;
