-- Buzón 20: cliente registrado desde la liquidación (marca «por completar» y aviso CLIENTE_POR_COMPLETAR).
-- Idempotente. Las tablas de notificaciones se crearon fuera de Flyway en algunas bases, por eso
-- esa parte va protegida con to_regclass (igual que V12, V21, V25 y V28).

-- 1. Campos nuevos del cliente.
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS origen_registro VARCHAR(20) NOT NULL DEFAULT 'CATALOGO';
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS registro_incompleto BOOLEAN NOT NULL DEFAULT false;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conrelid = 'public.clientes'::regclass AND conname = 'clientes_origen_registro_check') THEN
        ALTER TABLE clientes ADD CONSTRAINT clientes_origen_registro_check
            CHECK (origen_registro IN ('CATALOGO', 'LIQUIDACION', 'IMPORTACION'));
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_clientes_registro_incompleto ON clientes (registro_incompleto)
    WHERE registro_incompleto = true;

-- 2. Los que ya se crearon desde la liquidación (el front les ponía este comentario) quedan por completar.
UPDATE clientes
SET origen_registro = 'LIQUIDACION',
    registro_incompleto = true
WHERE comentario = 'CREADO DESDE LIQUIDACION'
  AND origen_registro = 'CATALOGO';

-- 3. Tipo de notificación y su activación por rol.
DO $$
DECLARE
    restriccion RECORD;
    habia_check BOOLEAN := false;
BEGIN
    IF to_regclass('public.notificacion_tipos') IS NOT NULL THEN
        INSERT INTO notificacion_tipos (id, created_at, updated_at, enabled, deleted, codigo, nombre, descripcion)
        SELECT gen_random_uuid(), now(), now(), true, false, t.codigo, t.nombre, t.descripcion
        FROM (VALUES
            ('CLIENTE_POR_COMPLETAR', 'Cliente por completar',
             'Avisa cuando se registra un cliente desde la liquidación con solo el nombre, para completar sus datos en Clientes. Solo llega a quien puede editar Clientes.')
        ) AS t(codigo, nombre, descripcion)
        WHERE NOT EXISTS (SELECT 1 FROM notificacion_tipos n WHERE n.codigo = t.codigo AND n.deleted = false);

        -- Se activa para los roles que pueden editar Clientes y leer Notificaciones (sin eso no lo recibirían).
        IF to_regclass('public.rol_notificacion_tipo') IS NOT NULL THEN
            INSERT INTO rol_notificacion_tipo (id, created_at, updated_at, enabled, deleted, role_id, tipo_id)
            SELECT gen_random_uuid(), now(), now(), true, false, r.role_id, nuevo.id
            FROM (
                SELECT DISTINCT pc.role_id
                FROM perfiles pc
                JOIN modulos mc ON mc.id = pc.module_id
                WHERE pc.can_update = true
                  AND pc.deleted = false
                  AND mc.deleted = false
                  AND mc.name = 'Clientes'
                  AND pc.role_id IS NOT NULL
                  AND EXISTS (SELECT 1 FROM perfiles pn
                              JOIN modulos mn ON mn.id = pn.module_id
                              WHERE pn.role_id = pc.role_id
                                AND pn.can_read = true
                                AND pn.deleted = false
                                AND mn.deleted = false
                                AND mn.name = 'Notificaciones')
            ) r
            JOIN notificacion_tipos nuevo ON nuevo.codigo = 'CLIENTE_POR_COMPLETAR' AND nuevo.deleted = false
            WHERE NOT EXISTS (SELECT 1 FROM rol_notificacion_tipo x
                              WHERE x.role_id = r.role_id AND x.tipo_id = nuevo.id AND x.deleted = false);
        END IF;
    END IF;

    -- El CHECK de la columna tipo (si Hibernate lo generó) se rehace con todos los tipos del enum.
    IF to_regclass('public.notificaciones') IS NOT NULL THEN
        FOR restriccion IN
            SELECT c.conname FROM pg_constraint c
            WHERE c.conrelid = 'public.notificaciones'::regclass AND c.contype = 'c'
              AND pg_get_constraintdef(c.oid) ILIKE '%tipo%' AND pg_get_constraintdef(c.oid) ILIKE '%STOCK_BAJO_MINIMO%'
        LOOP
            EXECUTE format('ALTER TABLE notificaciones DROP CONSTRAINT %I', restriccion.conname);
            habia_check := true;
        END LOOP;
        IF habia_check THEN
            ALTER TABLE notificaciones ADD CONSTRAINT notificaciones_tipo_check CHECK (tipo IN (
                'EQUIPO_MONTO_NO_CUBIERTO', 'META_VENTA_NO_CUBIERTA', 'STOCK_BAJO_MINIMO',
                'BOTELLON_ROTO_SOBRE_TOLERANCIA', 'ORDEN_ENVIADA_RECEPCION', 'VIGENCIA_EMPLEADO_POR_VENCER',
                'SOLICITUD_STOCK_NUEVA', 'SOLICITUD_STOCK_RESPUESTA', 'DOTACION_INCOMPLETA',
                'DOCUMENTO_EMPLEADO_VIGENCIA', 'CLIENTE_POR_COMPLETAR'));
        END IF;
    END IF;
END $$;
