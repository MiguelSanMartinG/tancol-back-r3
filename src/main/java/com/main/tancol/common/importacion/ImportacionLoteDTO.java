package com.main.tancol.common.importacion;

import java.util.List;

/** Lote de filas a importar; con actualizarExistentes apagado los existentes se omiten. */
public record ImportacionLoteDTO<T>(boolean actualizarExistentes, List<ImportacionFilaDTO<T>> filas) {}
