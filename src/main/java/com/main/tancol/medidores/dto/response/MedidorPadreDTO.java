package com.main.tancol.medidores.dto.response;

import com.main.tancol.medidores.entities.MedidoresEntity;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.UUID;

/** Referencia plana al medidor padre (sin hijos ni padre propio, para no recursar en el JSON). */
@Getter
@AllArgsConstructor
public class MedidorPadreDTO {
    private UUID id;
    private String nombre;
    private String alias;

    public static MedidorPadreDTO de(MedidoresEntity medidor) {
        return medidor == null ? null : new MedidorPadreDTO(medidor.getIdMedidor(), medidor.getNombre(), medidor.getAlias());
    }
}
