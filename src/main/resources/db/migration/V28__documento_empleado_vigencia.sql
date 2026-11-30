-- Buzón 12: aviso de documentos del empleado por vencer o vencidos (DOCUMENTO_EMPLEADO_VIGENCIA).
-- Idempotente. Las tablas de notificaciones se crearon fuera de Flyway en algunas bases, por eso
-- todo va protegido con to_regclass (igual que V12, V17, V21 y V25).

DO $$
DECLARE
    restriccion RECORD;
    habia_check BOOLEAN := false;
BEGIN
    -- Llave para no repetir avisos: TIPO_DOCUMENTO|vigencia|etapa (junto con tipo y empleado_evaluado_id).
    IF to_regclass('public.notificaciones') IS NOT NULL THEN
        ALTER TABLE notificaciones ADD COLUMN IF NOT EXISTS clave_aviso VARCHAR(150);
        CREATE INDEX IF NOT EXISTS idx_notificaciones_clave_aviso
            ON notificaciones (tipo, empleado_evaluado_id, clave_aviso);
    END IF;

    IF to_regclass('public.notificacion_tipos') IS NOT NULL THEN
        INSERT INTO notificacion_tipos (id, created_at, updated_at, enabled, deleted, codigo, nombre, descripcion)
        SELECT gen_random_uuid(), now(), now(), true, false, t.codigo, t.nombre, t.descripcion
        FROM (VALUES
            ('DOCUMENTO_EMPLEADO_VIGENCIA', 'Documento por vencer o vencido',
             'Avisa 30 días antes de que venza un documento del expediente de un empleado (INE, IMSS, contrato, licencia, etc.) y otra vez el día que vence.')
        ) AS t(codigo, nombre, descripcion)
        WHERE NOT EXISTS (SELECT 1 FROM notificacion_tipos n WHERE n.codigo = t.codigo AND n.deleted = false);

        -- Se activa para los roles que ya reciben el aviso de vigencia del empleado.
        IF to_regclass('public.rol_notificacion_tipo') IS NOT NULL THEN
            INSERT INTO rol_notificacion_tipo (id, created_at, updated_at, enabled, deleted, role_id, tipo_id)
            SELECT gen_random_uuid(), now(), now(), true, false, a.role_id, nuevo.id
            FROM rol_notificacion_tipo a
            JOIN notificacion_tipos vig ON vig.id = a.tipo_id AND vig.codigo = 'VIGENCIA_EMPLEADO_POR_VENCER'
            JOIN notificacion_tipos nuevo ON nuevo.codigo = 'DOCUMENTO_EMPLEADO_VIGENCIA' AND nuevo.deleted = false
            WHERE a.deleted = false
              AND a.enabled = true
              AND NOT EXISTS (SELECT 1 FROM rol_notificacion_tipo x
                              WHERE x.role_id = a.role_id AND x.tipo_id = nuevo.id AND x.deleted = false)
            GROUP BY a.role_id, nuevo.id;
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
                'DOCUMENTO_EMPLEADO_VIGENCIA'));
        END IF;
    END IF;
END $$;
