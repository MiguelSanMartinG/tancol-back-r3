package com.main.tancol.codigopostal.controllers;

import com.main.tancol.codigopostal.dto.CodigoPostalDTOs.Asentamiento;
import com.main.tancol.codigopostal.dto.CodigoPostalDTOs.InfoCodigoPostal;
import com.main.tancol.codigopostal.service.CodigoPostalService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CodigoPostalControllerTest {

    @Mock
    private CodigoPostalService service;

    @InjectMocks
    private CodigoPostalController controller;

    @Test
    void respondeOkConLosDatosDelCodigo() {
        InfoCodigoPostal info = new InfoCodigoPostal("64000", "Nuevo León", "Monterrey", "Monterrey",
                List.of(new Asentamiento("Monterrey Centro", "Colonia"), new Asentamiento("La Finca", "Colonia")));
        when(service.buscar("64000")).thenReturn(Optional.of(info));

        ResponseEntity<InfoCodigoPostal> respuesta = controller.buscar("64000");

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());
        assertEquals(info, respuesta.getBody());
    }

    @Test
    void respondeNoContentSinCuerpoSiNoExiste() {
        when(service.buscar("99999")).thenReturn(Optional.empty());

        ResponseEntity<InfoCodigoPostal> respuesta = controller.buscar("99999");

        assertEquals(HttpStatus.NO_CONTENT, respuesta.getStatusCode());
        assertNull(respuesta.getBody());
    }

    @Test
    void respondeBadRequestSiNoSonCincoDigitos() {
        for (String cp : List.of("6400", "640000", "64a00", " 6400")) {
            ResponseEntity<InfoCodigoPostal> respuesta = controller.buscar(cp);

            assertEquals(HttpStatus.BAD_REQUEST, respuesta.getStatusCode(), cp);
            assertNull(respuesta.getBody());
        }
        verify(service, never()).buscar(any());
    }
}
