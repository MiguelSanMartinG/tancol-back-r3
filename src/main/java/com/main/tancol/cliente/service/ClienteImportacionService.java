package com.main.tancol.cliente.service;

import com.main.tancol.cliente.dto.request.ClienteRequestDTO;
import com.main.tancol.cliente.entities.ClienteEntity;
import com.main.tancol.cliente.entities.TipoClienteEntity;
import com.main.tancol.cliente.enums.OrigenRegistroCliente;
import com.main.tancol.cliente.enums.TipoNombreHistorial;
import com.main.tancol.cliente.repositories.ClienteRepository;
import com.main.tancol.cliente.repositories.TiposClientesRepository;
import com.main.tancol.cliente.util.ClienteValueMapper;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ExistenteDTO;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLimites;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import com.main.tancol.logistica.entities.rutas.RutasEntity;
import com.main.tancol.logistica.repositories.RutasRepository;
import com.main.tancol.proveedor.dto.request.InformacionFiscalRequestDTO;
import com.main.tancol.proveedor.entity.InformacionFiscal;
import com.main.tancol.proveedor.enums.TipoPago;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.PersistenceException;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

/** Importación masiva de clientes: consulta de existentes y alta/actualización por lote. */
@Service
public class ClienteImportacionService {

    static final String MSG_YA_EXISTE = "Ya existe un cliente con ese nombre comercial.";
    private static final int TAMANO_BLOQUE_CONSULTA = 1000;

    private final ClienteRepository repository;
    private final TiposClientesRepository tiposClientesRepository;
    private final RutasRepository rutasRepository;
    private final ClienteService clienteService;

    @PersistenceContext
    private EntityManager entityManager;

    public ClienteImportacionService(ClienteRepository repository,
                                     TiposClientesRepository tiposClientesRepository,
                                     RutasRepository rutasRepository,
                                     ClienteService clienteService) {
        this.repository = repository;
        this.tiposClientesRepository = tiposClientesRepository;
        this.rutasRepository = rutasRepository;
        this.clienteService = clienteService;
    }

    /** Devuelve los clientes activos cuyo nombre comercial coincide (sin mayúsculas ni espacios extremos). */
    @Transactional(readOnly = true)
    public List<ExistenteDTO> existentes(List<String> nombres) {
        if (nombres == null || nombres.isEmpty()) {
            return List.of();
        }
        List<String> normalizados = nombres.stream()
                .map(ClienteImportacionService::normalizar)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (normalizados.size() > ImportacionLimites.MAX_VALORES_EXISTENTES) {
            throw new GenericExeption("Máximo " + ImportacionLimites.MAX_VALORES_EXISTENTES + " nombres por consulta.");
        }
        List<ExistenteDTO> resultado = new ArrayList<>();
        for (List<String> bloque : bloques(normalizados)) {
            for (ClienteEntity c : repository.findActivosPorNombres(bloque)) {
                resultado.add(new ExistenteDTO(c.getNombreComercial(), c.getId()));
            }
        }
        return resultado;
    }

    /** Crea (o actualiza, si se pide) los clientes del lote. Devuelve un resultado por fila, en el mismo orden. */
    @Transactional
    public List<ImportacionResultadoDTO> importar(ImportacionLoteDTO<ClienteRequestDTO> lote) {
        if (lote == null || lote.filas() == null || lote.filas().isEmpty()) {
            return List.of();
        }
        List<ImportacionFilaDTO<ClienteRequestDTO>> filas = lote.filas();
        if (filas.size() > ImportacionLimites.MAX_FILAS_POR_LOTE) {
            throw new GenericExeption("Máximo " + ImportacionLimites.MAX_FILAS_POR_LOTE + " filas por lote.");
        }

        // Precarga en pocas consultas.
        Map<UUID, TipoClienteEntity> tipos = cargarPorId(
                idsDe(filas, ClienteRequestDTO::getIdTipoDeCliente),
                tiposClientesRepository::findAllById, TipoClienteEntity::getId);
        Map<UUID, RutasEntity> rutas = cargarPorId(
                idsDe(filas, ClienteRequestDTO::getIdRuta),
                rutasRepository::findAllById, RutasEntity::getId);
        Map<String, ClienteEntity> existentes = cargarExistentes(filas);

        ImportacionResultadoDTO[] resultados = new ImportacionResultadoDTO[filas.size()];
        Map<String, Integer> primeraFilaPorNombre = new HashMap<>();
        List<Pendiente> nuevos = new ArrayList<>();
        List<Pendiente> actualizados = new ArrayList<>();

        for (int i = 0; i < filas.size(); i++) {
            ImportacionFilaDTO<ClienteRequestDTO> f = filas.get(i);
            Integer numFila = f == null ? null : f.fila();
            ClienteRequestDTO dto = f == null ? null : f.datos();
            try {
                Contexto ctx = new Contexto(i, numFila, lote.actualizarExistentes(), tipos, rutas, existentes,
                        primeraFilaPorNombre, nuevos, actualizados);
                resultados[i] = procesarFila(dto, ctx);
            } catch (FilaInvalida | IllegalArgumentException e) {
                resultados[i] = error(numFila, e.getMessage());
            }
        }

        if (!nuevos.isEmpty()) {
            List<Integer> ids = siguientesIdsExternos(nuevos.size());
            for (int k = 0; k < nuevos.size(); k++) {
                nuevos.get(k).cliente().setIdCliente(ids.get(k));
            }
        }

        List<Pendiente> porGuardar = new ArrayList<>(nuevos);
        porGuardar.addAll(actualizados);
        if (!porGuardar.isEmpty()) {
            guardar(porGuardar, resultados);
        }
        return Arrays.asList(resultados);
    }

