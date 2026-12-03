-- Buzón 22 del front: caja de liquidación como punto de venta. Idempotente.

-- 22.1 Código de barras opcional en productos Tancol; único entre los no borrados.
ALTER TABLE productos_comerciales ADD COLUMN IF NOT EXISTS codigo_barras VARCHAR(64);
CREATE UNIQUE INDEX IF NOT EXISTS ux_productos_comerciales_codigo_barras
    ON productos_comerciales (codigo_barras)
    WHERE deleted = false AND codigo_barras IS NOT NULL;

-- 22.3 Límite de crédito opcional del cliente (null = sin límite).
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS limite_credito DECIMAL(19, 2);

-- 22.4 Conteo de efectivo del cierre: {"denominaciones": {"500": 1}, "total": 500, "diferencia": 0}.
ALTER TABLE liquidacion ADD COLUMN IF NOT EXISTS conteo_efectivo JSONB;
