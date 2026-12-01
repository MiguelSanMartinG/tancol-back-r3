package com.main.tancol.common.importacion;

import java.util.UUID;

/** Qué pasó con una fila: estado, motivo (si aplica) e id del registro creado, actualizado u omitido. */
public record ImportacionResultadoDTO(Integer fila, EstadoImportacion estado, String motivo, UUID id) {}
