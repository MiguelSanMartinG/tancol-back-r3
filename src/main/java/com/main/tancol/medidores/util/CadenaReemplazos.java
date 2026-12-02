package com.main.tancol.medidores.util;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Cadena de medidores que reemplazó uno: B, el que B reemplazó (B.reemplazaA), el que ese reemplazó, etc.
 * Se corta al repetirse un medidor (ciclo) o al llegar a {@link #PROFUNDIDAD_MAXIMA}.
 */
public final class CadenaReemplazos {

    public static final int PROFUNDIDAD_MAXIMA = 50;

    private CadenaReemplazos() {
    }

    /**
     * @param inicio   medidor desde el que se consulta (B); siempre es el primero de la lista.
     * @param anterior id del medidor al que reemplazó el medidor dado (vacío si no reemplazó a nadie).
     * @return ids en orden: [B, A, ...], sin repetidos y con a lo más PROFUNDIDAD_MAXIMA anteriores.
     */
    public static List<UUID> ids(UUID inicio, Function<UUID, Optional<UUID>> anterior) {
        List<UUID> cadena = new ArrayList<>();
        Set<UUID> visitados = new HashSet<>();
        cadena.add(inicio);
        visitados.add(inicio);
        UUID actual = inicio;
        for (int i = 0; i < PROFUNDIDAD_MAXIMA; i++) {
            Optional<UUID> siguiente = anterior.apply(actual);
            if (siguiente == null || siguiente.isEmpty() || !visitados.add(siguiente.get())) {
                break;
            }
            actual = siguiente.get();
            cadena.add(actual);
        }
        return cadena;
    }
}
