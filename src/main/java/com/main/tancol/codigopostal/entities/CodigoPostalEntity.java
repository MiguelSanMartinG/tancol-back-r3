package com.main.tancol.codigopostal.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Un asentamiento (colonia) del Catálogo Nacional de Códigos Postales de Correos de México.
 * Se carga con POST codigos-postales/importar; el catálogo no se distribuye en el repositorio.
 */
@Entity
@Table(name = "codigos_postales")
@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CodigoPostalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo_postal", nullable = false, length = 5, columnDefinition = "char(5)")
    private String codigoPostal;

    @Column(name = "asentamiento", nullable = false)
    private String asentamiento;

    @Column(name = "tipo_asentamiento")
    private String tipoAsentamiento;

    @Column(name = "municipio")
    private String municipio;

    @Column(name = "estado")
    private String estado;

    @Column(name = "ciudad")
    private String ciudad;

    /** Posición en el archivo de Correos de México, para responder en el orden del catálogo. */
    @Column(name = "orden", nullable = false)
    private Integer orden;
}
