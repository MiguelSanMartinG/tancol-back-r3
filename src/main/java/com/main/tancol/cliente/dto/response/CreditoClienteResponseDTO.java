package com.main.tancol.cliente.dto.response;

import java.math.BigDecimal;

/**
 * Crédito del cliente (Buzón 22.3): {@code {"limite": 5000, "saldo": 3200, "disponible": 1800, "vencido": 0}}.
 * Sin límite capturado: {@code limite} y {@code disponible} son null.
 */
public record CreditoClienteResponseDTO(BigDecimal limite, BigDecimal saldo, BigDecimal disponible, BigDecimal vencido) {
}
