package com.main.tancol.permisos.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

@AllArgsConstructor
@Getter
@Builder
public class RoleResponseDTO {
    private Long id;
    private String name;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    /** Solo en GET rol/{id}; en las demás respuestas no se incluye. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<RolePermisoDTO> permisos;
}
