package com.main.tancol.liquidacion.dto;

import com.main.tancol.common.exceptions.exeption.GenericExeption;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Conteo de efectivo del cierre de la liquidación (Buzón 22.4). Se guarda tal cual en
 * {@code liquidacion.conteo_efectivo} (jsonb):
 * {@code {"denominaciones": {"500": 1, "100": 2}, "total": 700, "diferencia": 2}}.
 * Las llaves son el valor de la denominación ("500", "0.5") y los valores, cuántas piezas.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConteoEfectivoDTO implements Serializable {
    private Map<String, Integer> denominaciones = new LinkedHashMap<>();
    private BigDecimal total;
    private BigDecimal diferencia;

    /**
     * Valida el conteo y completa lo que falte: denominaciones numéricas positivas con piezas
     * no negativas; quita las de 0 piezas; si no viene {@code total}, lo calcula. {@code null} se queda null.
     */
    public static ConteoEfectivoDTO normalizar(ConteoEfectivoDTO conteo) {
        if (conteo == null) {
            return null;
        }
        Map<String, Integer> limpias = new LinkedHashMap<>();
        BigDecimal calculado = BigDecimal.ZERO;
        if (conteo.getDenominaciones() != null) {
            for (Map.Entry<String, Integer> entrada : conteo.getDenominaciones().entrySet()) {
                BigDecimal valor = valorDenominacion(entrada.getKey());
                Integer piezas = entrada.getValue();
                if (piezas == null || piezas == 0) {
                    continue;
                }
                if (piezas < 0) {
                    throw new GenericExeption("Conteo de efectivo: la denominación " + entrada.getKey()
                            + " no puede tener piezas negativas");
                }
                limpias.put(entrada.getKey().trim(), piezas);
                calculado = calculado.add(valor.multiply(BigDecimal.valueOf(piezas)));
            }
        }
        BigDecimal total = conteo.getTotal() != null ? conteo.getTotal() : calculado;
        return new ConteoEfectivoDTO(limpias, total, conteo.getDiferencia());
    }

    private static BigDecimal valorDenominacion(String llave) {
        try {
            BigDecimal valor = new BigDecimal(llave == null ? "" : llave.trim());
            if (valor.signum() <= 0) {
                throw new NumberFormatException();
            }
            return valor;
        } catch (NumberFormatException e) {
            throw new GenericExeption("Conteo de efectivo: la denominación '" + llave + "' no es un valor válido");
        }
    }
}
