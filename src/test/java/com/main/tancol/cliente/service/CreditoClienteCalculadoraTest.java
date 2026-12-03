package com.main.tancol.cliente.service;

import com.main.tancol.cliente.dto.response.CreditoClienteResponseDTO;
import com.main.tancol.cliente.service.CreditoClienteCalculadora.VentaCredito;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CreditoClienteCalculadoraTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 3);

    @Test
    void saldoDisponibleYVencidoConLimite() {
        List<VentaCredito> ventas = List.of(
                new VentaCredito(HOY.minusDays(40), new BigDecimal("1200")), // venció el 02-11: vencida
                new VentaCredito(HOY.minusDays(30), new BigDecimal("1000")), // vence hoy: aún no
                new VentaCredito(HOY, new BigDecimal("1000")));

        CreditoClienteResponseDTO credito = CreditoClienteCalculadora.calcular(new BigDecimal("5000"), 30L, ventas, HOY);

        assertEquals(new BigDecimal("5000"), credito.limite());
        assertEquals(new BigDecimal("3200"), credito.saldo());
        assertEquals(new BigDecimal("1800"), credito.disponible());
        assertEquals(new BigDecimal("1200"), credito.vencido());
    }

    @Test
    void sinLimiteDisponibleEsNull() {
        CreditoClienteResponseDTO credito = CreditoClienteCalculadora.calcular(null, 15L,
                List.of(new VentaCredito(HOY, new BigDecimal("300"))), HOY);

        assertNull(credito.limite());
        assertNull(credito.disponible());
        assertEquals(new BigDecimal("300"), credito.saldo());
        assertEquals(BigDecimal.ZERO, credito.vencido());
    }

    @Test
    void saldoMayorAlLimiteDejaDisponibleEnCero() {
        CreditoClienteResponseDTO credito = CreditoClienteCalculadora.calcular(new BigDecimal("100"), 30L,
                List.of(new VentaCredito(HOY, new BigDecimal("250"))), HOY);
        assertEquals(BigDecimal.ZERO, credito.disponible());
    }

    @Test
    void sinDiasDeCreditoVenceElMismoDia() {
        CreditoClienteResponseDTO credito = CreditoClienteCalculadora.calcular(null, null, List.of(
                new VentaCredito(HOY, new BigDecimal("10")),
                new VentaCredito(HOY.minusDays(1), new BigDecimal("20"))), HOY);
        assertEquals(new BigDecimal("20"), credito.vencido());
        assertEquals(new BigDecimal("30"), credito.saldo());
    }

    @Test
    void sinVentasTodoEnCero() {
        CreditoClienteResponseDTO credito = CreditoClienteCalculadora.calcular(new BigDecimal("500"), 30L, List.of(), HOY);
        assertEquals(BigDecimal.ZERO, credito.saldo());
        assertEquals(new BigDecimal("500"), credito.disponible());
        assertEquals(BigDecimal.ZERO, credito.vencido());
    }

    @Test
    void filasUsanImporteOCalculanCantidadPorPrecioMenosDescuento() {
        List<VentaCredito> ventas = CreditoClienteCalculadora.desdeFilas(List.of(
                new Object[]{HOY.atStartOfDay(), new BigDecimal("150.00"), null, null, null},
                new Object[]{LocalDateTime.of(2026, 11, 1, 9, 30), null,
                        new BigDecimal("10"), new BigDecimal("25"), new BigDecimal("5")}));

        assertEquals(new BigDecimal("150.00"), ventas.get(0).monto());
        assertEquals(HOY, ventas.get(0).fecha());
        assertEquals(0, new BigDecimal("200").compareTo(ventas.get(1).monto()));
        assertEquals(LocalDate.of(2026, 11, 1), ventas.get(1).fecha());
    }

    @Test
    void limiteNegativoEsRechazado() {
        assertThrows(GenericExeption.class, () -> CreditoClienteCalculadora.validarLimite(new BigDecimal("-1")));
        CreditoClienteCalculadora.validarLimite(null);
        CreditoClienteCalculadora.validarLimite(BigDecimal.ZERO);
    }
}
