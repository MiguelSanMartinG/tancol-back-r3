package com.main.tancol.medidores.service;

import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.exeptions.IDNotFound;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.empleados.helpers.EmpleadoContext;
import com.main.tancol.medidores.dto.request.BitacoraMedicionRequestDTO;
import com.main.tancol.medidores.dto.response.BitacoraMedicionResponseDTO;
import com.main.tancol.medidores.entities.BitacoraMedicionEntity;
import com.main.tancol.medidores.entities.MedidoresEntity;
import com.main.tancol.medidores.repositories.BitacoraMedicionRepository;
import com.main.tancol.medidores.repositories.MedidoresRepository;
import com.main.tancol.medidores.service.interfaces.IBitacoraMedicionService;
import com.main.tancol.medidores.util.BitacoraMedicionSpecification;
import com.main.tancol.medidores.util.BitacoraMedicionValueMapper;
import com.main.tancol.medidores.util.CadenaReemplazos;
import com.main.tancol.medidores.util.MedidorEstadoContext;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BitacoraMedicionService implements IBitacoraMedicionService {

    static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");

    private final BitacoraMedicionRepository repository;
    private final MedidoresRepository medidoresRepository;
    private final MedidorEstadoService medidorEstadoService;


    @Override
    @Transactional
    public BitacoraMedicionResponseDTO create(BitacoraMedicionRequestDTO dto) {
        MedidoresEntity medidor = medidoresRepository.findById(dto.getIdMedidor()).orElseThrow(() -> new IDNotFound("Medidor no encontrado"));
        if (medidor.getMedidorReemplazadoPor() != null) {
            MedidoresEntity nuevo = medidor.getMedidorReemplazadoPor();
            throw new GenericExeption("El medidor fue reemplazado por " + nuevo.getNombre()
                    + "; captura la lectura en " + nuevo.getNombre() + ".");
        }

        EmpleadosEntity emp = EmpleadoContext.getEmpleadoActual();

        BitacoraMedicionEntity registro = BitacoraMedicionEntity.builder()
                .medidor(medidor)
                .medidaInicial(medidor.getMedicion())
                .medidaActual(dto.getMedicionActual())
                .consumo(calcularConsumo(medidor.getIdMedidor(), medidor.getMedicion(), dto.getMedicionActual()))
                .liquidado(dto.getLiquidado())
                .quedadoEnPipa(dto.getQuedadoEnPipa())
                .litrosMinuto(dto.getLitrosMinuto())
                .comentario(dto.getComentario())
                .nombreUsuario(ObjectUtils.isNotEmpty(emp)? emp.getNombreUsuario() : "Sin Usuario")
                .build();

        medidor.setMedicion(dto.getMedicionActual());
        medidor.setFechaUltimaMedicion(LocalDateTime.now());
        medidoresRepository.save(medidor);

        BitacoraMedicionEntity guardado = repository.save(registro);
        MedidoresEntity medidorConHijos = medidoresRepository.findById(medidor.getIdMedidor()).orElse(medidor);
        guardado.setMedidor(medidorConHijos);
        MedidorEstadoContext estado = medidorEstadoService.construirContexto(List.of(medidorConHijos));
        return BitacoraMedicionValueMapper.BitacoraMedicionEntityToResponse(guardado, estado);
    }

    private BigDecimal calcularConsumo(UUID idMedidor, BigDecimal medicionActualMedidor, BigDecimal medicionNueva) {
        LocalDateTime inicioDia = LocalDate.now().atStartOfDay();
        BigDecimal medicionDiaAnterior = repository
                .findTopByMedidor_IdMedidorAndCreatedAtBeforeOrderByCreatedAtDesc(idMedidor, inicioDia)
                .map(BitacoraMedicionEntity::getMedidaActual)
                .orElse(medicionActualMedidor != null ? medicionActualMedidor : BigDecimal.ZERO);
        return medicionNueva.subtract(medicionDiaAnterior);
    }

    @Override
    public BitacoraMedicionResponseDTO getById(UUID id) {
        return null;
    }

    /**
     * Corrige la lectura capturada hoy. Solo se puede editar la última lectura del medidor y solo
     * mientras sea el mismo día (hora de México): a las 23:59:59 la lectura queda cerrada.
     * El consumo se recalcula contra la misma base que se usó al capturarla.
     */
    @Override
    @Transactional
    public BitacoraMedicionResponseDTO update(UUID id, BitacoraMedicionRequestDTO dto) {
        BitacoraMedicionEntity registro = repository.findById(id)
                .orElseThrow(() -> new IDNotFound("Lectura no encontrada"));
        if (dto.getMedicionActual() == null || dto.getMedicionActual().signum() <= 0) {
            throw new GenericExeption("La lectura debe ser mayor a cero.");
        }
        if (!esDeHoy(registro.getCreatedAt())) {
            throw new GenericExeption("La lectura ya está cerrada: solo se puede editar el mismo día en que se capturó.");
        }
        MedidoresEntity medidor = registro.getMedidor();
        boolean esUltima = repository.findTopByMedidor_IdMedidorOrderByCreatedAtDesc(medidor.getIdMedidor())
                .map(ultima -> ultima.getId().equals(registro.getId()))
                .orElse(false);
        if (!esUltima) {
            throw new GenericExeption("Solo se puede editar la última lectura del medidor.");
        }

        BigDecimal base = registro.getConsumo() != null && registro.getMedidaActual() != null
                ? registro.getMedidaActual().subtract(registro.getConsumo())
                : registro.getMedidaInicial();
        registro.setMedidaActual(dto.getMedicionActual());
        registro.setConsumo(dto.getMedicionActual().subtract(base));
        registro.setComentario(dto.getComentario());
        registro.setLiquidado(dto.getLiquidado());
        registro.setQuedadoEnPipa(dto.getQuedadoEnPipa());
        registro.setLitrosMinuto(dto.getLitrosMinuto());

        medidor.setMedicion(dto.getMedicionActual());
        medidoresRepository.save(medidor);

        BitacoraMedicionEntity guardado = repository.save(registro);
        MedidoresEntity medidorConHijos = medidoresRepository.findById(medidor.getIdMedidor()).orElse(medidor);
        guardado.setMedidor(medidorConHijos);
        MedidorEstadoContext estado = medidorEstadoService.construirContexto(List.of(medidorConHijos));
        return BitacoraMedicionValueMapper.BitacoraMedicionEntityToResponse(guardado, estado);
    }

    /** createdAt se guarda con la hora del servidor; el día de corte es el de México. */
    static boolean esDeHoy(LocalDateTime createdAt) {
        return esMismoDiaMexico(createdAt, ZonedDateTime.now(ZONA_MEXICO).toLocalDate(), ZoneId.systemDefault());
    }

    static boolean esMismoDiaMexico(LocalDateTime createdAt, LocalDate hoyMexico, ZoneId zonaServidor) {
        if (createdAt == null) {
            return false;
        }
        LocalDate diaMexico = createdAt.atZone(zonaServidor).withZoneSameInstant(ZONA_MEXICO).toLocalDate();
        return diaMexico.equals(hoyMexico);
    }

    @Override
    public BitacoraMedicionResponseDTO delete(UUID id) {
        return null;
    }

    static final String PARAM_INCLUIR_REEMPLAZADOS = "incluirReemplazados";
    static final String PARAM_ID_MEDIDOR = "idMedidor";

    /**
     * Lecturas ordenadas por fecha. Con idMedidor=B e incluirReemplazados=true trae también las de toda la
     * cadena de medidores que B reemplazó, en una sola consulta (medidor IN cadena) y con los demás filtros
     * aplicados al conjunto; cada renglón lleva deMedidorAnterior y fechaReemplazo. Sin el parámetro (o en
     * false) la respuesta es la de siempre. El consumo es el guardado en cada lectura, que se calcula solo
     * contra lecturas del mismo medidor: no se resta a través del cambio de medidor.
     */
    @Override
    public List<BitacoraMedicionResponseDTO> getAll(Map<String, String> params) {
        Map<String, String> filtros = params == null ? new HashMap<>() : new HashMap<>(params);
        boolean incluirReemplazados = Boolean.parseBoolean(filtros.remove(PARAM_INCLUIR_REEMPLAZADOS));
        String idMedidorParam = filtros.get(PARAM_ID_MEDIDOR);

        UUID idConsultado = null;
        Specification<BitacoraMedicionEntity> spec;
        if (incluirReemplazados && idMedidorParam != null) {
            idConsultado = UUID.fromString(idMedidorParam);
            filtros.remove(PARAM_ID_MEDIDOR);
            List<UUID> cadena = CadenaReemplazos.ids(idConsultado, medidoresRepository::findIdReemplazaA);
            spec = filterWithParameters(filtros).and(BitacoraMedicionSpecification.filterByIdMedidorIn(cadena));
        } else {
            spec = filterWithParameters(filtros);
        }

        Sort sort = Sort.by(Sort.Direction.ASC, "createdAt");
        List<BitacoraMedicionEntity> list = repository.findAll(spec, sort);
        Set<UUID> medidorIds = list.stream()
                .map(BitacoraMedicionEntity::getMedidor)
                .filter(Objects::nonNull)
                .map(MedidoresEntity::getIdMedidor)
                .collect(Collectors.toSet());
        List<MedidoresEntity> medidores = medidorIds.isEmpty()
                ? List.of()
                : medidoresRepository.findByIdMedidorIn(medidorIds);
        MedidorEstadoContext estado = medidorEstadoService.construirContexto(medidores);
        var medidoresPorId = medidores.stream()
                .collect(Collectors.toMap(MedidoresEntity::getIdMedidor, m -> m));
        UUID consultado = idConsultado;
        return list.stream()
                .map(bitacora -> {
                    if (bitacora.getMedidor() != null) {
                        MedidoresEntity medidor = medidoresPorId.get(bitacora.getMedidor().getIdMedidor());
                        if (medidor != null) {
                            bitacora.setMedidor(medidor);
                        }
                    }
                    BitacoraMedicionResponseDTO dto = BitacoraMedicionValueMapper.BitacoraMedicionEntityToResponse(bitacora, estado);
                    return consultado == null ? dto : marcarHistorial(dto, bitacora.getMedidor(), consultado);
                })
                .toList();
    }

    static BitacoraMedicionResponseDTO marcarHistorial(BitacoraMedicionResponseDTO dto, MedidoresEntity medidor, UUID idConsultado) {
        boolean deAnterior = medidor != null && !idConsultado.equals(medidor.getIdMedidor());
        return dto.conHistorial(deAnterior, deAnterior ? medidor.getFechaReemplazo() : null);
    }

    public Specification<BitacoraMedicionEntity> filterWithParameters(Map<String, String> params) {
        return new BitacoraMedicionSpecification().getSpecificationByFilters(params);
    }
}
