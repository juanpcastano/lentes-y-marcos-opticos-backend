-- Ciudades de entrega administradas desde el panel. La lista inicial cubre
-- Cali y los municipios cercanos del Valle del Cauca; el admin puede añadir
-- más o desactivarlas sin eliminarlas.

CREATE TABLE cities (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    name VARCHAR(100) NOT NULL UNIQUE,
    department VARCHAR(100) NOT NULL DEFAULT 'Valle del Cauca',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_cities_active_sort ON cities (is_active, sort_order, name);

INSERT INTO cities (name, department, sort_order) VALUES
    ('Cali', 'Valle del Cauca', 10),
    ('Jamundí', 'Valle del Cauca', 20),
    ('Candelaria', 'Valle del Cauca', 30),
    ('Palmira', 'Valle del Cauca', 40),
    ('Yumbo', 'Valle del Cauca', 50),
    ('Buga', 'Valle del Cauca', 60),
    ('Tuluá', 'Valle del Cauca', 70),
    ('Buenaventura', 'Valle del Cauca', 80),
    ('Florida', 'Valle del Cauca', 90),
    ('Pradera', 'Valle del Cauca', 100),
    ('El Cerrito', 'Valle del Cauca', 110),
    ('Dagua', 'Valle del Cauca', 120),
    ('La Cumbre', 'Valle del Cauca', 130),
    ('Restrepo', 'Valle del Cauca', 140),
    ('Vijes', 'Valle del Cauca', 150)
ON CONFLICT (name) DO NOTHING;
