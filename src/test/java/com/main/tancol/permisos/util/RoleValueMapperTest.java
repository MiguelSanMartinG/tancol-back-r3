package com.main.tancol.permisos.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.main.tancol.permisos.dto.response.RolePermisoDTO;
import com.main.tancol.permisos.dto.response.RoleResponseDTO;
import com.main.tancol.permisos.entities.ModuleEntity;
import com.main.tancol.permisos.entities.ProfileEntity;
import com.main.tancol.permisos.entities.RoleEntity;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RoleValueMapperTest {

    private static RoleEntity rol() {
        RoleEntity r = new RoleEntity();
        r.setId(7L);
        r.setName("Chofer");
        r.setEnabled(true);
        r.setCreatedAt(LocalDateTime.of(2026, 1, 21, 11, 24));
        r.setUpdatedAt(LocalDateTime.of(2026, 3, 2, 9, 10));
        return r;
    }

    private static ProfileEntity perfil(String modulo, boolean read, boolean write, boolean update, boolean delete) {
        ModuleEntity m = new ModuleEntity();
        m.setId(UUID.randomUUID());
        m.setName(modulo);
        ProfileEntity p = new ProfileEntity();
        p.setModule(m);
        p.setCanRead(read);
        p.setCanWrite(write);
        p.setCanUpdate(update);
        p.setCanDelete(delete);
        return p;
    }

    @Test
    void sinPerfiles_traeFechasYEstado_yNoSacaPermisos() throws Exception {
        RoleResponseDTO dto = RoleValueMapper.RoleEntityToResponse(rol());

        assertEquals(7L, dto.getId());
        assertEquals("Chofer", dto.getName());
        assertTrue(dto.getEnabled());
        assertEquals(LocalDateTime.of(2026, 1, 21, 11, 24), dto.getCreatedAt());
        assertEquals(LocalDateTime.of(2026, 3, 2, 9, 10), dto.getUpdatedAt());
        assertNull(dto.getPermisos());

        String json = new ObjectMapper().registerModule(new JavaTimeModule()).writeValueAsString(dto);
        assertFalse(json.contains("permisos"), json);
    }

    @Test
    void conPerfiles_mapeaPermisosOrdenadosPorModulo() {
        RoleResponseDTO dto = RoleValueMapper.RoleEntityToResponse(rol(), List.of(
                perfil("Ventas", true, false, true, false),
                perfil("Clientes", true, true, false, false)));

        assertEquals(2, dto.getPermisos().size());
        RolePermisoDTO clientes = dto.getPermisos().get(0);
        assertEquals("Clientes", clientes.getModulo());
        assertNotNull(clientes.getIdModulo());
        assertTrue(clientes.isVer());
        assertTrue(clientes.isCrear());
        assertFalse(clientes.isEditar());
        assertFalse(clientes.isEliminar());
        RolePermisoDTO ventas = dto.getPermisos().get(1);
        assertEquals("Ventas", ventas.getModulo());
        assertTrue(ventas.isEditar());
        assertFalse(ventas.isCrear());
    }

    @Test
    void perfilSinModulo_seOmite() {
        ProfileEntity huerfano = new ProfileEntity();
        RoleResponseDTO dto = RoleValueMapper.RoleEntityToResponse(rol(), List.of(huerfano));
        assertTrue(dto.getPermisos().isEmpty());
    }
}
