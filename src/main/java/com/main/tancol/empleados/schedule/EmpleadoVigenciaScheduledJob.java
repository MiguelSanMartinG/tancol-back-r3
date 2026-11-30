package com.main.tancol.empleados.schedule;

import com.main.tancol.empleados.service.EmpleadoDocumentoVigenciaService;
import com.main.tancol.empleados.service.EmpleadoVigenciaService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Revisión diaria (8:00, hora de México) de vigencias: empleados temporales y practicantes, y
 * documentos del expediente. Cada revisión va aparte para que un error en una no frene la otra.
 */
@Slf4j
@Component
public class EmpleadoVigenciaScheduledJob {

    private final EmpleadoVigenciaService vigenciaService;
    private final EmpleadoDocumentoVigenciaService documentoVigenciaService;

    public EmpleadoVigenciaScheduledJob(EmpleadoVigenciaService vigenciaService,
                                        EmpleadoDocumentoVigenciaService documentoVigenciaService) {
        this.vigenciaService = vigenciaService;
        this.documentoVigenciaService = documentoVigenciaService;
    }

    @Scheduled(cron = "0 0 8 * * *", zone = "America/Mexico_City")
    public void revisarVigencias() {
        try {
            vigenciaService.revisarVigencias();
        } catch (RuntimeException ex) {
            log.error("Falló la revisión de vigencias de empleados", ex);
        }
        try {
            documentoVigenciaService.revisarVigencias();
        } catch (RuntimeException ex) {
            log.error("Falló la revisión de vigencias de documentos de empleados", ex);
        }
    }
}
