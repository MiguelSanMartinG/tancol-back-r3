package com.main.tancol.empleados.service;

import com.main.tancol.empleados.entities.EmpleadoDocumentoEntity;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.empleados.repositories.EmpleadoDocumentoRepository;
import com.main.tancol.notificacion.service.NotificacionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Avisos de vigencia de los documentos del empleado (DOCUMENTO_EMPLEADO_VIGENCIA, Buzón 12).
 * <ul>
 *   <li>Por vencer: una vez, cuando faltan {@value #DIAS_POR_VENCER} días o menos y aún no vence.</li>
 *   <li>Vencido: una vez, el día que vence o después si no se había avisado.</li>
 * </ul>
 * La llave para no repetir es tipo de documento + fecha de vigencia + etapa, así que un documento
 * reemplazado con otra vigencia se vuelve a avisar solo cuando la nueva fecha lo amerite.
 */
@Slf4j
@Service
public class EmpleadoDocumentoVigenciaService {

    public static final int DIAS_POR_VENCER = 30;
    static final String TITULO_POR_VENCER = "Documento por vencer";
    static final String TITULO_VENCIDO = "Documento vencido";
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Aviso que toca dar hoy para un documento. */
    record Aviso(String clave, String titulo, String mensaje) {}

    private final EmpleadoDocumentoRepository documentoRepository;
    private final NotificacionService notificacionService;

    public EmpleadoDocumentoVigenciaService(EmpleadoDocumentoRepository documentoRepository,
                                            NotificacionService notificacionService) {
        this.documentoRepository = documentoRepository;
        this.notificacionService = notificacionService;
    }

    @Transactional
    public int revisarVigencias() {
        return revisarVigencias(LocalDate.now(EmpleadoVigenciaService.ZONA_MEXICO));
    }

    @Transactional
    public int revisarVigencias(LocalDate hoy) {
        List<EmpleadosEntity> destinatarios = notificacionService.destinatariosDocumentosEmpleado();
        if (destinatarios.isEmpty()) {
            return 0;
        }
        List<EmpleadoDocumentoEntity> documentos = documentoRepository.findConVigenciaHasta(hoy.plusDays(DIAS_POR_VENCER));
        int creadas = 0;
        for (EmpleadoDocumentoEntity documento : documentos) {
            Aviso aviso = aviso(documento, hoy);
            if (aviso == null) continue;
            creadas += notificacionService.crearDocumentoEmpleadoVigencia(destinatarios,
                    documento.getEmpleado().getId(), aviso.clave(), aviso.titulo(), aviso.mensaje(),
                    documento.getFechaVigencia().atStartOfDay());
        }
        log.info("Revisión de vigencias de documentos: {} con vigencia próxima o vencida, {} notificaciones creadas",
                documentos.size(), creadas);
        return creadas;
    }

    /** El aviso que corresponde hoy al documento, o null si no toca ninguno (sin vigencia o falta más de 30 días). */
    static Aviso aviso(EmpleadoDocumentoEntity documento, LocalDate hoy) {
        LocalDate vigencia = documento.getFechaVigencia();
        if (vigencia == null || documento.getTipo() == null || documento.getEmpleado() == null) return null;
        long dias = ChronoUnit.DAYS.between(hoy, vigencia);
        if (dias > DIAS_POR_VENCER) return null;
        String nombreDocumento = documento.getTipo().etiqueta();
        String empleado = nombreCompleto(documento.getEmpleado());
        String fecha = vigencia.format(FORMATO);
        String base = documento.getTipo().name() + "|" + vigencia + "|";
        if (dias <= 0) {
            return new Aviso(base + "VENCIDO", TITULO_VENCIDO,
                    "El documento " + nombreDocumento + " de " + empleado + " venció el " + fecha + ".");
        }
        String plazo = dias == 1 ? "1 día" : dias + " días";
        return new Aviso(base + "POR_VENCER", TITULO_POR_VENCER,
                "El documento " + nombreDocumento + " de " + empleado + " vence en " + plazo + ", el " + fecha + ".");
    }

    private static String nombreCompleto(EmpleadosEntity e) {
        return Stream.of(e.getNombre(), e.getPrimerApellido(), e.getSegundoApellido())
                .filter(parte -> parte != null && !parte.isBlank())
                .map(String::trim)
                .collect(Collectors.joining(" "));
    }
}
