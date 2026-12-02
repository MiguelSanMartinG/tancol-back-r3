package com.main.tancol.medidores.dto.response;

import com.main.tancol.almacen.dto.response.UnidadesMedidaResponseDTO;
import com.main.tancol.medidores.enums.TiposAgua;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@AllArgsConstructor
@Getter
@Builder
public class MedidoresResponseDTO {
    private String nombre;
    private String alias;
    private UUID idMedidor;
    private TiposAgua tipoAgua;
    private BigDecimal ultimaMedicion;
    private BigDecimal alertaConsumoLitros;
    private MedidorRefDTO reemplazadoPor;
    private MedidorRefDTO reemplazaA;
    private LocalDateTime fechaReemplazo;
    /** Solo en GET medidores/{id}: cadena de medidores que este reemplazó, del más reciente al más antiguo. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Setter
    private List<ReemplazoMedidorDTO> reemplazos;
    private LocalDateTime fechaUltimaMedicion;
    private List<SistemasDeAlmacenamientoResponseDTO> sistemasDeAlmacenamiento;
    private UnidadesMedidaResponseDTO unidadMedida;
    private List<MedidoresResponseSimpleDTO> medidoresHijos;
    /** Medidor al que pertenece este; null si es raíz. */
    private MedidorPadreDTO medidorPadre;
    private Boolean enabled;
    /** Existe bitácora registrada hoy para este medidor. */
    private Boolean bitacoraHoy;
    /** Alias de bitacoraHoy: indica si los datos del día están actualizados. */
    private Boolean medidoHoy;
    private BigDecimal consumoHoy;
    /** Solo medidores padre: suma del consumo de hoy de sus hijos. */
    private BigDecimal sumaConsumoHijos;
    /** Solo medidores padre: consumoHoy del padre menos sumaConsumoHijos. */
    private BigDecimal diferenciaVsHijos;
    /** Solo medidores padre: todos los hijos tienen bitácora hoy. */
    private Boolean todosHijosMedidosHoy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean deleted;
}
