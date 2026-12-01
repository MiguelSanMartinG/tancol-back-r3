package com.main.tancol.producto.service.insumo;

import com.main.tancol.almacen.entities.UnidadesMedidaEntity;
import com.main.tancol.almacen.repositories.UnidadesMedidaRepository;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ExistenteDTO;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLimites;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import com.main.tancol.notificacion.service.NotificacionService;
import com.main.tancol.producto.dto.request.insumo.ProductoRequestDTO;
import com.main.tancol.producto.entities.insumos.CategoriaProductoEntity;
import com.main.tancol.producto.entities.insumos.ProductoBasicoEntity;
import com.main.tancol.producto.repositories.CategoriaProductoRepository;
import com.main.tancol.producto.repositories.ProductoRepository;
import com.main.tancol.producto.util.insumos.ProductoValueMapper;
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

import java.math.BigDecimal;
import java.time.LocalDate;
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

/** Importación masiva de insumos: consulta de existentes y alta/actualización por lote. */
@Service
public class ProductoImportacionService {

    static final String MSG_YA_EXISTE = "Ya existe un insumo con ese nombre.";
    static final String MSG_ELIMINADO = "Ya existe un insumo eliminado con ese nombre; no se puede volver a dar de alta.";
    private static final int TAMANO_BLOQUE_CONSULTA = 1000;

    private final ProductoRepository repository;
    private final CategoriaProductoRepository categoriaRepository;
    private final UnidadesMedidaRepository unidadesMedidaRepository;
    private final NotificacionService notificacionService;

    @PersistenceContext
    private EntityManager entityManager;

    public ProductoImportacionService(ProductoRepository repository,
                                      CategoriaProductoRepository categoriaRepository,
                                      UnidadesMedidaRepository unidadesMedidaRepository,
                                      NotificacionService notificacionService) {
        this.repository = repository;
        this.categoriaRepository = categoriaRepository;
        this.unidadesMedidaRepository = unidadesMedidaRepository;
        this.notificacionService = notificacionService;
    }

    /** Devuelve los insumos no borrados cuyo nombre coincide (sin mayúsculas ni espacios extremos). */
    @Transactional(readOnly = true)
    public List<ExistenteDTO> existentes(List<String> nombres) {
        if (nombres == null || nombres.isEmpty()) {
            return List.of();
        }
        List<String> normalizados = nombres.stream()
                .map(ProductoImportacionService::normalizar)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (normalizados.size() > ImportacionLimites.MAX_VALORES_EXISTENTES) {
            throw new GenericExeption("Máximo " + ImportacionLimites.MAX_VALORES_EXISTENTES + " nombres por consulta.");
        }
        List<ExistenteDTO> resultado = new ArrayList<>();
        for (List<String> bloque : bloques(normalizados)) {
            for (ProductoBasicoEntity p : repository.findPorNombresNormalizados(bloque)) {
                if (!p.isDeleted()) {
                    resultado.add(new ExistenteDTO(p.getNombre(), p.getId()));
                }
            }
        }
        return resultado;
    }

    /** Crea (o actualiza, si se pide) los insumos del lote. Devuelve un resultado por fila, en el mismo orden. */
    @Transactional
    public List<ImportacionResultadoDTO> importar(ImportacionLoteDTO<ProductoRequestDTO> lote) {
        if (lote == null || lote.filas() == null || lote.filas().isEmpty()) {
            return List.of();
        }
        List<ImportacionFilaDTO<ProductoRequestDTO>> filas = lote.filas();
        if (filas.size() > ImportacionLimites.MAX_FILAS_POR_LOTE) {
            throw new GenericExeption("Máximo " + ImportacionLimites.MAX_FILAS_POR_LOTE + " filas por lote.");
        }

        // Precarga en pocas consultas.
        Map<UUID, CategoriaProductoEntity> categorias = cargarPorId(
                idsDe(filas, ProductoRequestDTO::getCategoriaProductoId),
                categoriaRepository::findAllById, CategoriaProductoEntity::getId);
        Map<UUID, UnidadesMedidaEntity> unidades = cargarPorId(
                idsDe(filas, ProductoRequestDTO::getUnidadMedidaDefault),
                unidadesMedidaRepository::findAllById, UnidadesMedidaEntity::getIdUnidadesMedida);
        Map<String, ProductoBasicoEntity> existentes = cargarExistentes(filas);

        ImportacionResultadoDTO[] resultados = new ImportacionResultadoDTO[filas.size()];
        Map<String, Integer> primeraFilaPorNombre = new HashMap<>();
        List<Pendiente> porGuardar = new ArrayList<>();

        for (int i = 0; i < filas.size(); i++) {
            ImportacionFilaDTO<ProductoRequestDTO> f = filas.get(i);
            Integer numFila = f == null ? null : f.fila();
            ProductoRequestDTO dto = f == null ? null : f.datos();
            try {
                Contexto ctx = new Contexto(i, numFila, lote.actualizarExistentes(), categorias, unidades,
                        existentes, primeraFilaPorNombre, porGuardar);
                resultados[i] = procesarFila(dto, ctx);
            } catch (FilaInvalida | GenericExeption | IllegalArgumentException e) {
                resultados[i] = error(numFila, e.getMessage());
            }
        }

        if (!porGuardar.isEmpty()) {
            guardar(porGuardar, resultados);
        }
        return Arrays.asList(resultados);
    }

