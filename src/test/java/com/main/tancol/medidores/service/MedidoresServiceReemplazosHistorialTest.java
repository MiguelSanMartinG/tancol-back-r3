package com.main.tancol.medidores.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MedidoresServiceReemplazosHistorialTest {

    @Test
    void mensajeDeCierre_separaElMensajeDelReinicio() {
        assertEquals("Se rompió", MedidoresService.mensajeDeCierre(
                "Cierre por reemplazo: lo reemplaza Medidor 3B (Pozo). Se rompió", "Medidor 3B (Pozo)"));
    }

    @Test
    void mensajeDeCierre_sinMensaje_null() {
        assertNull(MedidoresService.mensajeDeCierre("Cierre por reemplazo: lo reemplaza Medidor 3B.", "Medidor 3B"));
    }

    @Test
    void mensajeDeCierre_comentarioEditado_null() {
        assertNull(MedidoresService.mensajeDeCierre("Lectura corregida", "Medidor 3B"));
        assertNull(MedidoresService.mensajeDeCierre(null, "Medidor 3B"));
    }

    @Test
    void mensajeDeCierre_nuevoRenombrado_regresaComentarioEntero() {
        String comentario = "Cierre por reemplazo: lo reemplaza Medidor viejo. Se rompió";
        assertEquals(comentario, MedidoresService.mensajeDeCierre(comentario, "Medidor nuevo"));
    }
}