    /** Valida una fila. Devuelve su resultado, o null si quedó pendiente de guardar. */
    private ImportacionResultadoDTO procesarFila(ClienteRequestDTO dto, Contexto ctx) {
        if (dto == null) {
            throw new FilaInvalida("Fila sin datos.");
        }
        String nombre = normalizar(dto.getNombreComercial());
        if (nombre == null) {
            throw new FilaInvalida("El nombre comercial es obligatorio.");
        }
        int filaVisible = ctx.fila() != null ? ctx.fila() : ctx.indice() + 1;
        Integer filaPrevia = ctx.primeraFilaPorNombre().putIfAbsent(nombre, filaVisible);
        if (filaPrevia != null) {
            throw new FilaInvalida("Repetido en el archivo: mismo nombre comercial que la fila " + filaPrevia + ".");
        }

        TipoPago tipoPago = null;
        if (StringUtils.hasText(dto.getTipoPago())) {
            try {
                tipoPago = TipoPago.valueOf(dto.getTipoPago().trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new FilaInvalida("El tipo de pago \"" + dto.getTipoPago().trim() + "\" no es válido.");
            }
            if (tipoPago == TipoPago.CREDITO && dto.getDiasDeCredito() == null) {
                throw new FilaInvalida("Para pago a crédito se requieren los días de crédito.");
            }
        }

        TipoClienteEntity tipo = null;
        if (dto.getIdTipoDeCliente() != null) {
            tipo = ctx.tipos().get(dto.getIdTipoDeCliente());
            if (tipo == null) {
                throw new FilaInvalida("No existe el tipo de cliente indicado.");
            }
        }
        RutasEntity ruta = null;
        if (dto.getIdRuta() != null) {
            ruta = ctx.rutas().get(dto.getIdRuta());
            if (ruta == null) {
                throw new FilaInvalida("No existe la ruta indicada.");
            }
        }

        ClienteEntity existente = ctx.existentes().get(nombre);
        if (existente != null) {
            if (!ctx.actualizarExistentes()) {
                return new ImportacionResultadoDTO(ctx.fila(), EstadoImportacion.OMITIDO, MSG_YA_EXISTE, existente.getId());
            }
            actualizar(existente, dto, tipoPago, tipo, ruta);
            ctx.actualizados().add(new Pendiente(ctx.indice(), ctx.fila(), existente, EstadoImportacion.ACTUALIZADO));
            return null;
        }

        // Alta: mismos obligatorios que en create.
        if (tipo == null) {
            throw new FilaInvalida("El tipo de cliente es obligatorio para dar de alta.");
        }
        if (tipoPago == null) {
            throw new FilaInvalida("El tipo de pago es obligatorio para dar de alta.");
        }
        if (dto.getFechaAlta() == null) {
            throw new FilaInvalida("La fecha de alta es obligatoria para dar de alta.");
        }
        ClienteEntity nuevo = ClienteValueMapper.ClienteRequestToEntity(dto, tipo, tipoPago, ruta);
        // Buzón 20: lo que entra por el asistente queda marcado como importado (sin aviso).
        nuevo.setOrigenRegistro(OrigenRegistroCliente.IMPORTACION);
        nuevo.setRegistroIncompleto(Boolean.TRUE.equals(dto.getRegistroIncompleto()));
        ctx.nuevos().add(new Pendiente(ctx.indice(), ctx.fila(), nuevo, EstadoImportacion.CREADO));
        return null;
    }

    /** Mezcla: solo cambia los campos que vienen con valor. No toca nombre comercial ni constancia fiscal. */
    private void actualizar(ClienteEntity cliente, ClienteRequestDTO dto, TipoPago tipoPago,
                            TipoClienteEntity tipo, RutasEntity ruta) {
        InformacionFiscalRequestDTO fiscal = dto.getInformacionFiscal();
        // El historial va primero: si falla, el cliente queda sin cambios.
        if (fiscal != null && StringUtils.hasText(fiscal.getRazonSocial())) {
            String razonActual = cliente.getInformacionFiscal() == null
                    ? null
                    : cliente.getInformacionFiscal().getRazonSocial();
            clienteService.registrarCambioHistorial(
                    cliente, TipoNombreHistorial.RAZON_SOCIAL, razonActual, fiscal.getRazonSocial());
        }

        if (tipoPago != null) {
            cliente.setTipoPago(tipoPago);
        }
        if (dto.getDiasDeCredito() != null) {
            cliente.setDiasDeCredito(dto.getDiasDeCredito());
        }
        copiarTexto(dto.getCorreo(), cliente::setCorreo);
        copiarTexto(dto.getTelefono(), cliente::setTelefono);
        copiarTexto(dto.getComentario(), cliente::setComentario);
        if (dto.getFechaAlta() != null) {
            cliente.setFechaAlta(dto.getFechaAlta());
        }
        if (tipo != null) {
            cliente.setTipoDeCliente(tipo);
        }
        if (ruta != null) {
            cliente.setRutaAsociada(ruta);
        }
        if (fiscal != null) {
            mezclarInformacionFiscal(cliente, fiscal);
        }
    }

    private static void mezclarInformacionFiscal(ClienteEntity cliente, InformacionFiscalRequestDTO dto) {
        InformacionFiscal actual = cliente.getInformacionFiscal();
        InformacionFiscal destino = actual != null ? actual : new InformacionFiscal();
        boolean cambio = false;
        if (dto.getTipoContribuyente() != null) {
            destino.setTipoContribuyenteFiscal(dto.getTipoContribuyente());
            cambio = true;
        }
        cambio |= copiarTexto(dto.getRazonSocial(), destino::setRazonSocial);
        cambio |= copiarTexto(dto.getRfc(), destino::setRfc);
        cambio |= copiarTexto(dto.getCodigoPostal(), destino::setCodigoPostal);
        cambio |= copiarTexto(dto.getTipoVialidad(), destino::setTipoVialidad);
        cambio |= copiarTexto(dto.getNombreVialidad(), destino::setNombreVialidad);
        cambio |= copiarTexto(dto.getNumeroExterior(), destino::setNumeroExterior);
        cambio |= copiarTexto(dto.getNumeroInterior(), destino::setNumeroInterior);
        cambio |= copiarTexto(dto.getColonia(), destino::setColonia);
        cambio |= copiarTexto(dto.getLocalidad(), destino::setLocalidad);
        cambio |= copiarTexto(dto.getMunicipio(), destino::setMunicipio);
        cambio |= copiarTexto(dto.getEntidadFederativa(), destino::setEntidadFederativa);
        cambio |= copiarTexto(dto.getCalle1(), destino::setCalle1);
        cambio |= copiarTexto(dto.getCalle2(), destino::setCalle2);
        if (actual == null && cambio) {
            cliente.setInformacionFiscal(destino);
        }
    }

    /** Guarda nuevos y actualizados juntos; si la BD falla, esas filas quedan en ERROR y se revierte el lote. */
    private void guardar(List<Pendiente> porGuardar, ImportacionResultadoDTO[] resultados) {
        try {
            repository.saveAll(porGuardar.stream().map(Pendiente::cliente).toList());
            sincronizar();
            for (Pendiente p : porGuardar) {
                resultados[p.indice()] = new ImportacionResultadoDTO(p.fila(), p.estado(), null, p.cliente().getId());
            }
        } catch (DataAccessException | PersistenceException e) {
            marcarRollback();
            String motivo = "No se pudo guardar: " + NestedExceptionUtils.getMostSpecificCause(e).getMessage();
            for (Pendiente p : porGuardar) {
                UUID id = p.estado() == EstadoImportacion.ACTUALIZADO ? p.cliente().getId() : null;
                resultados[p.indice()] = new ImportacionResultadoDTO(p.fila(), EstadoImportacion.ERROR, motivo, id);
            }
        }
    }

    /** Pide todos los id externos en una sola consulta. Protegido para poder sustituirlo en pruebas. */
    protected List<Integer> siguientesIdsExternos(int cantidad) {
        List<?> valores = entityManager
                .createNativeQuery("SELECT nextval('cliente_id_externo_seq') FROM generate_series(1, :n)")
                .setParameter("n", cantidad)
                .getResultList();
        return valores.stream()
                .map(v -> ((Number) v).intValue())
                .sorted()
                .toList();
    }

    /** Manda los cambios a la BD para que los errores salgan aquí y no al hacer commit. */
    protected void sincronizar() {
        entityManager.flush();
    }

    /** Revierte la transacción sin que el commit lance UnexpectedRollbackException. */
    protected void marcarRollback() {
        try {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        } catch (NoTransactionException ignorada) {
            // Sin transacción (p. ej. en pruebas): nada que revertir.
        }
    }

    private Map<String, ClienteEntity> cargarExistentes(List<ImportacionFilaDTO<ClienteRequestDTO>> filas) {
        List<String> nombres = filas.stream()
                .filter(Objects::nonNull)
                .map(ImportacionFilaDTO::datos)
                .filter(Objects::nonNull)
                .map(d -> normalizar(d.getNombreComercial()))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<String, ClienteEntity> mapa = new HashMap<>();
        for (List<String> bloque : bloques(nombres)) {
            for (ClienteEntity c : repository.findActivosPorNombres(bloque)) {
                String clave = normalizar(c.getNombreComercial());
                if (clave != null) {
                    mapa.putIfAbsent(clave, c);
                }
            }
        }
        return mapa;
    }

    private static Set<UUID> idsDe(List<ImportacionFilaDTO<ClienteRequestDTO>> filas,
                                   Function<ClienteRequestDTO, UUID> campo) {
        Set<UUID> ids = new LinkedHashSet<>();
        for (ImportacionFilaDTO<ClienteRequestDTO> f : filas) {
            if (f != null && f.datos() != null && campo.apply(f.datos()) != null) {
                ids.add(campo.apply(f.datos()));
            }
        }
        return ids;
    }

    private static <E> Map<UUID, E> cargarPorId(Set<UUID> ids,
                                                Function<Set<UUID>, Iterable<E>> buscar,
                                                Function<E, UUID> idDe) {
        Map<UUID, E> mapa = new HashMap<>();
        if (ids.isEmpty()) {
            return mapa;
        }
        for (E e : buscar.apply(ids)) {
            mapa.put(idDe.apply(e), e);
        }
        return mapa;
    }

    private static List<List<String>> bloques(List<String> valores) {
        List<List<String>> bloques = new ArrayList<>();
        for (int i = 0; i < valores.size(); i += TAMANO_BLOQUE_CONSULTA) {
            bloques.add(valores.subList(i, Math.min(i + TAMANO_BLOQUE_CONSULTA, valores.size())));
        }
        return bloques;
    }

    private static boolean copiarTexto(String valor, Consumer<String> setter) {
        if (!StringUtils.hasText(valor)) {
            return false;
        }
        setter.accept(valor);
        return true;
    }

    static String normalizar(String valor) {
        if (!StringUtils.hasText(valor)) {
            return null;
        }
        return valor.trim().toLowerCase(Locale.ROOT);
    }

    private static ImportacionResultadoDTO error(Integer fila, String motivo) {
        return new ImportacionResultadoDTO(fila, EstadoImportacion.ERROR, motivo, null);
    }

    /** Fila que no pasa validación; nunca sale de este servicio. */
    private static final class FilaInvalida extends RuntimeException {
        FilaInvalida(String mensaje) {
            super(mensaje);
        }
    }

    private record Pendiente(int indice, Integer fila, ClienteEntity cliente, EstadoImportacion estado) {}

    private record Contexto(int indice,
                            Integer fila,
                            boolean actualizarExistentes,
                            Map<UUID, TipoClienteEntity> tipos,
                            Map<UUID, RutasEntity> rutas,
                            Map<String, ClienteEntity> existentes,
                            Map<String, Integer> primeraFilaPorNombre,
                            List<Pendiente> nuevos,
                            List<Pendiente> actualizados) {}
}
