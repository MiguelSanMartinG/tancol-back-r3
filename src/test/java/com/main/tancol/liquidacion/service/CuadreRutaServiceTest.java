package com.main.tancol.liquidacion.service;

import com.main.tancol.liquidacion.dto.cuadre.CuadreRutaResponseDTO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CuadreRutaServiceTest {

    private static final UUID LIQUIDO = UUID.randomUUID();
    private static final UUID GARRAFON = UUID.randomUUID();

    @Test
    void uneSalidasRegresosYMermasPorProducto() {
        CuadreRutaResponseDTO cuadre = CuadreRutaService.combinar(
                List.of(fila(LIQUIDO, "Liquido 20L", "120", "8"), fila(GARRAFON, "Garrafon", "40", "0")),
                List.<Object[]>of(new Object[]{LIQUIDO, "Liquido 20L", new BigDecimal("2")}));

        assertEquals(2, cuadre.productos().size());
        CuadreRutaResponseDTO.Producto garrafon = cuadre.productos().get(0);
        CuadreRutaResponseDTO.Producto liquido = cuadre.productos().get(1);
        assertEquals("Garrafon", garrafon.nombre());
        assertEquals(0, BigDecimal.ZERO.compareTo(garrafon.mermas()));
        assertEquals(LIQUIDO, liquido.idProducto());
        assertEquals(new BigDecimal("120"), liquido.salida());
        assertEquals(new BigDecimal("8"), liquido.regreso());
        assertEquals(new BigDecimal("2"), liquido.mermas());
    }

    @Test
    void mermaSinFilaDeSalidaNoSePierde() {
        CuadreRutaResponseDTO cuadre = CuadreRutaService.combinar(
                List.of(), List.<Object[]>of(new Object[]{GARRAFON, "Garrafon", new BigDecimal("3")}));

        assertEquals(1, cuadre.productos().size());
        assertEquals("Garrafon", cuadre.productos().get(0).nombre());
        assertEquals(0, BigDecimal.ZERO.compareTo(cuadre.productos().get(0).salida()));
        assertEquals(new BigDecimal("3"), cuadre.productos().get(0).mermas());
    }

    @Test
    void sinTrayectosDevuelveListaVaciaYToleraNulos() {
        assertTrue(CuadreRutaService.combinar(null, null).productos().isEmpty());
        CuadreRutaResponseDTO cuadre = CuadreRutaService.combinar(
                List.<Object[]>of(new Object[]{LIQUIDO, "Liquido 20L", null, 5L}), List.of());
        assertEquals(0, BigDecimal.ZERO.compareTo(cuadre.productos().get(0).salida()));
        assertEquals(new BigDecimal("5"), cuadre.productos().get(0).regreso());
    }

    private static Object[] fila(UUID id, String nombre, String salida, String regreso) {
        return new Object[]{id, nombre, new BigDecimal(salida), new BigDecimal(regreso)};
    }
}
