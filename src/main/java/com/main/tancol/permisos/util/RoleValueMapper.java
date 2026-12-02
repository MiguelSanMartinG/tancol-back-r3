package com.main.tancol.permisos.util;


import com.main.tancol.permisos.dto.request.RoleRequestDTO;
import com.main.tancol.permisos.dto.response.RolePermisoDTO;
import com.main.tancol.permisos.dto.response.RoleResponseDTO;
import com.main.tancol.permisos.entities.ProfileEntity;
import com.main.tancol.permisos.entities.RoleEntity;

import java.util.Comparator;
import java.util.List;

public class RoleValueMapper {

        public static RoleEntity RoleRequestToEntity(RoleRequestDTO dto) {
        return RoleEntity.builder()
                .build();

    }

    public static RoleResponseDTO RoleEntityToResponse(RoleEntity dto){
        return RoleEntityToResponse(dto, null);
    }

    /** Con los perfiles del rol agrega {@code permisos}; con {@code null} el campo no sale en el JSON. */
    public static RoleResponseDTO RoleEntityToResponse(RoleEntity dto, List<ProfileEntity> perfiles){
        return  RoleResponseDTO.builder()
                .id(dto.getId())
                .name(dto.getName())
                .enabled(dto.isEnabled())
                .createdAt(dto.getCreatedAt())
                .updatedAt(dto.getUpdatedAt())
                .permisos(perfiles == null ? null : perfiles.stream()
                        .filter(p -> p.getModule() != null)
                        .map(RoleValueMapper::ProfileToPermiso)
                        .sorted(Comparator.comparing(RolePermisoDTO::getModulo, Comparator.nullsLast(String::compareToIgnoreCase)))
                        .toList())
                .build();
    }

    public static RolePermisoDTO ProfileToPermiso(ProfileEntity perfil) {
        return RolePermisoDTO.builder()
                .idModulo(perfil.getModule().getId())
                .modulo(perfil.getModule().getName())
                .ver(perfil.isCanRead())
                .crear(perfil.isCanWrite())
                .editar(perfil.isCanUpdate())
                .eliminar(perfil.isCanDelete())
                .build();
    }


}
