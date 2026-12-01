package com.main.tancol.common.importacion;

/** Una fila del archivo importado: número de fila (como lo ve el usuario) y sus datos. */
public record ImportacionFilaDTO<T>(Integer fila, T datos) {}
