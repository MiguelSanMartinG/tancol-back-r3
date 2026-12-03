package com.main.tancol.liquidacion.util;


import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.liquidacion.dto.ConteoEfectivoDTO;
import com.main.tancol.liquidacion.dto.request.LiquidacionRequestDTO;
import com.main.tancol.liquidacion.dto.response.LiquidacionListResponseDTO;
import com.main.tancol.liquidacion.dto.response.LiquidacionResponseDTO;
import com.main.tancol.liquidacion.entities.LiquidacionEntity;
import com.main.tancol.logistica.entities.rutas.RutasEntity;
import com.main.tancol.liquidacion.enums.EstadosLiquidacion;
import com.main.tancol.liquidacion.util.totalizados.LiquidacionTotalizadoValueMapper;
import com.main.tancol.logistica.util.ruta.RutasValueMapper;
import org.apache.commons.lang3.ObjectUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class LiquidacionValueMapper {

        public static LiquidacionEntity LiquidacionRequestToEntity(LiquidacionRequestDTO dto) {
        return LiquidacionEntity.builder()
                .fecha(dto.getFecha())
                .bloqueNota(dto.getBloqueNota())
                .estadosLiquidacion(ObjectUtils.isNotEmpty(dto.getEstado())? dto.getEstado(): EstadosLiquidacion.PENDIENTE)
                .observaciones(dto.getObservaciones())
                .conteoEfectivo(ConteoEfectivoDTO.normalizar(dto.getConteoEfectivo()))
                .liquidacionPartida(new LinkedList<>())
                .totalesPorProductos(new LinkedList<>())
                .build();

    }

    public static LiquidacionResponseDTO LiquidacionEntityToResponse(LiquidacionEntity dto){
        return  LiquidacionResponseDTO.builder()
                .idLiquidacion(dto.getIdLiquidacion())
                .folio(dto.getFolio())
                .ruta(ObjectUtils.isNotEmpty(dto.getRuta()) ? RutasValueMapper.RutasEntityToResponse(dto.getRuta()) : null)
                .bloqueNota(dto.getBloqueNota())
                .turno(dto.getTurno())
                .createdAt(dto.getCreatedAt())
                .updatedAt(dto.getUpdatedAt())
                .estadosLiquidacion(dto.getEstadosLiquidacion())
                .origenBitacora(dto.isOrigenBitacora())
                .partidas(ObjectUtils.isNotEmpty(dto.getLiquidacionPartida()) ?
                        dto.getLiquidacionPartida().stream().map(LiquidacionPartidaValueMapper::LiquidacionPartidaEntityToResponse).collect(Collectors.toList())
                        : new ArrayList<>())
                .totalizados(ObjectUtils.isNotEmpty(dto.getTotalesPorProductos()) ?
                        dto.getTotalesPorProductos().stream().map(LiquidacionTotalizadoValueMapper::LiquidacionTotalizadoEntityToResponse).collect(Collectors.toList())
                        : new ArrayList<>())
                .observaciones(dto.getObservaciones())
                .fecha(dto.getFecha())
                .motivoCancelacion(dto.getMotivoCancelacion())
                .usuarioCancelacion(dto.getUsuarioCancelacion())
                .fechaCancelacion(dto.getFechaCancelacion())
                .conteoEfectivo(dto.getConteoEfectivo())
                .build();
    }

    /** Fila ligera de la tabla; no toca partidas ni totalizados (vienen agregados por consulta). */
    public static LiquidacionListResponseDTO LiquidacionEntityToListResponse(LiquidacionEntity entity,
                                                                            long numeroPartidas,
                                                                            BigDecimal totalEstimado) {
        return LiquidacionEntityToListResponse(entity, numeroPartidas, totalEstimado, List.of());
    }

    public static LiquidacionListResponseDTO LiquidacionEntityToListResponse(LiquidacionEntity entity,
                                                                            long numeroPartidas,
                                                                            BigDecimal totalEstimado,
                                                                            List<LiquidacionListResponseDTO.AyudanteResumen> ayudantes) {
        RutasEntity ruta = entity.getRuta();
        EmpleadosEntity chofer = ruta != null ? ruta.getChofer() : null;
        return new LiquidacionListResponseDTO(
                entity.getIdLiquidacion(),
                entity.getFolio(),
                entity.getFecha(),
                ruta != null ? new LiquidacionListResponseDTO.RutaResumen(ruta.getId(), ruta.getNombre(), ruta.getNumero()) : null,
                chofer != null ? new LiquidacionListResponseDTO.ChoferResumen(
                        chofer.getId(),
                        recortar(chofer.getNombre()),
                        recortar(chofer.getPrimerApellido()),
                        recortar(chofer.getSegundoApellido()),
                        chofer.getNombreUsuario()) : null,
                entity.getBloqueNota(),
                numeroPartidas,
                totalEstimado != null ? totalEstimado : BigDecimal.ZERO,
                entity.getEstadosLiquidacion(),
                entity.isOrigenBitacora(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                ayudantes != null ? ayudantes : List.of()
        );
    }

    /**
     * Agrupa las filas de {@code LiquidacionRepository.ayudantesPorLiquidacion}
     * ([idLiquidacion, idEmpleado, nombre, primerApellido, segundoApellido]) por liquidación,
     * sin repetir empleado y con los nombres recortados. Conserva el orden de las filas.
     */
    public static Map<UUID, List<LiquidacionListResponseDTO.AyudanteResumen>> agruparAyudantes(List<Object[]> filas) {
        Map<UUID, Map<UUID, LiquidacionListResponseDTO.AyudanteResumen>> porLiquidacion = new LinkedHashMap<>();
        if (filas != null) {
            for (Object[] fila : filas) {
                UUID idLiquidacion = (UUID) fila[0];
                UUID idEmpleado = (UUID) fila[1];
                if (idLiquidacion == null || idEmpleado == null) {
                    continue;
                }
                porLiquidacion.computeIfAbsent(idLiquidacion, k -> new LinkedHashMap<>())
                        .putIfAbsent(idEmpleado, new LiquidacionListResponseDTO.AyudanteResumen(
                                idEmpleado,
                                recortar((String) fila[2]),
                                recortar((String) fila[3]),
                                recortar((String) fila[4])));
            }
        }
        Map<UUID, List<LiquidacionListResponseDTO.AyudanteResumen>> resultado = new LinkedHashMap<>();
        porLiquidacion.forEach((id, ayudantes) -> resultado.put(id, List.copyOf(ayudantes.values())));
        return resultado;
    }

    private static String recortar(String texto) {
        return texto == null ? null : texto.trim();
    }


}
