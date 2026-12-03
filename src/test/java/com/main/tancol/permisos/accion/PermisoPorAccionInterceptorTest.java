package com.main.tancol.permisos.accion;

import com.main.tancol.common.exceptions.exeption.PermisoDenegadoException;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.permisos.entities.ModuleEntity;
import com.main.tancol.permisos.entities.ProfileEntity;
import com.main.tancol.permisos.entities.RoleEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PermisoPorAccionInterceptorTest {

    private final PermisoPorAccionInterceptor interceptor = new PermisoPorAccionInterceptor();

    @PermisoModulo(value = "empleados", nombre = "Empleados")
    static class ControladorActivado {
        public void crear() {}
        public void editar() {}
        public void eliminar() {}
        public void consultar() {}
        @AccionPermiso(Accion.LIBRE)
        public void propio() {}
        @AccionPermiso(Accion.ELIMINAR)
        public void desactivarPorPut() {}
    }

    static class ControladorSinActivar {
        public void crear() {}
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    // --- Con permiso ---

    @Test
    void postConCanWritePasa() throws Exception {
        autenticar(empleado("ana", 5L, perfil("empleados", "Empleados", true, true, false, false, false)));
        assertTrue(pasa("POST", "/api/v1/empleados", ControladorActivado.class, "crear"));
    }

    @Test
    void putConCanUpdatePasa() throws Exception {
        autenticar(empleado("ana", 5L, perfil("empleados", "Empleados", true, false, true, false, false)));
        assertTrue(pasa("PUT", "/api/v1/empleados/1", ControladorActivado.class, "editar"));
        assertTrue(pasa("PATCH", "/api/v1/empleados/1", ControladorActivado.class, "editar"));
    }

    @Test
    void deleteConCanDeletePasa() throws Exception {
        autenticar(empleado("ana", 5L, perfil("empleados", "Empleados", true, false, false, true, false)));
        assertTrue(pasa("DELETE", "/api/v1/empleados/1", ControladorActivado.class, "eliminar"));
    }

    // --- Sin permiso: 403 con el mensaje ---

    @Test
    void postSinCanWriteNiega() {
        autenticar(empleado("ana", 5L, perfil("empleados", "Empleados", true, false, true, true, false)));
        PermisoDenegadoException e = assertThrows(PermisoDenegadoException.class,
                () -> pasa("POST", "/api/v1/empleados", ControladorActivado.class, "crear"));
        assertEquals("Tu rol no tiene permiso para registrar en Empleados.", e.getMessage());
    }

    @Test
    void putSinCanUpdateNiega() {
        autenticar(empleado("ana", 5L, perfil("empleados", "Empleados", true, true, false, true, false)));
        PermisoDenegadoException e = assertThrows(PermisoDenegadoException.class,
                () -> pasa("PUT", "/api/v1/empleados/1", ControladorActivado.class, "editar"));
        assertEquals("Tu rol no tiene permiso para editar en Empleados.", e.getMessage());
        assertThrows(PermisoDenegadoException.class,
                () -> pasa("PATCH", "/api/v1/empleados/1", ControladorActivado.class, "editar"));
    }

    @Test
    void deleteSinCanDeleteNiega() {
        autenticar(empleado("ana", 5L, perfil("empleados", "Empleados", true, true, true, false, false)));
        PermisoDenegadoException e = assertThrows(PermisoDenegadoException.class,
                () -> pasa("DELETE", "/api/v1/empleados/1", ControladorActivado.class, "eliminar"));
        assertEquals("Tu rol no tiene permiso para eliminar en Empleados.", e.getMessage());
    }

    @Test
    void desactivarPideCanDelete() {
        autenticar(empleado("ana", 5L, perfil("empleados", "Empleados", true, true, true, false, false)));
        assertThrows(PermisoDenegadoException.class,
                () -> pasa("PUT", "/api/v1/empleados/1/desactivar", ControladorActivado.class, "editar"));
        assertThrows(PermisoDenegadoException.class,
                () -> pasa("PUT", "/api/v1/empleados/1", ControladorActivado.class, "desactivarPorPut"));
    }

    @Test
    void soloLecturaNoRegistraNiEditaNiElimina() {
        autenticar(empleado("ana", 5L, perfil("empleados", "Empleados", true, false, false, false, false)));
        assertThrows(PermisoDenegadoException.class, () -> pasa("POST", "/x", ControladorActivado.class, "crear"));
        assertThrows(PermisoDenegadoException.class, () -> pasa("PUT", "/x/1", ControladorActivado.class, "editar"));
        assertThrows(PermisoDenegadoException.class, () -> pasa("DELETE", "/x/1", ControladorActivado.class, "eliminar"));
    }

    @Test
    void sinPerfilDelModuloNiega() {
        autenticar(empleado("ana", 5L, perfil("clientes", "Clientes", true, true, true, true, false)));
        assertThrows(PermisoDenegadoException.class,
                () -> pasa("POST", "/api/v1/empleados", ControladorActivado.class, "crear"));
    }

    @Test
    void perfilEliminadoNoCuenta() {
        autenticar(empleado("ana", 5L, perfil("empleados", "Empleados", true, true, true, true, true)));
        assertThrows(PermisoDenegadoException.class,
                () -> pasa("POST", "/api/v1/empleados", ControladorActivado.class, "crear"));
    }

    @Test
    void moduloSeIdentificaPorElUltimoSegmentoDeSuRuta() throws Exception {
        autenticar(empleado("ana", 5L, perfil("/dashboard/principal/empleados", "Personal", true, true, false, false, false)));
        assertTrue(pasa("POST", "/api/v1/empleados", ControladorActivado.class, "crear"));
    }

    // --- Lo que no se revisa ---

    @Test
    void consultasNoSeRevisan() throws Exception {
        autenticar(empleado("ana", 5L, perfil("empleados", "Empleados", true, false, false, false, false)));
        assertTrue(pasa("GET", "/api/v1/empleados", ControladorActivado.class, "consultar"));
    }

    @Test
    void endpointLibreNoSeRevisa() throws Exception {
        autenticar(empleado("ana", 5L, perfil("empleados", "Empleados", true, false, false, false, false)));
        assertTrue(pasa("POST", "/api/v1/empleados/algo", ControladorActivado.class, "propio"));
    }

    @Test
    void moduloNoActivadoNoSeRevisa() throws Exception {
        autenticar(empleado("ana", 5L, perfil("empleados", "Empleados", true, false, false, false, false)));
        assertTrue(pasa("POST", "/api/v1/clientes", ControladorSinActivar.class, "crear"));
    }

    @Test
    void sinTokenNoCambiaElComportamiento() throws Exception {
        SecurityContextHolder.clearContext();
        assertTrue(pasa("POST", "/api/v1/empleados", ControladorActivado.class, "crear"));
        assertTrue(pasa("DELETE", "/api/v1/empleados/1", ControladorActivado.class, "eliminar"));
    }

    @Test
    void handlerQueNoEsDeControladorPasa() throws Exception {
        autenticar(empleado("ana", 5L));
        assertTrue(interceptor.preHandle(new MockHttpServletRequest("POST", "/images/x.png"),
                new MockHttpServletResponse(), new Object()));
    }

    @Test
    void administradorSiemprePasa() throws Exception {
        autenticar(empleado("admin", 0L));
        assertTrue(pasa("POST", "/api/v1/empleados", ControladorActivado.class, "crear"));
        assertTrue(pasa("PUT", "/api/v1/empleados/1", ControladorActivado.class, "editar"));
        assertTrue(pasa("DELETE", "/api/v1/empleados/1", ControladorActivado.class, "eliminar"));
    }

    @Test
    void accionSeDeduceDelMetodoYLaRuta() {
        assertEquals(Accion.REGISTRAR, Accion.de("post", "/api/v1/empleados"));
        assertEquals(Accion.EDITAR, Accion.de("PUT", "/api/v1/empleados/1"));
        assertEquals(Accion.EDITAR, Accion.de("PATCH", "/api/v1/empleados/1"));
        assertEquals(Accion.ELIMINAR, Accion.de("DELETE", "/api/v1/empleados/1"));
        assertEquals(Accion.ELIMINAR, Accion.de("PATCH", "/api/v1/empleados/1/activar/"));
        assertEquals(Accion.ELIMINAR, Accion.de("PUT", "/api/v1/empleados/1/Desactivar?x=1"));
        assertEquals(Accion.LIBRE, Accion.de("GET", "/api/v1/empleados"));
        assertEquals(Accion.LIBRE, Accion.de(null, null));
    }

    // --- Ayudantes ---

    private boolean pasa(String metodo, String uri, Class<?> controlador, String nombreMetodo) throws Exception {
        Object bean = controlador.getDeclaredConstructor().newInstance();
        HandlerMethod handler = new HandlerMethod(bean, controlador.getMethod(nombreMetodo));
        return interceptor.preHandle(new MockHttpServletRequest(metodo, uri), new MockHttpServletResponse(), handler);
    }

    private static void autenticar(EmpleadosEntity empleado) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(empleado, null, List.of()));
    }

    private static EmpleadosEntity empleado(String usuario, Long idEmpleado, ProfileEntity... perfiles) {
        RoleEntity rol = RoleEntity.builder().id(7L).name("Capturista").roleProfile(new LinkedHashSet<>()).build();
        for (ProfileEntity p : perfiles) {
            p.setRole(rol);
            rol.getRoleProfile().add(p);
        }
        return EmpleadosEntity.builder()
                .nombreUsuario(usuario)
                .idEmpleado(idEmpleado)
                .role(perfiles.length == 0 && idEmpleado == 0L ? null : rol)
                .rutasAsignadas(Set.of())
                .build();
    }

    private static ProfileEntity perfil(String ruta, String nombre, boolean read, boolean write, boolean update,
                                        boolean delete, boolean eliminado) {
        ModuleEntity modulo = ModuleEntity.builder().name(nombre).rutaModulo(ruta).build();
        ProfileEntity p = ProfileEntity.builder()
                .module(modulo)
                .canRead(read).canWrite(write).canUpdate(update).canDelete(delete)
                .build();
        p.setDeleted(eliminado);
        return p;
    }
}