    /** Valida una fila. Devuelve su resultado, o null si quedó pendiente de guardar. */
    private ImportacionResultadoDTO procesarFila(ProductoRequestDTO dto, Contexto ctx) {
        if (dto == null) {
            throw new FilaInvalida("Fila sin datos.");
        }
        String nombre = normalizar(dto.getNombre());
        if (nombre == null) {
            throw new FilaInvalida("El nombre es obligatorio.");
        }
        int filaVisible = ctx.fila() != null ? ctx.fila() : ctx.indice() + 1;
        Integer filaPrevia = ctx.primeraFilaPorNombre().putIfAbsent(nombre, filaVisible);
        if (filaPrevia != null) {
            throw new FilaInvalida("Repetido en el archivo: mismo nombre que la fila " + filaPrevia + ".");
        }

        CategoriaProductoEntity categoria = null;
        if (dto.getCategoriaProductoId() != null) {
            categoria = ctx.categorias().get(dto.getCategoriaProductoId());
            if (categoria == null) {
                throw new FilaInvalida("No existe la categoría indicada.");
            }
        }
        UnidadesMedidaEntity unidad = null;
        if (dto.getUnidadMedidaDefault() != null) {
            unidad = ctx.unidades().get(dto.getUnidadMedidaDefault());
            if (unidad == null) {
                throw new FilaInvalida("No existe la unidad de medida indicada.");
            }
        }

        ProductoBasicoEntity existente = ctx.existentes().get(nombre);
        if (existente != null) {
            if (existente.isDeleted()) {
                throw new FilaInvalida(MSG_ELIMINADO);
            }
            if (!ctx.actualizarExistentes()) {
                return new ImportacionResultadoDTO(ctx.fila(), EstadoImportacion.OMITIDO, MSG_YA_EXISTE, existente.getId());
            }
            boolean desactivar = actualizar(existente, dto, categoria, unidad);
            ctx.porGuardar().add(new Pendiente(ctx.indice(), ctx.fila(), existente, EstadoImportacion.ACTUALIZADO, desactivar));
            return null;
        }

        // Alta: mismas validaciones que create.
        if (categoria == null) {
            throw new FilaInvalida("La categoría es obligatoria para dar de alta.");
        }
        ProductoService.validarStock(dto.getStockMinimo(), dto.getStockMaximo(), dto.getNotificarStockMinimo());
        ProductoService.validarVigencia(dto.getTieneVigencia(), dto.getFechaVigencia());
        ProductoBasicoEntity nuevo = ProductoValueMapper.ProductoRequestDTOToEntity(dto, categoria, unidad);
        nuevo.setNombre(dto.getNombre().trim());
        ctx.porGuardar().add(new Pendiente(ctx.indice(), ctx.fila(), nuevo, EstadoImportacion.CREADO, false));
        return null;
    }

