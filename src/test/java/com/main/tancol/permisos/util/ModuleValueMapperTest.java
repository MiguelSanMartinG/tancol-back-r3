package com.main.tancol.permisos.util;

import com.main.tancol.permisos.dto.response.ModuleResponseDTO;
import com.main.tancol.permisos.entities.ModuleEntity;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ModuleValueMapperTest {

    @Test
    void traeFechasYEstado() {
        ModuleEntity m = new ModuleEntity();
        m.setId(UUID.randomUUID());
        m.setName("Clientes");
        m.setRutaModulo("/clientes");
        m.setEnabled(true);
        m.setCreatedAt(LocalDateTime.of(2026, 1, 1, 8, 0));
        m.setUpdatedAt(LocalDateTime.of(2026, 2, 1, 8, 0));

        ModuleResponseDTO dto = ModuleValueMapper.ModuleEntityToResponse(m);

        assertEquals(m.getId(), dto.getIdModulo());
        assertEquals("Clientes", dto.getName());
        assertEquals("/clientes", dto.getRuta());
        assertNull(dto.getParent());
        assertTrue(dto.getEnabled());
        assertEquals(LocalDateTime.of(2026, 1, 1, 8, 0), dto.getCreatedAt());
        assertEquals(LocalDateTime.of(2026, 2, 1, 8, 0), dto.getUpdatedAt());
    }
}
