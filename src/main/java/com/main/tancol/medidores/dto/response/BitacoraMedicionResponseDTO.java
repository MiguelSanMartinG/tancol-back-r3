package com.main.tancol.medidores.dto.response;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@AllArgsConstructor
@Getter
@Builder
public class BitacoraMedicionResponseDTO {
    private UUID id;
    private BigDecimal medicionFinal;
    private BigDecimal medicionInicial;
    private MedidoresResponseDTO medidor;
    private BigDecimal consumo;
    private BigDecimal liquidado;
    private BigDecimal quedadoEnPipa;
    private BigDecimal litrosMinuto;
    private BigDecimal diferencia;
    private Boolean medidoHoy;
    private String usuario;
    private String comentario;
    private LocalDateTime cratedAt;

    /** Solo con incluirReemplazados=true: la lectura es de un medidor que el consultado reemplazó. */
    @JsonIgnore
    private Boolean deMedidorAnterior;
    /** Solo con incluirReemplazados=true: fecha de reemplazo del medidor de la lectura (null en las del consultado). */
    @JsonIgnore
    private LocalDateTime fechaReemplazo;
    /** Marca que la respuesta lleva los campos del historial; sin ella el JSON queda igual que antes. */
    @JsonIgnore
    private boolean conHistorial;

    /** Marca el renglón como parte de una consulta con historial de reemplazos. */
    public BitacoraMedicionResponseDTO conHistorial(boolean deMedidorAnterior, LocalDateTime fechaReemplazo) {
        this.conHistorial = true;
        this.deMedidorAnterior = deMedidorAnterior;
        this.fechaReemplazo = deMedidorAnterior ? fechaReemplazo : null;
        return this;
    }

    /** Escribe deMedidorAnterior y fechaReemplazo (aunque sea null) solo cuando se pidió el historial. */
    @JsonAnyGetter
    public Map<String, Object> camposHistorial() {
        if (!conHistorial) {
            return Map.of();
        }
        Map<String, Object> campos = new LinkedHashMap<>();
        campos.put("deMedidorAnterior", deMedidorAnterior);
        campos.put("fechaReemplazo", fechaReemplazo);
        return campos;
    }
}
