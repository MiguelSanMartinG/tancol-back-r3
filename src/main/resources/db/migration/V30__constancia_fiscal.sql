-- Constancia de situación fiscal en clientes y proveedores (Buzón 15 del front).
-- Archivo en uploads/clientes o uploads/proveedores; fechas opcionales. Idempotente.
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS constancia_archivo VARCHAR(60);
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS constancia_fecha_emision DATE;
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS constancia_fecha_vigencia DATE;

ALTER TABLE proveedores ADD COLUMN IF NOT EXISTS constancia_archivo VARCHAR(60);
ALTER TABLE proveedores ADD COLUMN IF NOT EXISTS constancia_fecha_emision DATE;
ALTER TABLE proveedores ADD COLUMN IF NOT EXISTS constancia_fecha_vigencia DATE;
