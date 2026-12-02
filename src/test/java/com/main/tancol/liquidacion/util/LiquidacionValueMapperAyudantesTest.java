package com.main.tancol.liquidacion.util;

import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.liquidacion.dto.response.LiquidacionListResponseDTO;
import com.main.tancol.liquidacion.entities.LiquidacionEntity;
import com.main.tancol.logistica.entities.rutas.RutasEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiquidacionValueMapperAyudantesTest {

    private static final UUID LIQ_1 = UUID.randomUUID();
    private static final UUID LIQ_2 = UUID.randomUUID();
    private static final UUID EMP_1 = UUID.randomUUID();
    private static final UUID EMP_2 = UUID.randomUUID();

    @Test
    void agrupaPorLiquidacionSinRepetirYRecortaNombres() {
        Map<UUID, List<LiquidacionListResponseDTO.AyudanteResumen>> r = LiquidacionValueMapper.agruparAyudantes(List.of(
                new Object[]{LIQ_1, EMP_1, "Luis Oziel ", " Osorio", "Izaguirre "},
                new Object[]{LIQ_1, EMP_1, "Luis Oziel", "Osorio", "Izaguirre"},
                new Object[]{LIQ_1, EMP_2, "Ana", "Ruiz", null},
                new Object[]{LIQ_2, EMP_1, "Luis Oziel", "Osorio", "Izaguirre"},
                new Object[]{LIQ_2, null, "x", "y", "z"}));

        assertEquals(2, r.size());
        List<LiquidacionListResponseDTO.AyudanteResumen> liq1 = r.get(LIQ_1);
        assertEquals(2, liq1.size());
        assertEquals(new LiquidacionListResponseDTO.AyudanteResumen(EMP_1, "Luis Oziel", "Osorio", "Izaguirre"), liq1.get(0));
        assertEquals(new LiquidacionListResponseDTO.AyudanteResumen(EMP_2, "Ana", "Ruiz", null), liq1.get(1));
        assertEquals(1, r.get(LIQ_2).size());
    }

    @Test
    void sinFilasRegresaMapaVacio() {
        assertTrue(LiquidacionValueMapper.agruparAyudantes(List.of()).isEmpty());
        assertTrue(LiquidacionValueMapper.agruparAyudantes(null).isEmpty());
    }

    @Test
    void renglonLlevaAyudantesYChoferRecortado() {
        EmpleadosEntity chofer = new EmpleadosEntity();
        chofer.setId(EMP_2);
        chofer.setNombre("Luis Armando ");
        chofer.setPrimerApellido("Tudón");
        chofer.setSegundoApellido(" Cedillo");
        chofer.setNombreUsuario("028");
        RutasEntity ruta = new RutasEntity();
        ruta.setChofer(chofer);
        LiquidacionEntity entity = new LiquidacionEntity();
        entity.setIdLiquidacion(LIQ_1);
        entity.setRuta(ruta);
        List<LiquidacionListResponseDTO.AyudanteResumen> ayudantes =
                List.of(new LiquidacionListResponseDTO.AyudanteResumen(EMP_1, "Luis Oziel", "Osorio", "Izaguirre"));

        LiquidacionListResponseDTO r = LiquidacionValueMapper.LiquidacionEntityToListResponse(entity, 3, BigDecimal.TEN, ayudantes);

        assertEquals(ayudantes, r.ayudantes());
        assertEquals("Luis Armando", r.chofer().nombre());
        assertEquals("Cedillo", r.chofer().apellidoMaterno());
        assertEquals("028", r.chofer().nombreUsuario());
    }

    @Test
    void renglonSinAyudantesLlevaListaVacia() {
        LiquidacionEntity entity = new LiquidacionEntity();
        entity.setIdLiquidacion(LIQ_1);

        assertTrue(LiquidacionValueMapper.LiquidacionEntityToListResponse(entity, 0, null).ayudantes().isEmpty());
        assertTrue(LiquidacionValueMapper.LiquidacionEntityToListResponse(entity, 0, null, null).ayudantes().isEmpty());
    }
}
