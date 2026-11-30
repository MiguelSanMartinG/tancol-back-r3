package com.main.tancol.codigopostal.service;

import com.main.tancol.codigopostal.dto.CodigoPostalDTOs.Asentamiento;
import com.main.tancol.codigopostal.dto.CodigoPostalDTOs.Importacion;
import com.main.tancol.codigopostal.dto.CodigoPostalDTOs.InfoCodigoPostal;
import com.main.tancol.codigopostal.entities.CodigoPostalEntity;
import com.main.tancol.codigopostal.repositories.CodigoPostalRepository;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CodigoPostalServiceTest {

    @Mock
    private CodigoPostalRepository repository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private CodigoPostalService service;

    @AfterEach
    void limpiarSesion() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void buscarDevuelveAsentamientosSinRepetidosEnOrdenYCiudadVacia() {
        when(repository.findByCodigoPostalOrderByOrdenAsc("20000")).thenReturn(List.of(
                fila("20000", "Rancho Viejo", "Ranchería", null, 1),
                fila("20000", "Las Flores", "Colonia", null, 2),
                fila("20000", "Rancho Viejo", "Ranchería", null, 3)));

        InfoCodigoPostal info = service.buscar("20000").orElseThrow();

        assertEquals("20000", info.cp());
        assertEquals("Aguascalientes", info.estado());
        assertEquals("Aguascalientes", info.municipio());
        assertEquals("", info.ciudad());
        assertEquals(List.of(new Asentamiento("Rancho Viejo", "Ranchería"), new Asentamiento("Las Flores", "Colonia")),
                info.asentamientos());
    }

    @Test
    void buscarVacioSiNoExiste() {
        when(repository.findByCodigoPostalOrderByOrdenAsc("99999")).thenReturn(List.of());

        assertTrue(service.buscar("99999").isEmpty());
    }

    @Test
    void importarSoloAdmin() {
        sesion("capturista", 15L);
        MockMultipartFile archivo = new MockMultipartFile("archivo", "CPdescarga.txt", "text/plain",
                CodigoPostalParserTest.muestraLatin1());

        assertThrows(AccessDeniedException.class, () -> service.importar(archivo));
        verify(jdbcTemplate, never()).update(anyString());
    }

    @Test
    void importarReemplazaElCatalogoEnLotes() {
        sesion("admin", 1L);
        MockMultipartFile archivo = new MockMultipartFile("archivo", "CPdescarga.txt", "text/plain",
                CodigoPostalParserTest.muestraLatin1());

        Importacion resultado = service.importar(archivo);

        assertEquals(3, resultado.codigosPostales());
        assertEquals(4, resultado.asentamientos());
        verify(jdbcTemplate).update(CodigoPostalService.SQL_BORRAR);
        verify(jdbcTemplate).batchUpdate(eq(CodigoPostalService.SQL_INSERTAR), anyCollection(),
                eq(CodigoPostalService.TAMANO_LOTE), any());
    }

    @Test
    void importarSinDatosNoBorraElCatalogo() {
        sesion("admin", 1L);
        byte[] soloEncabezados = String.join("\n",
                "aviso",
                "d_codigo|d_asenta|d_tipo_asenta|D_mnpio|d_estado|d_ciudad",
                "renglon roto").getBytes();
        MockMultipartFile archivo = new MockMultipartFile("archivo", "CPdescarga.txt", "text/plain", soloEncabezados);

        assertThrows(GenericExeption.class, () -> service.importar(archivo));
        verify(jdbcTemplate, never()).update(anyString());
        verify(jdbcTemplate, never()).batchUpdate(anyString(), anyCollection(), anyInt(), any());
    }

    private static CodigoPostalEntity fila(String cp, String nombre, String tipo, String ciudad, int orden) {
        return CodigoPostalEntity.builder()
                .codigoPostal(cp)
                .asentamiento(nombre)
                .tipoAsentamiento(tipo)
                .municipio("Aguascalientes")
                .estado("Aguascalientes")
                .ciudad(ciudad)
                .orden(orden)
                .build();
    }

    private static void sesion(String usuario, Long idEmpleado) {
        EmpleadosEntity empleado = new EmpleadosEntity();
        empleado.setNombreUsuario(usuario);
        empleado.setIdEmpleado(idEmpleado);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(empleado, null, List.of()));
    }
}
