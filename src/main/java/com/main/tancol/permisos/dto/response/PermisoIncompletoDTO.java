package com.main.tancol.permisos.dto.response;

import java.util.List;
import java.util.UUID;

/**
 * Renglón del reporte de roles con permisos incompletos en un módulo (buzón 21).
 *
 * @param falta             acciones que el rol no puede hacer en el módulo: {@code registrar}, {@code editar},
 *                          {@code eliminar}
 * @param empleadosActivos  empleados no eliminados y habilitados con ese rol: a cuántos afectaría activar la regla
 */
public record PermisoIncompletoDTO(
        Long rolId,
        String rol,
        UUID moduloId,
        String modulo,
        String rutaModulo,
        boolean canRead,
        boolean canWrite,
        boolean canUpdate,
        boolean canDelete,
        List<String> falta,
        long empleadosActivos
) {
}
