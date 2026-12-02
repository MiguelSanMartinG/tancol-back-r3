package com.main.tancol.almacen.dto.response;

import java.util.List;
import java.util.UUID;

/**
 * Respuesta de GET /whitelist-insumo/producto/{idProducto}: quién tiene acceso a un insumo.
 * Con la whitelist apagada las listas vienen vacías (todos tienen acceso).
 */
public record WhitelistAccesoProductoResponseDTO(
        UUID idProducto,
        List<DepartamentoAcceso> departamentos,
        List<EmpleadoAcceso> empleados
) {
    public record DepartamentoAcceso(UUID idDepartamento, String nombre, long empleadosConAcceso, long empleadosTotales) {
    }

    public record EmpleadoAcceso(UUID idEmpleado, String nombreCompleto, String departamento) {
    }
}
