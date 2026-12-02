package com.main.tancol.medidores.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Un reemplazo de la cadena de un medidor: el medidor que salió, cuándo, con qué lectura y por qué. */
@Getter
@AllArgsConstructor
public class ReemplazoMedidorDTO {
    private UUID idMedidorAnterior;
    private String nombreAnterior;
    private LocalDateTime fecha;
    /** Lectura de cierre del medidor anterior, en litros como la bitácora. */
    private BigDecimal medicionAnterior;
    /** Mensaje capturado al reiniciar; null si no hubo o no se pudo recuperar. */
    private String mensaje;
}
