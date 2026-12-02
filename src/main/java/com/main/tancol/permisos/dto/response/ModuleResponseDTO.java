package com.main.tancol.permisos.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@AllArgsConstructor
@Getter
@Builder
public class ModuleResponseDTO {
    private UUID idModulo;
    private String name;
    private String ruta;
    private ModuleResponseDTO parent;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    // Agrega m??s campos aqu??
}
