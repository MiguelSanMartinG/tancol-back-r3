package com.main.tancol.almacen.util;

import com.main.tancol.almacen.dto.response.WhitelistProductoResponseDTO;
import com.main.tancol.almacen.entities.WhitelistProductoEmpleadoEntity;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.empleados.util.DepartamentoMapper;
import com.main.tancol.producto.entities.insumos.ProductoBasicoEntity;

public class WhitelistProductoValueMapper {

    private WhitelistProductoValueMapper() {
    }

    public static WhitelistProductoResponseDTO toResponse(WhitelistProductoEmpleadoEntity entity) {
        EmpleadosEntity empleado = entity.getEmpleado();
        ProductoBasicoEntity producto = entity.getProducto();
        return WhitelistProductoResponseDTO.builder()
                .id(entity.getId())
                .idEmpleado(empleado == null ? null : empleado.getId())
                .nombreEmpleado(nombreEmpleado(empleado))
                .departamento(empleado == null || empleado.getDepartamento() == null
                        ? null
                        : DepartamentoMapper.DepartamentoEntityToResponseSimpleDTO(empleado.getDepartamento()))
                .idProducto(producto == null ? null : producto.getId())
                .nombreProducto(producto == null ? null : producto.getNombre())
                .sku(producto == null ? null : producto.getSku())
                .enabled(entity.isEnabled())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    public static String nombreEmpleado(EmpleadosEntity empleado) {
        if (empleado == null) {
            return "";
        }
        return nombreCompleto(empleado.getNombre(), empleado.getPrimerApellido(), empleado.getSegundoApellido());
    }

    public static String nombreCompleto(String nombre, String primerApellido, String segundoApellido) {
        StringBuilder completo = new StringBuilder();
        append(completo, nombre);
        append(completo, primerApellido);
        append(completo, segundoApellido);
        return completo.toString().trim();
    }

    public static String limpiar(String texto) {
        return texto == null ? null : texto.trim();
    }

    private static void append(StringBuilder nombre, String parte) {
        if (parte == null || parte.isBlank()) {
            return;
        }
        if (!nombre.isEmpty()) {
            nombre.append(' ');
        }
        nombre.append(parte.trim());
    }
}
