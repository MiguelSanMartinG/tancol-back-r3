package com.main.tancol.cliente.entities;

import com.main.tancol.cliente.enums.OrigenRegistroCliente;
import com.main.tancol.common.documentos.ConstanciaFiscal;
import com.main.tancol.common.entities.base.BaseEntity;
import com.main.tancol.logistica.entities.rutas.RutasEntity;
import com.main.tancol.proveedor.entity.InformacionFiscal;
import com.main.tancol.proveedor.enums.TipoPago;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;


@Entity
@Table(name = "clientes")
@SuperBuilder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ClienteEntity extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @JdbcTypeCode(SqlTypes.UUID)
    private UUID id;

    @Column(name = "nombre_comercial")
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private String nombreComercial;

    private Integer idCliente;

//    @Enumerated
//    @Column(name = "tipo_contribuyente")
//    private TipoContribuyente tipoContribuyente;

    @ManyToOne
    @JoinColumn(name = "tipos_cliente_id")
    private TipoClienteEntity tipoDeCliente;

    @Column(name = "correo")
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private String correo;

    @Column(name = "telefono")
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private String telefono;

    @Column(name = "fecha_alta")
    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    private LocalDateTime fechaAlta;

    @Enumerated
    @Column(name = "tipo_pago")
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private TipoPago tipoPago;

    @Column(name = "dias_de_credito")
    private Long diasDeCredito;

    @ManyToOne
    @JoinColumn(name = "ruta_asociada_id")
    private RutasEntity rutaAsociada;

    @Embedded
    InformacionFiscal informacionFiscal;

    /** Constancia de situación fiscal (Buzón 15); null = sin constancia. */
    @Embedded
    private ConstanciaFiscal constanciaFiscal;

    @Column(name = "comentario", length = 800)
    private String comentario;

    @Column(name = "es_empleado", nullable = false)
    private boolean esEmpleado = false;

    @OneToMany(mappedBy = "cliente", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ClienteProductoEntity> clienteProductoRel = new LinkedHashSet<>();

    /** Buzón 20: desde dónde se dio de alta. Se fija al crear; el PUT no lo cambia. */
    @Enumerated(EnumType.STRING)
    @Column(name = "origen_registro", nullable = false, length = 20, updatable = false)
    private OrigenRegistroCliente origenRegistro;
    // --- Crédito (Buzón 22.3) ---

    /** Límite de crédito; null = sin límite. */
    @Column(name = "limite_credito", precision = 19, scale = 2)
    private java.math.BigDecimal limiteCredito;


    /** Buzón 20: alta rápida (p. ej. desde la liquidación) que falta completar en Clientes. */
    @Column(name = "registro_incompleto", nullable = false)
    private boolean registroIncompleto;

    @PrePersist
    void origenPorDefecto() {
        if (origenRegistro == null) {
            origenRegistro = OrigenRegistroCliente.CATALOGO;
        }
    }

}
