package com.main.tancol.codigopostal.dto;

import java.util.List;

/** Respuestas de codigos-postales (nombres de campo que espera el front, Buzón 14). */
public final class CodigoPostalDTOs {

    private CodigoPostalDTOs() {}

    /** GET codigos-postales/{cp}. {@code ciudad} = "" cuando el CP no pertenece a una ciudad. */
    public record InfoCodigoPostal(String cp, String estado, String municipio, String ciudad,
                                   List<Asentamiento> asentamientos) {}

    public record Asentamiento(String nombre, String tipo) {}

    /** POST codigos-postales/importar: CP distintos y asentamientos cargados. */
    public record Importacion(int codigosPostales, int asentamientos) {}
}