    /**
     * Mezcla: solo cambia los campos que vienen con valor; no toca el nombre.
     * Valida el resultado antes de tocar la entidad. Devuelve si hay que apagar las alertas de stock.
     */
    private boolean actualizar(ProductoBasicoEntity producto, ProductoRequestDTO dto,
                               CategoriaProductoEntity categoria, UnidadesMedidaEntity unidad) {
        BigDecimal minimo = dto.getStockMinimo() != null ? dto.getStockMinimo() : producto.getStockMinimo();
        BigDecimal maximo = dto.getStockMaximo() != null ? dto.getStockMaximo() : producto.getStockMaximo();
        boolean notificar = dto.getNotificarStockMinimo() != null
                ? dto.getNotificarStockMinimo()
                : producto.isNotificarStockMinimo();
        boolean tieneVigencia = dto.getTieneVigencia() != null ? dto.getTieneVigencia() : producto.isTieneVigencia();
        LocalDate fechaVigencia = !tieneVigencia
                ? null
                : (dto.getFechaVigencia() != null ? dto.getFechaVigencia() : producto.getFechaVigencia());
        if (!tieneVigencia && dto.getFechaVigencia() != null) {
            throw new FilaInvalida("La fecha de vigencia solo aplica cuando el insumo tiene vigencia");
        }
        ProductoService.validarStock(minimo, maximo, notificar);
        ProductoService.validarVigencia(tieneVigencia, fechaVigencia);

        boolean desactivar = producto.isNotificarStockMinimo() && !notificar;
        copiarTexto(dto.getDescripcion(), producto::setDescripcion);
        copiarTexto(dto.getSku(), producto::setSku);
        copiarTexto(dto.getAlias(), producto::setAlias);
        copiarTexto(dto.getIdImagen(), producto::setIdImagen);
        copiarTexto(dto.getMarca(), producto::setMarca);
        copiarTexto(dto.getModelo(), producto::setModelo);
        if (categoria != null) {
            producto.setCategoriaProductoEntity(categoria);
        }
        if (unidad != null) {
            producto.setUnidadMedidaDefault(unidad);
        }
        producto.setStockMinimo(minimo);
        producto.setStockMaximo(maximo);
        producto.setNotificarStockMinimo(notificar);
        producto.setTieneVigencia(tieneVigencia);
        producto.setFechaVigencia(fechaVigencia);
        return desactivar;
    }

    /** Guarda nuevos y actualizados juntos; si la BD falla, esas filas quedan en ERROR y se revierte el lote. */
    private void guardar(List<Pendiente> porGuardar, ImportacionResultadoDTO[] resultados) {
        try {
            repository.saveAll(porGuardar.stream().map(Pendiente::producto).toList());
            // Igual que update: al apagar la alerta se descartan sus notificaciones pendientes.
            for (Pendiente p : porGuardar) {
                if (p.desactivarAlerta()) {
                    notificacionService.desactivarStockMinimo(p.producto().getId());
                }
            }
            sincronizar();
            for (Pendiente p : porGuardar) {
                resultados[p.indice()] = new ImportacionResultadoDTO(p.fila(), p.estado(), null, p.producto().getId());
            }
        } catch (DataAccessException | PersistenceException e) {
            marcarRollback();
            String motivo = "No se pudo guardar: " + NestedExceptionUtils.getMostSpecificCause(e).getMessage();
            for (Pendiente p : porGuardar) {
                UUID id = p.estado() == EstadoImportacion.ACTUALIZADO ? p.producto().getId() : null;
                resultados[p.indice()] = new ImportacionResultadoDTO(p.fila(), EstadoImportacion.ERROR, motivo, id);
            }
        }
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

    /** Por nombre normalizado; si hay uno borrado y otro vigente, gana el vigente. */
    private Map<String, ProductoBasicoEntity> cargarExistentes(List<ImportacionFilaDTO<ProductoRequestDTO>> filas) {
        List<String> nombres = filas.stream()
                .filter(Objects::nonNull)
                .map(ImportacionFilaDTO::datos)
                .filter(Objects::nonNull)
                .map(d -> normalizar(d.getNombre()))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<String, ProductoBasicoEntity> mapa = new HashMap<>();
        for (List<String> bloque : bloques(nombres)) {
            for (ProductoBasicoEntity p : repository.findPorNombresNormalizados(bloque)) {
                String clave = normalizar(p.getNombre());
                if (clave == null) {
                    continue;
                }
                ProductoBasicoEntity previo = mapa.get(clave);
                if (previo == null || (previo.isDeleted() && !p.isDeleted())) {
                    mapa.put(clave, p);
                }
            }
        }
        return mapa;
    }

    private static Set<UUID> idsDe(List<ImportacionFilaDTO<ProductoRequestDTO>> filas,
                                   Function<ProductoRequestDTO, UUID> campo) {
        Set<UUID> ids = new LinkedHashSet<>();
        for (ImportacionFilaDTO<ProductoRequestDTO> f : filas) {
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

    private static void copiarTexto(String valor, Consumer<String> setter) {
        if (StringUtils.hasText(valor)) {
            setter.accept(valor);
        }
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

    private record Pendiente(int indice, Integer fila, ProductoBasicoEntity producto,
                             EstadoImportacion estado, boolean desactivarAlerta) {}

    private record Contexto(int indice,
                            Integer fila,
                            boolean actualizarExistentes,
                            Map<UUID, CategoriaProductoEntity> categorias,
                            Map<UUID, UnidadesMedidaEntity> unidades,
                            Map<String, ProductoBasicoEntity> existentes,
                            Map<String, Integer> primeraFilaPorNombre,
                            List<Pendiente> porGuardar) {}
}
