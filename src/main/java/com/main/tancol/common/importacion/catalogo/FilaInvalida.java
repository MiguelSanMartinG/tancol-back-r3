package com.main.tancol.common.importacion.catalogo;

/** Fila que no pasa validación; el importador la convierte en ERROR con este mensaje. */
public class FilaInvalida extends RuntimeException {

    public FilaInvalida(String mensaje) {
        super(mensaje);
    }
}
