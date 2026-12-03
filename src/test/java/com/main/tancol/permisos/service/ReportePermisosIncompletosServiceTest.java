package com.main.tancol.permisos.service;

import com.main.tancol.permisos.dto.response.PermisoIncompletoDTO;
import com.main.tancol.permisos.entities.ModuleEntity;
import com.main.tancol.permisos.entities.ProfileEntity;
import com.main.tancol.permisos.entities.RoleEntity;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportePermisosIncompletosServiceTest {

    private final RoleEntity capturista = RoleEntity.builder().id(1L).name("Capturista").build();
    private final RoleEntity gerente = RoleEntity.builder().id(2L).name("Gerente").build();
    private final ModuleEntity empleados = ModuleEntity.builder().name("Empleados").rutaModulo("empleados").build();
    private final ModuleEntity clientes = ModuleEntity.builder().name("Clientes").rutaModulo("clientes").build();

    @Test
    void listaLosPerfilesConPermisosIncompletosYCuantosEmpleadosAfecta() {
        List<PermisoIncompletoDTO> filas = ReportePermisosIncompletosService.armar(List.of(
                perfil(capturista, empleados, true, false, false, false),
                perfil(capturista, clientes, true, true, true, true),
                perfil(gerente, clientes, true, true, false, true),
                perfil(gerente, empleados, false, false, false, false)
        ), Map.of(1L, 3L, 2L, 8L));

        assertEquals(2, filas.size());

        PermisoIncompletoDTO primero = filas.get(0);
        assertEquals("Gerente", primero.rol());
        assertEquals("Clientes", primero.modulo());
        assertEquals(List.of("editar"), primero.falta());
        assertEquals(8L, primero.empleadosActivos());

        PermisoIncompletoDTO segundo = filas.get(1);
        assertEquals("Capturista", segundo.rol());
        assertEquals("empleados", segundo.rutaModulo());
        assertEquals(List.of("registrar", "editar", "eliminar"), segundo.falta());
        assertTrue(segundo.canRead());
        assertEquals(3L, segundo.empleadosActivos());
    }

    @Test
    void rolSinEmpleadosActivosCuentaCero() {
        List<PermisoIncompletoDTO> filas = ReportePermisosIncompletosService.armar(
                List.of(perfil(capturista, empleados, true, true, false, false)), Map.of());
        assertEquals(0L, filas.get(0).empleadosActivos());
    }

    private static ProfileEntity perfil(RoleEntity rol, ModuleEntity modulo, boolean r, boolean w, boolean u, boolean d) {
        return ProfileEntity.builder().role(rol).module(modulo)
                .canRead(r).canWrite(w).canUpdate(u).canDelete(d).build();
    }
}
