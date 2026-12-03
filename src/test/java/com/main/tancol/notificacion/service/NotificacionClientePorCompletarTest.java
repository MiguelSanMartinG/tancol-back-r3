package com.main.tancol.notificacion.service;

import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.notificacion.entities.NotificacionEntity;
import com.main.tancol.notificacion.enums.TipoNotificacion;
import com.main.tancol.notificacion.repositories.NotificacionRepository;
import com.main.tancol.notificacion.repositories.NotificacionTipoRepository;
import com.main.tancol.notificacion.repositories.RolNotificacionTipoRepository;
import com.main.tancol.permisos.repositories.RoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Buzón 20: aviso CLIENTE_POR_COMPLETAR. */
@ExtendWith(MockitoExtension.class)
class NotificacionClientePorCompletarTest {

    @Mock
    private NotificacionRepository repository;
    @Mock
    private NotificacionTipoRepository tipoRepository;
    @Mock
    private RolNotificacionTipoRepository asignacionRepository;
    @Mock
    private RoleRepository roleRepository;

    private NotificacionService service;

    @BeforeEach
    void preparar() {
        service = new NotificacionService(repository, tipoRepository, asignacionRepository, roleRepository);
    }

    @Test
    void mensajeCompleto() {
        assertEquals("Se registró el cliente Abarrotes Lupita desde la liquidación de la ruta RP-05 (por Ana López)."
                        + " Completa sus datos.",
                NotificacionService.mensajeClientePorCompletar(" Abarrotes Lupita ", "RP-05", "Ana López"));
    }

    @Test
    void mensajeSinRutaNiUsuario() {
        assertEquals("Se registró el cliente Tienda desde la liquidación. Completa sus datos.",
                NotificacionService.mensajeClientePorCompletar("Tienda", " ", null));
    }

    @Test
    void creaUnaPorDestinatarioConElClienteId() {
        EmpleadosEntity uno = empleado();
        EmpleadosEntity dos = empleado();
        UUID clienteId = UUID.randomUUID();
        when(asignacionRepository.findDestinatariosConPermisoEdicion(
                "CLIENTE_POR_COMPLETAR", NotificacionService.MODULO_NOTIFICACIONES, NotificacionService.MODULO_CLIENTES))
                .thenReturn(List.of(uno, dos));

        int creadas = service.crearClientePorCompletar(clienteId, "Tienda", "RP-05", "Ana López");

        assertEquals(2, creadas);
        ArgumentCaptor<NotificacionEntity> captor = ArgumentCaptor.forClass(NotificacionEntity.class);
        verify(repository, times(2)).save(captor.capture());
        List<NotificacionEntity> guardadas = captor.getAllValues();
        assertEquals(uno, guardadas.get(0).getEmpleado());
        assertEquals(dos, guardadas.get(1).getEmpleado());
        for (NotificacionEntity n : guardadas) {
            assertEquals(TipoNotificacion.CLIENTE_POR_COMPLETAR, n.getTipo());
            assertEquals("Cliente por completar", n.getTitulo());
            assertEquals(clienteId, n.getClienteId());
            assertNull(n.getAsignacionId());
            assertEquals(NotificacionService.mensajeClientePorCompletar("Tienda", "RP-05", "Ana López"), n.getMensaje());
        }
    }

    @Test
    void sinDestinatariosNoCreaNada() {
        when(asignacionRepository.findDestinatariosConPermisoEdicion(any(), any(), any())).thenReturn(List.of());

        assertEquals(0, service.crearClientePorCompletar(UUID.randomUUID(), "Tienda", null, null));
        verify(repository, never()).save(any());
    }

    private static EmpleadosEntity empleado() {
        EmpleadosEntity e = new EmpleadosEntity();
        e.setId(UUID.randomUUID());
        return e;
    }
}
