package com.main.tancol.cliente.util;

import com.main.tancol.cliente.dto.request.ClienteRequestDTO;
import com.main.tancol.cliente.enums.OrigenRegistroCliente;
import com.main.tancol.common.exceptions.exeption.FilterNotFound;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Buzón 20: valores por defecto de origen y marca al crear, y filtro de la página. */
class ClienteOrigenRegistroMapperTest {

    @Test
    void sinOrigenEsCatalogoYCompleto() {
        ClienteRequestDTO dto = request(null, null);
        OrigenRegistroCliente origen = ClienteValueMapper.origenAlCrear(dto);
        assertEquals(OrigenRegistroCliente.CATALOGO, origen);
        assertFalse(ClienteValueMapper.incompletoAlCrear(dto, origen));
    }

    @Test
    void liquidacionSinMarcaQuedaIncompleto() {
        ClienteRequestDTO dto = request(OrigenRegistroCliente.LIQUIDACION, null);
        assertTrue(ClienteValueMapper.incompletoAlCrear(dto, ClienteValueMapper.origenAlCrear(dto)));
    }

    @Test
    void laMarcaExplicitaManda() {
        ClienteRequestDTO dto = request(OrigenRegistroCliente.LIQUIDACION, false);
        assertFalse(ClienteValueMapper.incompletoAlCrear(dto, ClienteValueMapper.origenAlCrear(dto)));
        ClienteRequestDTO catalogo = request(OrigenRegistroCliente.CATALOGO, true);
        assertTrue(ClienteValueMapper.incompletoAlCrear(catalogo, ClienteValueMapper.origenAlCrear(catalogo)));
    }

    @Test
    void elMapeoAEntidadLlevaOrigenYMarca() {
        var entidad = ClienteValueMapper.ClienteRequestToEntity(
                request(OrigenRegistroCliente.LIQUIDACION, null), null, null, null);
        assertEquals(OrigenRegistroCliente.LIQUIDACION, entidad.getOrigenRegistro());
        assertTrue(entidad.isRegistroIncompleto());

        var respuesta = ClienteValueMapper.ClienteEntityToResponse(entidad);
        assertEquals(OrigenRegistroCliente.LIQUIDACION, respuesta.getOrigenRegistro());
        assertTrue(respuesta.isRegistroIncompleto());
    }

    @Test
    void filtroRegistroIncompleto() {
        assertTrue(ClientePageSpecification.parseBoolean(" TRUE "));
        assertFalse(ClientePageSpecification.parseBoolean("false"));
        assertThrows(FilterNotFound.class, () -> ClientePageSpecification.parseBoolean("si"));
    }

    private static ClienteRequestDTO request(OrigenRegistroCliente origen, Boolean incompleto) {
        return new ClienteRequestDTO("Tienda", UUID.randomUUID(), "CONTADO", null, LocalDateTime.now(),
                null, null, null, null, null, null, origen, incompleto, null);
    }
}
