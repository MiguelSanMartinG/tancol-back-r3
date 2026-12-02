package com.main.tancol.medidores.util;

import com.main.tancol.medidores.dto.response.MedidoresResponseDTO;
import com.main.tancol.medidores.entities.MedidoresEntity;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MedidoresValueMapperPadreTest {

    private static MedidoresEntity medidor(String nombre, String alias) {
        MedidoresEntity m = new MedidoresEntity();
        m.setIdMedidor(UUID.randomUUID());
        m.setNombre(nombre);
        m.setAlias(alias);
        return m;
    }

    @Test
    void medidorRaiz_noTraePadre() {
        MedidoresResponseDTO dto = MedidoresValueMapper.MedidoresEntityToResponse(medidor("General", "MG"));
        assertNull(dto.getMedidorPadre());
    }

    @Test
    void medidorHijo_traePadrePlano() {
        MedidoresEntity padre = medidor("Medidor general", "MG");
        MedidoresEntity hijo = medidor("Pozo 1", "P1");
        hijo.setMedidorPadre(padre);
        padre.getMedidoresHijos().add(hijo);

        MedidoresResponseDTO dto = MedidoresValueMapper.MedidoresEntityToResponse(hijo);

        assertNotNull(dto.getMedidorPadre());
        assertEquals(padre.getIdMedidor(), dto.getMedidorPadre().getId());
        assertEquals("Medidor general", dto.getMedidorPadre().getNombre());
        assertEquals("MG", dto.getMedidorPadre().getAlias());
    }
}
