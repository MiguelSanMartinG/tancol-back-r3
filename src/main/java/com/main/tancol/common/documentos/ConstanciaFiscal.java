package com.main.tancol.common.documentos;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/** Constancia de situación fiscal de un cliente o proveedor (Buzón 15). Sin archivo = sin constancia. */
@Embeddable
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConstanciaFiscal {

    /** Archivo subido por POST cliente|proveedor/documentos/archivo. */
    @Column(name = "constancia_archivo", length = 60)
    private String archivo;

    @Column(name = "constancia_fecha_emision")
    private LocalDate fechaEmision;

    /** Null si no tiene vigencia. */
    @Column(name = "constancia_fecha_vigencia")
    private LocalDate fechaVigencia;
}
