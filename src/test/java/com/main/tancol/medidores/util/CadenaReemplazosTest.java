package com.main.tancol.medidores.util;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CadenaReemplazosTest {

    private final Map<UUID, UUID> reemplazaA = new HashMap<>();

    private List<UUID> cadena(UUID inicio) {
        return CadenaReemplazos.ids(inicio, id -> Optional.ofNullable(reemplazaA.get(id)));
    }

    @Test
    void sinReemplazos_soloElConsultado() {
        UUID b = UUID.randomUUID();
        assertEquals(List.of(b), cadena(b));
    }

    @Test
    void cadenaCompleta_delMasRecienteAlMasAntiguo() {
        UUID c = UUID.randomUUID(), b = UUID.randomUUID(), a = UUID.randomUUID();
        reemplazaA.put(c, b);
        reemplazaA.put(b, a);
        assertEquals(List.of(c, b, a), cadena(c));
        // Desde B no se ve a C (la bitácora de A/B no cambia hacia adelante).
        assertEquals(List.of(b, a), cadena(b));
    }

    @Test
    void ciclo_seCortaSinRepetir() {
        UUID b = UUID.randomUUID(), a = UUID.randomUUID();
        reemplazaA.put(b, a);
        reemplazaA.put(a, b);
        assertEquals(List.of(b, a), cadena(b));
    }

    @Test
    void profundidadLimitada() {
        UUID inicio = UUID.randomUUID();
        UUID actual = inicio;
        for (int i = 0; i < 200; i++) {
            UUID anterior = UUID.randomUUID();
            reemplazaA.put(actual, anterior);
            actual = anterior;
        }
        assertEquals(CadenaReemplazos.PROFUNDIDAD_MAXIMA + 1, cadena(inicio).size());
    }
}
