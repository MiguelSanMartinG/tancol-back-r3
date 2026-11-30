package com.main.tancol.empleados.service;

import com.main.tancol.empleados.entities.EmpleadoDocumentoEntity;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.empleados.enums.TipoDocumentoEmpleado;
import com.main.tancol.empleados.repositories.EmpleadoDocumentoRepository;
import com.main.tancol.empleados.service.EmpleadoDocumentoVigenciaService.Aviso;
import com.main.tancol.notificacion.entities.NotificacionEntity;
import com.main.tancol.notificacion.enums.TipoNotificacion;
import com.main.tancol.notificacion.repositories.NotificacionRepository;
import com.main.tancol.notificacion.repositories.NotificacionTipoRepository;
import com.main.tancol.notificacion.repositories.RolNotificacionTipoRepository;
import com.main.tancol.notificacion.service.NotificacionService;
import com.main.tancol.permisos.repositories.RoleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmpleadoDocumentoVigenciaServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 18);

    @Mock
    private EmpleadoDocumentoRepository documentoRepository;

    @Mock
    private NotificacionRepository notificacionRepository;

    @Mock
    private NotificacionTipoRepository tipoRepository;

    @Mock
    private RolNotificacionTipoRepository asignacionRepository;

    @Mock
    private RoleRepository roleRepository;

    private final EmpleadosEntity ana = empleado("Ana", "López", null);

    // ------------------------------------------------------------------ reglas del aviso

    @Test
    void avisaPorVencerTreintaDiasAntes() {
        Aviso aviso = EmpleadoDocumentoVigenciaService.aviso(documento(TipoDocumentoEmpleado.INE, HOY.plusDays(30)), HOY);

        assertEquals("Documento por vencer", aviso.titulo());
        assertEquals("El documento INE de Ana López vence en 30 días, el 18/12/2026.", aviso.mensaje());
        assertEquals("INE|2026-12-18|POR_VENCER", aviso.clave());
    }

    @Test
    void noAvisaSiFaltanMasDeTreintaDiasOSinVigencia() {
        assertNull(EmpleadoDocumentoVigenciaService.aviso(documento(TipoDocumentoEmpleado.INE, HOY.plusDays(31)), HOY));
        assertNull(EmpleadoDocumentoVigenciaService.aviso(documento(TipoDocumentoEmpleado.INE, null), HOY));
    }

    @Test
    void siSeRevisaTardeAvisaPorVencerConLosDiasQueFaltanYLaMismaClave() {
        EmpleadoDocumentoEntity contrato = documento(TipoDocumentoEmpleado.CONTRATO, HOY.plusDays(10));

        Aviso aviso = EmpleadoDocumentoVigenciaService.aviso(contrato, HOY);
        Aviso alDiaSiguiente = EmpleadoDocumentoVigenciaService.aviso(contrato, HOY.plusDays(1));

        assertEquals("El documento Contrato de Ana López vence en 10 días, el 28/11/2026.", aviso.mensaje());
        assertEquals(aviso.clave(), alDiaSiguiente.clave());
    }

    @Test
    void avisaVencidoElDiaQueVence() {
        Aviso aviso = EmpleadoDocumentoVigenciaService.aviso(documento(TipoDocumentoEmpleado.INE, HOY), HOY);

        assertEquals("Documento vencido", aviso.titulo());
        assertEquals("El documento INE de Ana López venció el 18/11/2026.", aviso.mensaje());
        assertEquals("INE|2026-11-18|VENCIDO", aviso.clave());
    }

    @Test
    void avisaVencidoDespuesSiNoSeHabiaAvisadoConLaMismaClave() {
        EmpleadoDocumentoEntity ine = documento(TipoDocumentoEmpleado.INE, HOY);

        Aviso tarde = EmpleadoDocumentoVigenciaService.aviso(ine, HOY.plusDays(5));

        assertEquals("El documento INE de Ana López venció el 18/11/2026.", tarde.mensaje());
        assertEquals("INE|2026-11-18|VENCIDO", tarde.clave());
    }

    @Test
    void vigenciaNuevaUsaOtraClave() {
        Aviso anterior = EmpleadoDocumentoVigenciaService.aviso(documento(TipoDocumentoEmpleado.LICENCIA_CONDUCIR, HOY), HOY);
        EmpleadoDocumentoEntity renovada = documento(TipoDocumentoEmpleado.LICENCIA_CONDUCIR, HOY.plusYears(3));

        assertNull(EmpleadoDocumentoVigenciaService.aviso(renovada, HOY));
        Aviso nuevo = EmpleadoDocumentoVigenciaService.aviso(renovada, HOY.plusYears(3).minusDays(30));
        assertEquals("LICENCIA_CONDUCIR|2029-11-18|POR_VENCER", nuevo.clave());
        assertNotEquals(anterior.clave(), nuevo.clave());
    }

    // ------------------------------------------------------------------ no repetir

    @Test
    void noRepiteElAvisoSiYaExisteLaClave() {
        NotificacionService notificaciones = notificacionService();
        EmpleadosEntity rh = empleado("Recursos", "Humanos", null);
        when(notificacionRepository.existsByTipoAndEmpleadoEvaluadoIdAndClaveAviso(
                TipoNotificacion.DOCUMENTO_EMPLEADO_VIGENCIA, ana.getId(), "INE|2026-12-18|POR_VENCER")).thenReturn(true);

        int creadas = notificaciones.crearDocumentoEmpleadoVigencia(List.of(rh), ana.getId(),
                "INE|2026-12-18|POR_VENCER", "Documento por vencer", "x", HOY.plusDays(30).atStartOfDay());

        assertEquals(0, creadas);
        verify(notificacionRepository, never()).save(any());
    }

    @Test
    void creaUnAvisoPorDestinatarioConElEmpleadoDelDocumento() {
        NotificacionService notificaciones = notificacionService();
        EmpleadosEntity rh1 = empleado("Rh", "Uno", null);
        EmpleadosEntity rh2 = empleado("Rh", "Dos", null);
        when(notificacionRepository.existsByTipoAndEmpleadoEvaluadoIdAndClaveAviso(any(), any(), anyString()))
                .thenReturn(false);

        int creadas = notificaciones.crearDocumentoEmpleadoVigencia(List.of(rh1, rh2), ana.getId(),
                "INE|2026-11-18|VENCIDO", "Documento vencido", "El documento INE de Ana López venció el 18/11/2026.",
                HOY.atStartOfDay());

        assertEquals(2, creadas);
        ArgumentCaptor<NotificacionEntity> captor = ArgumentCaptor.forClass(NotificacionEntity.class);
        verify(notificacionRepository, times(2)).save(captor.capture());
        NotificacionEntity guardada = captor.getAllValues().get(0);
        assertEquals(TipoNotificacion.DOCUMENTO_EMPLEADO_VIGENCIA, guardada.getTipo());
        assertEquals(ana.getId(), guardada.getEmpleadoEvaluadoId());
        assertEquals("INE|2026-11-18|VENCIDO", guardada.getClaveAviso());
        assertEquals("Documento vencido", guardada.getTitulo());
    }

    @Test
    void revisarMandaPorVencerYVencidoConSusClavesYOmiteLosLejanos() {
        NotificacionService notificaciones = org.mockito.Mockito.mock(NotificacionService.class);
        EmpleadoDocumentoVigenciaService service = new EmpleadoDocumentoVigenciaService(documentoRepository, notificaciones);
        EmpleadosEntity rh = empleado("Rh", "Uno", null);
        when(notificaciones.destinatariosDocumentosEmpleado()).thenReturn(List.of(rh));
        when(documentoRepository.findConVigenciaHasta(HOY.plusDays(30))).thenReturn(List.of(
                documento(TipoDocumentoEmpleado.INE, HOY.plusDays(30)),
                documento(TipoDocumentoEmpleado.IMSS, HOY.minusDays(2))));
        when(notificaciones.crearDocumentoEmpleadoVigencia(any(), any(), anyString(), anyString(), anyString(), any()))
                .thenReturn(1);

        int creadas = service.revisarVigencias(HOY);

        assertEquals(2, creadas);
        verify(notificaciones).crearDocumentoEmpleadoVigencia(eq(List.of(rh)), eq(ana.getId()),
                eq("INE|2026-12-18|POR_VENCER"), eq("Documento por vencer"), anyString(), eq(HOY.plusDays(30).atStartOfDay()));
        verify(notificaciones).crearDocumentoEmpleadoVigencia(eq(List.of(rh)), eq(ana.getId()),
                eq("IMSS|2026-11-16|VENCIDO"), eq("Documento vencido"),
                eq("El documento Hoja de asignación o vigencia IMSS de Ana López venció el 16/11/2026."), any());
    }

    @Test
    void revisarNoConsultaDocumentosSinDestinatarios() {
        NotificacionService notificaciones = org.mockito.Mockito.mock(NotificacionService.class);
        EmpleadoDocumentoVigenciaService service = new EmpleadoDocumentoVigenciaService(documentoRepository, notificaciones);
        when(notificaciones.destinatariosDocumentosEmpleado()).thenReturn(List.of());

        assertEquals(0, service.revisarVigencias(HOY));
        verify(documentoRepository, never()).findConVigenciaHasta(any());
    }

    // ------------------------------------------------------------------ apoyo

    private NotificacionService notificacionService() {
        return new NotificacionService(notificacionRepository, tipoRepository, asignacionRepository, roleRepository);
    }

    private EmpleadoDocumentoEntity documento(TipoDocumentoEmpleado tipo, LocalDate vigencia) {
        return EmpleadoDocumentoEntity.builder()
                .id(UUID.randomUUID())
                .empleado(ana)
                .tipo(tipo)
                .archivo("doc.pdf")
                .fechaVigencia(vigencia)
                .build();
    }

    private static EmpleadosEntity empleado(String nombre, String primerApellido, String segundoApellido) {
        EmpleadosEntity empleado = new EmpleadosEntity();
        empleado.setId(UUID.randomUUID());
        empleado.setNombre(nombre);
        empleado.setPrimerApellido(primerApellido);
        empleado.setSegundoApellido(segundoApellido);
        return empleado;
    }
}
