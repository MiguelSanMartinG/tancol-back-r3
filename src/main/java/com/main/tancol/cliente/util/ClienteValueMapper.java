package com.main.tancol.cliente.util;


import com.main.tancol.common.documentos.ConstanciaFiscalDTO;
import com.main.tancol.cliente.dto.request.ClienteRequestDTO;
import com.main.tancol.cliente.dto.response.ClienteResponseBasicoDTO;
import com.main.tancol.cliente.dto.response.ClienteResponseDTO;
import com.main.tancol.cliente.entities.ClienteEntity;
import com.main.tancol.cliente.entities.TipoClienteEntity;
import com.main.tancol.cliente.enums.OrigenRegistroCliente;
import com.main.tancol.logistica.entities.rutas.RutasEntity;
import com.main.tancol.logistica.util.ruta.RutasValueMapper;
import com.main.tancol.proveedor.enums.TipoPago;
import com.main.tancol.proveedor.util.InformacionFiscalValueMapper;
import org.apache.commons.lang3.ObjectUtils;

import java.util.Collections;
import java.util.List;

public class ClienteValueMapper {




    /** Buzón 20: origen al crear; si no viene, CATALOGO. */
    public static OrigenRegistroCliente origenAlCrear(ClienteRequestDTO dto) {
        return dto.getOrigenRegistro() != null ? dto.getOrigenRegistro() : OrigenRegistroCliente.CATALOGO;
    }

    /** Buzón 20: si no viene la marca, queda por completar todo lo que se registra desde la liquidación. */
    public static boolean incompletoAlCrear(ClienteRequestDTO dto, OrigenRegistroCliente origen) {
        if (dto.getRegistroIncompleto() != null) {
            return dto.getRegistroIncompleto();
        }
        return origen == OrigenRegistroCliente.LIQUIDACION;
    }

        public static ClienteEntity ClienteRequestToEntity(ClienteRequestDTO dto, TipoClienteEntity tipoClienteEntity, TipoPago tipoPago, RutasEntity rutasEntity) {
        OrigenRegistroCliente origen = origenAlCrear(dto);
        return ClienteEntity.builder()
                .origenRegistro(origen)
                .registroIncompleto(incompletoAlCrear(dto, origen))
                .nombreComercial(dto.getNombreComercial())
                .tipoDeCliente(tipoClienteEntity)
                .rutaAsociada(rutasEntity)
//                .tipoContribuyente(dto.getTipoContribuyente())
                .diasDeCredito(dto.getDiasDeCredito())
                .tipoPago(tipoPago)
                .correo(dto.getCorreo())
                .telefono(dto.getTelefono())
                .fechaAlta(dto.getFechaAlta())
                .comentario(dto.getComentario())
                .informacionFiscal(ObjectUtils.isEmpty(dto.getInformacionFiscal()) ? null : InformacionFiscalValueMapper.InformacionFiscalRequestToEntity(dto.getInformacionFiscal()))
                .constanciaFiscal(ConstanciaFiscalDTO.aEntidad(dto.getConstanciaFiscal()))
                .limiteCredito(dto.getLimiteCredito())
                .build();

    }

    public static ClienteResponseDTO ClienteEntityToResponse(ClienteEntity dto){
        return ClienteEntityToResponse(dto, Collections.emptyList(), Collections.emptyList());
    }

    public static ClienteResponseDTO ClienteEntityToResponse(ClienteEntity dto,
                                                            List<String> historialNombresComerciales,
                                                            List<String> historialRazonesSociales){
            if(dto == null)return null;
        return  ClienteResponseDTO.builder()
                .id(dto.getId())
                .noCliente(dto.getIdCliente())
                .correo(dto.getCorreo())
                .nombreComercial(dto.getNombreComercial())
                .tipoDeCliente(dto.getTipoDeCliente() != null ? TiposClientesValueMapper.TiposClientesEntityToSimpleResponse(dto.getTipoDeCliente()): null)
                .tipoPago(dto.getTipoPago())
                .diasDeCredito(dto.getDiasDeCredito())
                .telefono(dto.getTelefono())
                .fechaAlta(dto.getFechaAlta())
                .informacionFiscal(InformacionFiscalValueMapper.InformacionFiscalToResponseDTO(dto.getInformacionFiscal()))
                .constanciaFiscal(ConstanciaFiscalDTO.desdeEntidad(dto.getConstanciaFiscal()))
                .rutaAsociada(ObjectUtils.isNotEmpty(dto.getRutaAsociada()) ? RutasValueMapper.RutasEntityToResponse(dto.getRutaAsociada()): null)
                .comentario(dto.getComentario())
                .origenRegistro(dto.getOrigenRegistro() != null ? dto.getOrigenRegistro() : OrigenRegistroCliente.CATALOGO)
                .registroIncompleto(dto.isRegistroIncompleto())
                .createdAt(dto.getCreatedAt())
                .updatedAt(dto.getUpdatedAt())
                .enabled(dto.isEnabled())
                .esEmpleado(dto.isEsEmpleado())
                .historialNombresComerciales(historialNombresComerciales != null ? historialNombresComerciales : Collections.emptyList())
                .historialRazonesSociales(historialRazonesSociales != null ? historialRazonesSociales : Collections.emptyList())
                .limiteCredito(dto.getLimiteCredito())
                .build();
    }

    public static ClienteResponseBasicoDTO ClienteEntityToResponseBasico(ClienteEntity dto){
        return  ClienteResponseBasicoDTO.builder()
                .idCliente(dto.getId())
                .nombreComercial(dto.getNombreComercial())
                .tipoDeCliente(dto.getTipoDeCliente() != null ? TiposClientesValueMapper.TiposClientesEntityToSimpleResponse(dto.getTipoDeCliente()): null)
                .enabled(dto.isEnabled())
                .esEmpleado(dto.isEsEmpleado())
                .build();
    }


}
