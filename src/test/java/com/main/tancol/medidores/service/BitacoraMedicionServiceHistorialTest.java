package com.main.tancol.medidores.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.main.tancol.medidores.dto.response.BitacoraMedicionResponseDTO;
import com.main.tancol.medidores.entities.BitacoraMedicionEntity;
import com.main.tancol.medidores.entities.MedidoresEntity;
import com.main.tancol.medidores.repositories.BitacoraMedicionRepository;
import com.main.tancol.medidores.repositories.MedidoresRepository;
import com.main.tancol.medidores.util.MedidorEstadoContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

class BitacoraMedicionServiceHistorialTest {

    private static final LocalDateTime FECHA_REEMPLAZO = LocalDateTime.of(2026, 11, 28, 9, 15);

    private final ObjectMapper json = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private BitacoraMedicionRepository repository;
    private MedidoresRepository medidoresRepository;
    private BitacoraMedicionService service;
    private MedidoresEntity a;
    private MedidoresEntity b;

    @BeforeEach
    void setUp() {
        repository = mock(BitacoraMedicionRepository.class);
        medidoresRepository = mock(MedidoresRepository.class);
        MedidorEstadoService estadoService = mock(MedidorEstadoService.class);
        when(estadoService.construirContexto(anyList())).thenReturn(MedidorEstadoContext.VACIO);
        service = new BitacoraMedicionService(repository, medidoresRepository, estadoService);

        a = medidor("Medidor 3");
        b = medidor("Medidor 3B");
        a.setMedidorReemplazadoPor(b);
        a.setFechaReemplazo(FECHA_REEMPLAZO);
        b.setReemplazaA(a);
        b.setFechaReemplazo(FECHA_REEMPLAZO);
        when(medidoresRepository.findIdReemplazaA(b.getIdMedidor())).thenReturn(Optional.of(a.getIdMedidor()));
        when(medidoresRepository.findIdReemplazaA(a.getIdMedidor())).thenReturn(Optional.empty());
        when(medidoresRepository.findByIdMedidorIn(anyCollection())).thenReturn(List.of(a, b));
    }

    private static MedidoresEntity medidor(String nombre) {
        MedidoresEntity m = new MedidoresEntity();
        m.setIdMedidor(UUID.randomUUID());
        m.setNombre(nombre);
        m.setEnabled(true);
        m.setMedidoresHijos(new LinkedHashSet<>());
        return m;
    }

    private static BitacoraMedicionEntity lectura(MedidoresEntity m, String inicial, String actual, String consumo, LocalDateTime fecha) {
        return BitacoraMedicionEntity.builder()
                .id(UUID.randomUUID())
                .medidor(m)
                .medidaInicial(new BigDecimal(inicial))
                .medidaActual(new BigDecimal(actual))
                .consumo(new BigDecimal(consumo))
                .createdAt(fecha)
                .build();
    }

    @SuppressWarnings("unchecked")
    private void devuelve(List<BitacoraMedicionEntity> lecturas) {
        when(repository.findAll(any(Specification.class), any(Sort.class))).thenReturn(lecturas);
    }

    @Test
    void sinParametro_respuestaComoAntes_sinCamposNuevosNiCadena() throws Exception {
        devuelve(List.of(lectura(b, "0", "10", "10", FECHA_REEMPLAZO.plusDays(1))));

        List<BitacoraMedicionResponseDTO> res = service.getAll(Map.of("idMedidor", b.getIdMedidor().toString()));

        JsonNode renglon = json.valueToTree(res).get(0);
        assertFalse(renglon.has("deMedidorAnterior"));
        assertFalse(renglon.has("fechaReemplazo"));
        assertFalse(renglon.has("conHistorial"));
        assertFalse(renglon.has("camposHistorial"));
        verify(medidoresRepository, never()).findIdReemplazaA(any());
    }

    @Test
    void incluirReemplazadosFalse_igualQueSinParametro() throws Exception {
        devuelve(List.of(lectura(b, "0", "10", "10", FECHA_REEMPLAZO.plusDays(1))));

        List<BitacoraMedicionResponseDTO> res = service.getAll(
                Map.of("idMedidor", b.getIdMedidor().toString(), "incluirReemplazados", "false"));

        assertFalse(json.valueToTree(res).get(0).has("deMedidorAnterior"));
        verify(medidoresRepository, never()).findIdReemplazaA(any());
    }

    @Test
    void conHistorial_marcaLecturasDelAnterior_yConsumoNoCruzaElCambio() throws Exception {
        BitacoraMedicionEntity deA = lectura(a, "152000", "152340.5", "340.5", FECHA_REEMPLAZO.minusHours(1));
        BitacoraMedicionEntity deB = lectura(b, "0", "25", "25", FECHA_REEMPLAZO.plusDays(1));
        devuelve(List.of(deA, deB));

        List<BitacoraMedicionResponseDTO> res = service.getAll(
                Map.of("idMedidor", b.getIdMedidor().toString(), "incluirReemplazados", "true"));

        verify(medidoresRepository).findIdReemplazaA(b.getIdMedidor());
        verify(medidoresRepository).findIdReemplazaA(a.getIdMedidor());
        verify(repository, times(1)).findAll(any(Specification.class), any(Sort.class));

        JsonNode arr = json.valueToTree(res);
        assertEquals(2, arr.size());
        assertTrue(arr.get(0).get("deMedidorAnterior").asBoolean());
        assertEquals("2026-11-28T09:15:00", arr.get(0).get("fechaReemplazo").asText());
        assertEquals(a.getIdMedidor().toString(), arr.get(0).get("medidor").get("idMedidor").asText());

        assertFalse(arr.get(1).get("deMedidorAnterior").asBoolean());
        assertTrue(arr.get(1).has("fechaReemplazo"));
        assertTrue(arr.get(1).get("fechaReemplazo").isNull());
        // La primera lectura de B conserva su consumo (25), no 25 - 152340.5.
        assertEquals(0, new BigDecimal("25").compareTo(res.get(1).getConsumo()));
    }
}
