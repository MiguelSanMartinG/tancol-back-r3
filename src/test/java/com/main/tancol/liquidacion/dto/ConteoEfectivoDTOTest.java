package com.main.tancol.liquidacion.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConteoEfectivoDTOTest {

    @Test
    void conservaTotalYDiferenciaDelFrontYQuitaCeros() {
        Map<String, Integer> denominaciones = new LinkedHashMap<>();
        denominaciones.put("500", 1);
        denominaciones.put("100", 2);
        denominaciones.put("50", 0);
        ConteoEfectivoDTO conteo = ConteoEfectivoDTO.normalizar(
                new ConteoEfectivoDTO(denominaciones, new BigDecimal("700"), new BigDecimal("2")));

        assertEquals(Map.of("500", 1, "100", 2), conteo.getDenominaciones());
        assertEquals(new BigDecimal("700"), conteo.getTotal());
        assertEquals(new BigDecimal("2"), conteo.getDiferencia());
    }

    @Test
    void calculaElTotalSiNoViene() {
        ConteoEfectivoDTO conteo = ConteoEfectivoDTO.normalizar(
                new ConteoEfectivoDTO(Map.of("200", 3, "0.5", 4), null, null));
        assertEquals(0, new BigDecimal("602").compareTo(conteo.getTotal()));
    }

    @Test
    void rechazaDenominacionesInvalidasOPiezasNegativas() {
        assertThrows(GenericExeption.class, () -> ConteoEfectivoDTO.normalizar(
                new ConteoEfectivoDTO(Map.of("billete", 1), null, null)));
        assertThrows(GenericExeption.class, () -> ConteoEfectivoDTO.normalizar(
                new ConteoEfectivoDTO(Map.of("100", -1), null, null)));
        assertNull(ConteoEfectivoDTO.normalizar(null));
    }

    @Test
    void seLeeYEscribeConElContratoDelFront() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        String json = "{\"denominaciones\":{\"500\":1,\"100\":2},\"total\":700,\"diferencia\":2}";
        ConteoEfectivoDTO conteo = mapper.readValue(json, ConteoEfectivoDTO.class);
        assertEquals(2, conteo.getDenominaciones().get("100"));
        assertEquals(json, mapper.writeValueAsString(conteo));
    }
}
