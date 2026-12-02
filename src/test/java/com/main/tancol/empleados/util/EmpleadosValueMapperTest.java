package com.main.tancol.empleados.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.main.tancol.empleados.dto.request.EmpleadosRequestDTO;
import com.main.tancol.empleados.dto.response.DepartamentoResponseDTO;
import com.main.tancol.empleados.dto.response.EmpleadosResponseDTO;
import com.main.tancol.empleados.dto.response.TiposEmpleadosResponseDTO;
import com.main.tancol.empleados.entities.DepartamentoEntity;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.empleados.entities.TiposEmpleadosEntity;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EmpleadosValueMapperTest {

    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private static EmpleadosEntity empleado(String nombre, String paterno, String materno, boolean deleted) {
        EmpleadosEntity e = new EmpleadosEntity();
        e.setId(UUID.randomUUID());
        e.setNombre(nombre);
        e.setPrimerApellido(paterno);
        e.setSegundoApellido(materno);
        e.setEnabled(true);
        e.setDeleted(deleted);
        return e;
    }

    @Test
    void fechaNacimiento_salePorElGet_comoAAAAMMDD_oNull() throws Exception {
        EmpleadosEntity e = empleado("Juan", "Pérez", "López", false);
        e.setFechaNacimiento(LocalDateTime.of(1990, 5, 14, 6, 0));
        JsonNode nodo = json.valueToTree(EmpleadosValueMapper.EmpleadosEntityToResponse(e));
        assertEquals("1990-05-14", nodo.get("fechaNacimiento").asText());

        e.setFechaNacimiento(null);
        nodo = json.valueToTree(EmpleadosValueMapper.EmpleadosEntityToResponse(e));
        assertTrue(nodo.get("fechaNacimiento").isNull());
    }

    @Test
    void fechaNacimiento_enElRequest_aceptaFechaSola_yFechaHora() throws Exception {
        String base = "{\"nombre\":\"Ana\",\"apellidoPaterno\":\"L\",\"apellidoMaterno\":\"R\",\"fechaNacimiento\":\"%s\"}";
        EmpleadosRequestDTO soloFecha = json.readValue(base.formatted("1990-05-14"), EmpleadosRequestDTO.class);
        assertEquals(LocalDateTime.of(1990, 5, 14, 0, 0), soloFecha.getFechaNacimiento());

        EmpleadosRequestDTO conHora = json.readValue(base.formatted("1990-05-14T06:00:00"), EmpleadosRequestDTO.class);
        assertEquals(LocalDateTime.of(1990, 5, 14, 6, 0), conHora.getFechaNacimiento());
    }

    @Test
    void empleadosDeDepartamento_yTipo_traenNombreYEstado_sinBorrados_yRecortados() {
        List<EmpleadosEntity> lista = new ArrayList<>(List.of(
                empleado("Juan  ", "Pérez ", "López", false),
                empleado("Borrado", "X", "Y", true)));

        DepartamentoEntity depto = new DepartamentoEntity();
        depto.setId(UUID.randomUUID());
        depto.setNombre("Producción");
        depto.setEmpleadosEntities(lista);
        DepartamentoResponseDTO d = DepartamentoMapper.DepartamentoEntityToResponseDTO(depto);

        TiposEmpleadosEntity tipo = new TiposEmpleadosEntity();
        tipo.setId(UUID.randomUUID());
        tipo.setNombre("Chofer");
        tipo.setEmpleadosEntities(lista);
        TiposEmpleadosResponseDTO t = TiposEmpleadosValueMapper.TiposEmpleadosEntityToResponse(tipo);

        for (List<EmpleadosResponseDTO> empleados : List.of(d.getEmpleados(), t.getEmpleados())) {
            assertEquals(1, empleados.size());
            EmpleadosResponseDTO e = empleados.get(0);
            assertEquals(lista.get(0).getId(), e.getIdEmpleado());
            assertEquals("Juan", e.getNombre());
            assertEquals("Pérez", e.getApellidoPaterno());
            assertEquals("López", e.getApellidoMaterno());
            assertTrue(e.getEnabled());
        }
    }
}
