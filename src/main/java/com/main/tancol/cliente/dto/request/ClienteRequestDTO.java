package com.main.tancol.cliente.dto.request;

import com.main.tancol.cliente.enums.OrigenRegistroCliente;
import com.main.tancol.common.documentos.ConstanciaFiscalDTO;
import com.main.tancol.proveedor.dto.request.InformacionFiscalRequestDTO;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Value;

import java.time.LocalDateTime;
import java.util.UUID;

@Value
public class ClienteRequestDTO {
    @NotBlank
    String nombreComercial;
    @NotNull
    UUID idTipoDeCliente;
    @NotBlank
    String tipoPago;
    Long diasDeCredito;
    @NotNull
    LocalDateTime fechaAlta;
    String correo;
    String telefono;
    UUID idRuta;
    InformacionFiscalRequestDTO informacionFiscal;
    ConstanciaFiscalDTO constanciaFiscal;
    String comentario;
    /** Buzón 20: solo cuenta al crear (por defecto CATALOGO); el PUT lo ignora. */
    OrigenRegistroCliente origenRegistro;
    /** Buzón 20: null = al crear, true si el origen es LIQUIDACION; en el PUT, no cambia. */
    Boolean registroIncompleto;

    // --- Crédito (Buzón 22.3) ---
    /** Límite de crédito; null = sin límite. */
    java.math.BigDecimal limiteCredito;
    // Agrega campos aqu??
}
