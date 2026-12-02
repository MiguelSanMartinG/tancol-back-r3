package com.main.tancol.permisos.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

/** Permiso de un rol sobre un módulo, en forma plana (sale de los perfiles del rol). */
@AllArgsConstructor
@Getter
@Builder
public class RolePermisoDTO {
    private UUID idModulo;
    private String modulo;
    private boolean ver;
    private boolean crear;
    private boolean editar;
    private boolean eliminar;
}
