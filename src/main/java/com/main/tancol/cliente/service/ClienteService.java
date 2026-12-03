package com.main.tancol.cliente.service;

import com.main.tancol.common.documentos.ConstanciaFiscalDTO;
import com.main.tancol.cliente.dto.request.ClienteRequestDTO;
import com.main.tancol.cliente.dto.response.ClienteNombreHistorialResponseDTO;
import com.main.tancol.cliente.dto.response.ClienteResponseDTO;
import com.main.tancol.cliente.entities.ClienteEntity;
import com.main.tancol.cliente.entities.ClienteNombreHistorialEntity;
import com.main.tancol.cliente.entities.TipoClienteEntity;
import com.main.tancol.cliente.enums.OrigenRegistroCliente;
import com.main.tancol.cliente.enums.TipoNombreHistorial;
import com.main.tancol.notificacion.service.NotificacionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.main.tancol.cliente.repositories.ClienteNombreHistorialRepository;
import com.main.tancol.cliente.repositories.ClienteRepository;
import com.main.tancol.cliente.repositories.TiposClientesRepository;
import com.main.tancol.cliente.service.interfaces.IClienteService;
import com.main.tancol.cliente.util.ClientePageSpecification;
import com.main.tancol.cliente.util.ClienteSpecification;
import com.main.tancol.cliente.util.ClienteValueMapper;
import com.main.tancol.common.dto.PageResponse;
import com.main.tancol.common.exeptions.IDNotFound;
import com.main.tancol.common.exceptions.exeption.FilterNotFound;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.empleados.helpers.EmpleadoContext;
import com.main.tancol.logistica.entities.rutas.RutasEntity;
import com.main.tancol.logistica.repositories.RutasRepository;
import com.main.tancol.proveedor.entity.InformacionFiscal;
import com.main.tancol.proveedor.enums.TipoPago;
import com.main.tancol.proveedor.util.InformacionFiscalValueMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class ClienteService implements IClienteService {

    private static final int MAX_HISTORIAL_NOMBRES = 2;
    private static final UUID TIPO_CLIENTE_EMPLEADO_ID =
            UUID.fromString("e4c70e69-2817-4c12-b0eb-01333c0da553");

    private final ClienteRepository repository;
    private final TiposClientesRepository tiposClientesRepository;
    private final RutasRepository rutasRepository;
    private final ClienteNombreHistorialRepository historialRepository;
    private final NotificacionService notificacionService;

    private static final Logger log = LoggerFactory.getLogger(ClienteService.class);

    @PersistenceContext
    private EntityManager entityManager;

    /** Lanza 409 si otro cliente activo ya usa ese nombre comercial. */
    private void validarNombreDisponible(String nombreComercial, UUID idActual) {
        if (!StringUtils.hasText(nombreComercial)) {
            return;
        }
        boolean existe = idActual == null
                ? repository.existeNombreComercial(nombreComercial)
                : repository.existeNombreComercialEnOtro(nombreComercial, idActual);
        if (existe) {
            throw new GenericExeption("Ya existe un cliente con el nombre comercial \"" + nombreComercial.trim() + "\".");
        }
    }

    public Integer getNextIdExterno() {
        return ((Number) entityManager
                .createNativeQuery("SELECT nextval('cliente_id_externo_seq')")
                .getSingleResult()).intValue();
    }

    public ClienteService(ClienteRepository repository,
                          TiposClientesRepository tiposClientesRepository,
                          RutasRepository rutasRepository,
                          ClienteNombreHistorialRepository historialRepository,
                          NotificacionService notificacionService) {
        this.repository = repository;
        this.tiposClientesRepository = tiposClientesRepository;
        this.rutasRepository = rutasRepository;
        this.historialRepository = historialRepository;
        this.notificacionService = notificacionService;
    }


    @Override
    public ClienteResponseDTO create(ClienteRequestDTO dto) {
        TipoPago tipoPago = null;

        try {
            tipoPago = TipoPago.valueOf(dto.getTipoPago().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IDNotFound("El tipo de pago esta escrito incorrectamente"); // o lanzar una excepción personalizada, o retornar un valor por defecto
        }

        if(tipoPago.equals(TipoPago.CREDITO) && dto.getDiasDeCredito() == null) {
            throw new IDNotFound("Es necesario que introduzca dias de crédito");
        }

        RutasEntity ruta = null;
        if(dto.getIdRuta() != null) {
            ruta = rutasRepository.findById(dto.getIdRuta()).orElseThrow(() -> new IDNotFound("El ruta no existe"));
        }

        TipoClienteEntity query = this.tiposClientesRepository.findById(dto.getIdTipoDeCliente())
                .orElseThrow(() -> new IDNotFound("No se encontró el tipo de cliente"));

        validarNombreDisponible(dto.getNombreComercial(), null);
        CreditoClienteCalculadora.validarLimite(dto.getLimiteCredito());
        ClienteEntity cliente = ClienteValueMapper.ClienteRequestToEntity(dto , query, tipoPago, ruta);
        cliente.setIdCliente(getNextIdExterno());

        ClienteEntity newCliente = repository.save(cliente);
        if (newCliente.getOrigenRegistro() == OrigenRegistroCliente.LIQUIDACION) {
            avisarClientePorCompletar(newCliente, ruta);
        }
        return ClienteValueMapper.ClienteEntityToResponse(newCliente);
    }

    /**
     * Buzón 20: avisa a quien edita Clientes que hay un cliente registrado desde la liquidación.
     * Si el aviso falla, el cliente ya quedó guardado: no se interrumpe la liquidación.
     */
    private void avisarClientePorCompletar(ClienteEntity cliente, RutasEntity ruta) {
        try {
            notificacionService.crearClientePorCompletar(
                    cliente.getId(),
                    cliente.getNombreComercial(),
                    nombreRuta(ruta),
                    nombreUsuario(EmpleadoContext.getEmpleadoActual()));
        } catch (RuntimeException ex) {
            log.warn("No se pudo crear el aviso CLIENTE_POR_COMPLETAR del cliente {}", cliente.getId(), ex);
        }
    }

    /** Número de la ruta (p. ej. RP-05); si no tiene, su nombre. */
    static String nombreRuta(RutasEntity ruta) {
        if (ruta == null) {
            return null;
        }
        if (StringUtils.hasText(ruta.getNumero())) {
            return ruta.getNumero().trim();
        }
        return StringUtils.hasText(ruta.getNombre()) ? ruta.getNombre().trim() : null;
    }

    /** Nombre y primer apellido de quien registró; si no hay, su usuario. */
    static String nombreUsuario(EmpleadosEntity empleado) {
        if (empleado == null) {
            return null;
        }
        String nombre = Stream.of(empleado.getNombre(), empleado.getPrimerApellido())
                .filter(StringUtils::hasText)
                .map(String::trim)
                .collect(Collectors.joining(" "));
        if (StringUtils.hasText(nombre)) {
            return nombre;
        }
        return StringUtils.hasText(empleado.getNombreUsuario()) ? empleado.getNombreUsuario().trim() : null;
    }

    @Override
    public void crearDesdeEmpleado(EmpleadosEntity empleado) {
        // Si ya hay un cliente con el nombre del empleado no se crea otro (evita duplicados).
        if (repository.existeNombreComercial(nombreComercialDesdeEmpleado(empleado))) {
            return;
        }
        TipoClienteEntity tipoEmpleado = tiposClientesRepository
                .findById(TIPO_CLIENTE_EMPLEADO_ID)
                .orElseThrow(() -> new IDNotFound("No se encontró el tipo de cliente Empleado"));

        ClienteEntity cliente = ClienteEntity.builder()
                .nombreComercial(nombreComercialDesdeEmpleado(empleado))
                .tipoDeCliente(tipoEmpleado)
                .tipoPago(TipoPago.CONTADO)
                .fechaAlta(LocalDateTime.now())
                .correo(empleado.getCorreo())
                .telefono(empleado.getTelefono())
                .esEmpleado(true)
                .origenRegistro(OrigenRegistroCliente.CATALOGO)
                .build();
        cliente.setIdCliente(getNextIdExterno());
        repository.save(cliente);
    }

    private String nombreComercialDesdeEmpleado(EmpleadosEntity empleado) {
        String nombreCompleto = Stream.of(empleado.getNombre(), empleado.getPrimerApellido(), empleado.getSegundoApellido())
                .filter(StringUtils::hasText)
                .map(String::trim)
                .collect(Collectors.joining(" "));
        if (StringUtils.hasText(nombreCompleto)) {
            return nombreCompleto;
        }
        if (StringUtils.hasText(empleado.getNombreUsuario())) {
            return empleado.getNombreUsuario().trim();
        }
        return "Empleado";
    }

    @Override
    public ClienteResponseDTO getById(UUID id) {
        ClienteEntity query = repository.findById(id).orElseThrow(() -> new RuntimeException("Cliente no encontrado"));
        Map<UUID, Map<TipoNombreHistorial, List<String>>> historiales =
                cargarUltimosHistoriales(List.of(query.getId()));
        return mapearConHistorial(query, historiales);
    }

    @Override
    public ClienteResponseDTO update(UUID id, ClienteRequestDTO dto) {
        ClienteEntity query = repository.findById(id).orElseThrow(() -> new RuntimeException("Cliente no encontrado"));
        TipoClienteEntity query2 = tiposClientesRepository.findById(dto.getIdTipoDeCliente()).orElseThrow(() -> new RuntimeException("Cliente no encontrado"));
        validarNombreDisponible(dto.getNombreComercial(), id);
        TipoPago tipoPago = null;
        try {
            tipoPago = TipoPago.valueOf(dto.getTipoPago().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IDNotFound("El tipo de pago esta escrito incorrectamente"); // o lanzar una excepción personalizada, o retornar un valor por defecto
        }

        if(tipoPago.equals(TipoPago.CREDITO) && dto.getDiasDeCredito() == null) {
            throw new IDNotFound("Es necesario que introduzca dias de crédito");
        }

        String nuevaRazonSocial = dto.getInformacionFiscal() != null
                ? dto.getInformacionFiscal().getRazonSocial()
                : null;
        String razonSocialActual = Optional.ofNullable(query.getInformacionFiscal())
                .map(InformacionFiscal::getRazonSocial)
                .orElse(null);

        registrarCambioHistorial(query, TipoNombreHistorial.NOMBRE_COMERCIAL, query.getNombreComercial(), dto.getNombreComercial());
        registrarCambioHistorial(query, TipoNombreHistorial.RAZON_SOCIAL, razonSocialActual, nuevaRazonSocial);

        query.setNombreComercial(dto.getNombreComercial());
        query.setTipoPago(tipoPago);
        query.setDiasDeCredito(dto.getDiasDeCredito());
        query.setCorreo(dto.getCorreo());
        query.setFechaAlta(dto.getFechaAlta());
        query.setTelefono(dto.getTelefono());
        query.setDiasDeCredito(dto.getDiasDeCredito());
        query.setTipoDeCliente(query2);
        query.setInformacionFiscal(InformacionFiscalValueMapper.InformacionFiscalRequestToEntity(dto.getInformacionFiscal()));
        query.setComentario(dto.getComentario());
        query.setConstanciaFiscal(ConstanciaFiscalDTO.aEntidad(dto.getConstanciaFiscal()));
        // Buzón 20: el origen no cambia; la marca solo se toca si viene (el front manda false al completar).
        if (dto.getRegistroIncompleto() != null) {
            query.setRegistroIncompleto(dto.getRegistroIncompleto());
        }
        CreditoClienteCalculadora.validarLimite(dto.getLimiteCredito());
        query.setLimiteCredito(dto.getLimiteCredito());
        ClienteEntity guardado = repository.save(query);
        Map<UUID, Map<TipoNombreHistorial, List<String>>> historiales =
                cargarUltimosHistoriales(List.of(guardado.getId()));
        return mapearConHistorial(guardado, historiales);
    }

    @Override
    public List<ClienteNombreHistorialResponseDTO> getHistorialNombreComercial(UUID id) {
        return getHistorial(id, TipoNombreHistorial.NOMBRE_COMERCIAL);
    }

    @Override
    public List<ClienteNombreHistorialResponseDTO> getHistorialRazonSocial(UUID id) {
        return getHistorial(id, TipoNombreHistorial.RAZON_SOCIAL);
    }

    private List<ClienteNombreHistorialResponseDTO> getHistorial(UUID id, TipoNombreHistorial tipo) {
        if (!repository.existsById(id)) {
            throw new IDNotFound("Cliente no encontrado");
        }
        return historialRepository.findByClienteIdAndTipoOrderByFechaDesc(id, tipo).stream()
                .map(h -> ClienteNombreHistorialResponseDTO.builder()
                        .valor(h.getValor())
                        .usuario(h.getUsuario())
                        .fecha(h.getFecha())
                        .build())
                .toList();
    }

    /** Package-private: también lo usa ClienteImportacionService. */
    void registrarCambioHistorial(ClienteEntity cliente,
                                  TipoNombreHistorial tipo,
                                  String valorActual,
                                  String valorNuevo) {
        if (!huboCambio(valorActual, valorNuevo) || !StringUtils.hasText(valorActual)) {
            return;
        }

        Optional<ClienteNombreHistorialEntity> ultimo =
                historialRepository.findFirstByClienteIdAndTipoOrderByFechaDesc(cliente.getId(), tipo);
        if (ultimo.isPresent() && Objects.equals(ultimo.get().getValor(), valorActual)) {
            return;
        }

        EmpleadosEntity empleado = EmpleadoContext.getEmpleadoActual();
        if (ObjectUtils.isEmpty(empleado)) {
            throw new IllegalArgumentException("No se encontró el usuario autenticado");
        }

        historialRepository.save(ClienteNombreHistorialEntity.builder()
                .cliente(cliente)
                .tipo(tipo)
                .valor(valorActual)
                .usuario(empleado.getNombreUsuario())
                .fecha(LocalDateTime.now())
                .build());

        limitarHistorial(cliente.getId(), tipo);
    }

    private void limitarHistorial(UUID clienteId, TipoNombreHistorial tipo) {
        List<ClienteNombreHistorialEntity> historial =
                historialRepository.findByClienteIdAndTipoOrderByFechaDesc(clienteId, tipo);
        if (historial.size() <= MAX_HISTORIAL_NOMBRES) {
            return;
        }
        historialRepository.deleteAll(historial.subList(MAX_HISTORIAL_NOMBRES, historial.size()));
    }

    private boolean huboCambio(String valorActual, String valorNuevo) {
        return !Objects.equals(valorActual, valorNuevo);
    }

    @Override
    public ClienteResponseDTO delete(UUID id) {
        ClienteEntity query = repository.findById(id).orElseThrow(() -> new RuntimeException("Cliente no encontrado"));
        query.setDeleted(true);
        repository.save(query);
        return ClienteValueMapper.ClienteEntityToResponse(repository.save(query));
    }

    @Override
    public List<ClienteResponseDTO> getAll(Map<String, String> params) {
        Sort sort = Sort.unsorted();
        sort = Sort.by(Sort.Direction.ASC, "idCliente");
        List<ClienteEntity> list = repository.findAll(filterWithParameters(params),sort);
        if (list.isEmpty()) {
            return List.of();
        }
        Map<UUID, Map<TipoNombreHistorial, List<String>>> historiales =
                cargarUltimosHistoriales(list.stream().map(ClienteEntity::getId).toList());
        return list.stream().map(cliente -> mapearConHistorial(cliente, historiales)).toList();
    }

    private static final Set<String> PAGE_KEYS = Set.of("page", "pageSize", "search");
    private static final Set<String> FILTER_KEYS = Set.of(
            "noCliente", "nombreComercial", "razonSocial", "idTipoDeCliente", "telefono", "fechaAlta", "createdAt", "updatedAt",
            "registroIncompleto"
    );
    /** Buzón 20: la vista «Por completar» manda {@code registroIncompleto=true} sin el prefijo filter_. */
    private static final String PARAM_REGISTRO_INCOMPLETO = "registroIncompleto";
    private static final Map<String, String> SORT_PATHS = Map.of(
            "noCliente", "idCliente",
            "nombreComercial", "nombreComercial",
            "razonSocial", "informacionFiscal.razonSocial",
            "nombreTipoCliente", "tipoDeCliente.nombre",
            "idTipoDeCliente", "tipoDeCliente.nombre",
            "telefono", "telefono",
            "fechaAlta", "fechaAlta",
            "createdAt", "createdAt",
            "updatedAt", "updatedAt"
    );

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public PageResponse<ClienteResponseDTO> getPage(Map<String, String> params) {
        Map<String, String> safeParams = params == null ? Map.of() : params;
        int page = positiveInt(safeParams.get("page"), 1);
        int pageSize = Math.min(100, positiveInt(safeParams.get("pageSize"), 50));
        String search = blankToNull(safeParams.get("search"));
        Map<String, String> filters = new LinkedHashMap<>();
        String sortKey = null;
        String sortDirection = null;
        for (Map.Entry<String, String> entry : safeParams.entrySet()) {
            String key = entry.getKey();
            if (PAGE_KEYS.contains(key)) {
                continue;
            }
            if (PARAM_REGISTRO_INCOMPLETO.equals(key)) {
                filters.put(PARAM_REGISTRO_INCOMPLETO, entry.getValue());
                continue;
            }
            if (key.startsWith("filter_")) {
                String name = key.substring("filter_".length());
                if (!FILTER_KEYS.contains(name)) {
                    throw new FilterNotFound("Invalid filter: " + key);
                }
                filters.put(name, entry.getValue());
                continue;
            }
            if (key.startsWith("sort_")) {
                String name = key.substring("sort_".length());
                if (!SORT_PATHS.containsKey(name)) {
                    throw new FilterNotFound("Invalid filter: " + key);
                }
                if (sortKey == null) {
                    sortKey = name;
                    sortDirection = entry.getValue();
                }
                continue;
            }
            throw new FilterNotFound("Invalid filter: " + key);
        }
        Page<ClienteEntity> result = repository.findAll(
                new ClientePageSpecification(search, filters),
                PageRequest.of(page - 1, pageSize, pageSort(sortKey, sortDirection))
        );
        List<ClienteEntity> content = result.getContent();
        Map<UUID, Map<TipoNombreHistorial, List<String>>> historiales = cargarUltimosHistoriales(
                content.stream().map(ClienteEntity::getId).toList()
        );
        List<ClienteResponseDTO> items = content.stream()
                .map(cliente -> mapearConHistorial(cliente, historiales))
                .toList();
        return new PageResponse<>(items, result.getTotalElements(), page, pageSize);
    }

    private ClienteResponseDTO mapearConHistorial(ClienteEntity cliente,
                                                  Map<UUID, Map<TipoNombreHistorial, List<String>>> historiales) {
        Map<TipoNombreHistorial, List<String>> porTipo =
                historiales.getOrDefault(cliente.getId(), Collections.emptyMap());
        return ClienteValueMapper.ClienteEntityToResponse(
                cliente,
                porTipo.getOrDefault(TipoNombreHistorial.NOMBRE_COMERCIAL, Collections.emptyList()),
                porTipo.getOrDefault(TipoNombreHistorial.RAZON_SOCIAL, Collections.emptyList())
        );
    }

    private Map<UUID, Map<TipoNombreHistorial, List<String>>> cargarUltimosHistoriales(List<UUID> clienteIds) {
        if (clienteIds == null || clienteIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<ClienteNombreHistorialEntity> registros =
                historialRepository.findByClienteIdInOrderByFechaDesc(clienteIds);

        Map<UUID, Map<TipoNombreHistorial, List<String>>> resultado = new HashMap<>();
        for (ClienteNombreHistorialEntity registro : registros) {
            UUID clienteId = registro.getCliente().getId();
            Map<TipoNombreHistorial, List<String>> porTipo =
                    resultado.computeIfAbsent(clienteId, id -> new EnumMap<>(TipoNombreHistorial.class));
            List<String> valores = porTipo.computeIfAbsent(registro.getTipo(), t -> new ArrayList<>());
            if (valores.size() < MAX_HISTORIAL_NOMBRES) {
                valores.add(registro.getValor());
            }
        }
        return resultado;
    }

    public Specification<ClienteEntity> filterWithParameters(Map<String, String> params) {
        return new ClienteSpecification().getSpecificationByFilters(params);
    }

    private static Sort pageSort(String sortKey, String sortDirection) {
        Sort tieBreak = Sort.by(Sort.Direction.ASC, "id");
        if (sortKey == null) {
            return Sort.by(Sort.Direction.ASC, "idCliente").and(tieBreak);
        }
        String direction = sortDirection == null ? "" : sortDirection.trim();
        if (!direction.equals("ASC") && !direction.equals("DESC")) {
            throw new FilterNotFound("Invalid filter: sort_" + sortKey);
        }
        return Sort.by(Sort.Direction.valueOf(direction), SORT_PATHS.get(sortKey)).and(tieBreak);
    }

    private static int positiveInt(String raw, int fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Math.max(1, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException ex) {
            throw new FilterNotFound("Invalid filter: " + raw);
        }
    }

    private static String blankToNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim();
    }
}
