package com.main.tancol.cliente.service;

import com.main.tancol.cliente.dto.response.CreditoClienteResponseDTO;
import com.main.tancol.common.exceptions.exeption.GenericExeption;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Cálculo puro del crédito del cliente (Buzón 22.3), sin BD.
 * <ul>
 *   <li>{@code saldo}: suma de las ventas a crédito recibidas (no hay registro de abonos en el modelo).</li>
 *   <li>{@code vencido}: parte del saldo cuya fecha + días de crédito ya pasó (vence el día fecha + días; es
 *       vencido a partir del día siguiente). Sin días de crédito capturados, vence el mismo día de la venta.</li>
 *   <li>{@code disponible}: límite − saldo, sin bajar de 0; null si no hay límite.</li>
 * </ul>
 */
public final class CreditoClienteCalculadora {

    private CreditoClienteCalculadora() {
    }

    /** Una venta a crédito: fecha de la liquidación e importe. */
    public record VentaCredito(LocalDate fecha, BigDecimal monto) {
    }

    public static void validarLimite(BigDecimal limite) {
        if (limite != null && limite.signum() < 0) {
            throw new GenericExeption("El límite de crédito no puede ser negativo");
        }
    }

    public static CreditoClienteResponseDTO calcular(BigDecimal limite, Long diasDeCredito,
                                                     List<VentaCredito> ventas, LocalDate hoy) {
        long dias = diasDeCredito == null || diasDeCredito < 0 ? 0 : diasDeCredito;
        BigDecimal saldo = BigDecimal.ZERO;
        BigDecimal vencido = BigDecimal.ZERO;
        if (ventas != null) {
            for (VentaCredito venta : ventas) {
                if (venta == null || venta.monto() == null) continue;
                saldo = saldo.add(venta.monto());
                if (venta.fecha() != null && venta.fecha().plusDays(dias).isBefore(hoy)) {
                    vencido = vencido.add(venta.monto());
                }
            }
        }
        BigDecimal disponible = limite == null ? null : limite.subtract(saldo).max(BigDecimal.ZERO);
        return new CreditoClienteResponseDTO(limite, saldo, disponible, vencido);
    }

    /**
     * Convierte las filas de {@code CreditoClienteRepository.ventas}
     * ([fecha, importe, cantidad, precio, descuento]). Usa el importe guardado; si viene null (la partida aún no
     * lo calculó), lo calcula como cantidad × (precio − descuento).
     */
    public static List<VentaCredito> desdeFilas(List<Object[]> filas) {
        List<VentaCredito> ventas = new ArrayList<>();
        if (filas == null) return ventas;
        for (Object[] fila : filas) {
            if (fila == null) continue;
            LocalDate fecha = fila[0] instanceof LocalDateTime fechaHora ? fechaHora.toLocalDate()
                    : fila[0] instanceof LocalDate dia ? dia : null;
            BigDecimal monto = (BigDecimal) fila[1];
            if (monto == null) {
                BigDecimal cantidad = cero((BigDecimal) fila[2]);
                BigDecimal precio = cero((BigDecimal) fila[3]);
                BigDecimal descuento = cero((BigDecimal) fila[4]);
                monto = cantidad.multiply(precio.subtract(descuento));
            }
            ventas.add(new VentaCredito(fecha, monto));
        }
        return ventas;
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }
}
