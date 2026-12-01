package com.main.tancol.almacen.service;

import com.main.tancol.almacen.dto.request.InventarioRequestDTO;
import com.main.tancol.almacen.entities.AlmacenEntity;
import com.main.tancol.almacen.entities.InventarioEntity;
import com.main.tancol.almacen.entities.UnidadesMedidaEntity;
import com.main.tancol.almacen.repositories.AlmacenRepository;
import com.main.tancol.almacen.repositories.InventarioRepository;
import com.main.tancol.almacen.repositories.UnidadesMedidaRepository;
import com.main.tancol.almacen.util.InventarioValueMapper;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLimites;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import com.main.tancol.producto.entities.PresentacionProductoBasico;
import com.main.tancol.producto.entities.insumos.ProductoBasicoEntity;
import com.main.tancol.producto.repositories.PrecioRepository;
import com.main.tancol.producto.repositories.ProductoRepository;
import com.main.tancol.proveedor.entity.ProveedorEntity;
import com.main.tancol.proveedor.repositories.ProveedorRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.PersistenceException;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Importación masiva del inventario inicial. Cada fila nueva tiene el mismo efecto que POST /inventario
 * (crea el inventario almacén+producto y, con proveedor, registra o actualiza su precio).
 * Si ya hay inventario de ese almacén+producto la fila se OMITE: no se suma ni se reemplaza la existencia.
 */
@Service
public class InventarioImportacionService {

    static final String MSG_YA_EXISTE =
            "Ya hay inventario de ese producto en ese almacén; no se modifica desde la importación.";

    private final InventarioRepository inventarioRepository;
    private final AlmacenRepository almacenRepository;
    private final ProductoRepository productoRepository;
    private final UnidadesMedidaRepository unidadesMedidaRepository;
    private final ProveedorRepository proveedorRepository;
    private final PrecioRepository precioRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public InventarioImportacionService(InventarioRepository inventarioRepository,
                                        AlmacenRepository almacenRepository,
                                        ProductoRepository productoRepository,
                                        UnidadesMedidaRepository unidadesMedidaRepository,
                                        ProveedorRepository proveedorRepository,
                                        PrecioRepository precioRepository) {
        this.inventarioRepository = inventarioRepository;
        this.almacenRepository = almacenRepository;
        this.productoRepository = productoRepository;
        this.unidadesMedidaRepository = unidadesMedidaRepository;
        this.proveedorRepository = proveedorRepository;
        this.precioRepository = precioRepository;
    }

    /** Crea el inventario de cada fila. Devuelve un resultado por fila, en el mismo orden. */
    @Transactional
    public List<ImportacionResultadoDTO> importar(ImportacionLoteDTO<InventarioRequestDTO> lote) {
        if (lote == null || lote.filas() == null || lote.filas().isEmpty()) {
            return List.of();
        }
        List<ImportacionFilaDTO<InventarioRequestDTO>> filas = lote.filas();
        if (filas.size() > ImportacionLimites.MAX_FILAS_POR_LOTE) {
            throw new GenericExeption("Máximo " + ImportacionLimites.MAX_FILAS_POR_LOTE + " filas por lote.");
        }

        // Precarga en pocas consultas.
        Set<UUID> idsAlmacen = idsDe(filas, InventarioRequestDTO::getIdAlmacen);
        Set<UUID> idsProducto = idsDe(filas, InventarioRequestDTO::getIdProducto);
        Set<UUID> idsProveedor = idsDe(filas, InventarioRequestDTO::getIdProveedor);
        Catalogos cat = new Catalogos(
                cargarPorId(idsAlmacen, almacenRepository::findAllById, AlmacenEntity::getId),
                cargarPorId(idsProducto, productoRepository::findAllById, ProductoBasicoEntity::getId),
                cargarPorId(idsDe(filas, InventarioRequestDTO::getUnidadDeMedida),
                        unidadesMedidaRepository::findAllById, UnidadesMedidaEntity::getIdUnidadesMedida),
                cargarPorId(idsProveedor, proveedorRepository::findAllById, ProveedorEntity::getId),
                cargarExistentes(idsAlmacen, idsProducto));

        ImportacionResultadoDTO[] resultados = new ImportacionResultadoDTO[filas.size()];
        Map<String, Integer> primeraFilaPorPar = new HashMap<>();
        List<Pendiente> nuevos = new ArrayList<>();
        // Precios por producto+proveedor, en el orden en que aparecen (el último precio con valor gana).
        Map<String, PrecioPendiente> precios = new LinkedHashMap<>();
        Map<String, PresentacionProductoBasico> preciosActuales = null;

        for (int i = 0; i < filas.size(); i++) {
            ImportacionFilaDTO<InventarioRequestDTO> f = filas.get(i);
            Integer numFila = f == null ? null : f.fila();
            InventarioRequestDTO dto = f == null ? null : f.datos();
            try {
                int filaVisible = numFila != null ? numFila : i + 1;
                ImportacionResultadoDTO r = procesarFila(dto, filaVisible, numFila, cat, primeraFilaPorPar);
                if (r != null) {
                    resultados[i] = r;
                    continue;
                }
                InventarioEntity nuevo = InventarioValueMapper.InventarioRequestToEntity(
                        dto, cat.productos().get(dto.getIdProducto()), cat.almacenes().get(dto.getIdAlmacen()),
                        dto.getUnidadDeMedida() == null ? null : cat.unidades().get(dto.getUnidadDeMedida()));
                nuevos.add(new Pendiente(i, numFila, nuevo));
                if (dto.getIdProveedor() != null) {
                    if (preciosActuales == null) {
                        preciosActuales = cargarPrecios(idsProducto, idsProveedor);
                    }
                    registrarPrecio(precios, preciosActuales, cat, dto);
                }
            } catch (FilaInvalida e) {
                resultados[i] = new ImportacionResultadoDTO(numFila, EstadoImportacion.ERROR, e.getMessage(), null);
            }
        }

        if (!nuevos.isEmpty()) {
            guardar(nuevos, precios, resultados);
        }
        return Arrays.asList(resultados);
    }

    /** Valida una fila. Devuelve su resultado, o null si queda pendiente de crear. */
    private ImportacionResultadoDTO procesarFila(InventarioRequestDTO dto, int filaVisible, Integer numFila,
                                                Catalogos cat, Map<String, Integer> primeraFilaPorPar) {
        if (dto == null) {
            throw new FilaInvalida("Fila sin datos.");
        }
        if (dto.getIdAlmacen() == null) {
            throw new FilaInvalida("El almacén es obligatorio.");
        }
        if (dto.getIdProducto() == null) {
            throw new FilaInvalida("El producto es obligatorio.");
        }
        String par = par(dto.getIdAlmacen(), dto.getIdProducto());
        Integer filaPrevia = primeraFilaPorPar.putIfAbsent(par, filaVisible);
        if (filaPrevia != null) {
            throw new FilaInvalida("Repetido en el archivo: mismo almacén y producto que la fila " + filaPrevia + ".");
        }

        if (!cat.almacenes().containsKey(dto.getIdAlmacen())) {
            throw new FilaInvalida("No existe el almacén indicado.");
        }
        if (!cat.productos().containsKey(dto.getIdProducto())) {
            throw new FilaInvalida("No existe el producto indicado.");
        }
        if (dto.getIdProveedor() != null && !cat.proveedores().containsKey(dto.getIdProveedor())) {
            throw new FilaInvalida("No existe el proveedor indicado.");
        }
        if (dto.getUnidadDeMedida() != null && !cat.unidades().containsKey(dto.getUnidadDeMedida())) {
            throw new FilaInvalida("No existe la unidad de medida indicada.");
        }
        BigDecimal cantidad = dto.getCantidad();
        if (cantidad == null) {
            throw new FilaInvalida("La cantidad es requerida.");
        }
        if (cantidad.compareTo(BigDecimal.ZERO) < 0) {
            throw new FilaInvalida("La cantidad no puede ser negativa.");
        }

        InventarioEntity existente = cat.existentes().get(par);
        if (existente != null) {
            return new ImportacionResultadoDTO(numFila, EstadoImportacion.OMITIDO, MSG_YA_EXISTE, existente.getId());
        }
        return null;
    }

    /** Igual que PrecioService.create: crea el precio producto+proveedor o, si ya existe, lo cambia si viene con valor. */
    private static void registrarPrecio(Map<String, PrecioPendiente> precios,
                                        Map<String, PresentacionProductoBasico> actuales,
                                        Catalogos cat, InventarioRequestDTO dto) {
        String clave = par(dto.getIdProducto(), dto.getIdProveedor());
        PrecioPendiente pendiente = precios.get(clave);
        if (pendiente == null) {
            PresentacionProductoBasico actual = actuales.get(clave);
            if (actual != null) {
                pendiente = new PrecioPendiente(actual);
                if (dto.getPrecioProveedor() != null) {
                    actual.setPrecio(dto.getPrecioProveedor());
                }
            } else {
                pendiente = new PrecioPendiente(PresentacionProductoBasico.builder()
                        .productoBasicoEntity(cat.productos().get(dto.getIdProducto()))
                        .proveedorEntity(cat.proveedores().get(dto.getIdProveedor()))
                        .precio(dto.getPrecioProveedor())
                        .build());
            }
            precios.put(clave, pendiente);
        } else if (dto.getPrecioProveedor() != null) {
            pendiente.presentacion().setPrecio(dto.getPrecioProveedor());
        }
    }

    /** Guarda inventarios y precios; si la BD falla, esas filas quedan en ERROR y se revierte el lote. */
    private void guardar(List<Pendiente> nuevos, Map<String, PrecioPendiente> precios,
                         ImportacionResultadoDTO[] resultados) {
        try {
            inventarioRepository.saveAll(nuevos.stream().map(Pendiente::inventario).toList());
            if (!precios.isEmpty()) {
                precioRepository.saveAll(precios.values().stream().map(PrecioPendiente::presentacion).toList());
            }
            sincronizar();
            for (Pendiente p : nuevos) {
                resultados[p.indice()] = new ImportacionResultadoDTO(
                        p.fila(), EstadoImportacion.CREADO, null, p.inventario().getId());
            }
        } catch (DataAccessException | PersistenceException e) {
            marcarRollback();
            String motivo = "No se pudo guardar: " + NestedExceptionUtils.getMostSpecificCause(e).getMessage();
            for (Pendiente p : nuevos) {
                resultados[p.indice()] = new ImportacionResultadoDTO(p.fila(), EstadoImportacion.ERROR, motivo, null);
            }
        }
    }

    /** Precios actuales de esos productos con esos proveedores, por producto+proveedor. */
    protected Map<String, PresentacionProductoBasico> cargarPrecios(Set<UUID> idsProducto, Set<UUID> idsProveedor) {
        Map<String, PresentacionProductoBasico> mapa = new HashMap<>();
        if (idsProducto.isEmpty() || idsProveedor.isEmpty()) {
            return mapa;
        }
        List<PresentacionProductoBasico> lista = entityManager.createQuery("""
                        SELECT p FROM PresentacionProductoBasico p
                        WHERE p.productoBasicoEntity.id IN :productos
                          AND p.proveedorEntity.id IN :proveedores
                        """, PresentacionProductoBasico.class)
                .setParameter("productos", idsProducto)
                .setParameter("proveedores", idsProveedor)
                .getResultList();
        for (PresentacionProductoBasico p : lista) {
            if (p.getProductoBasicoEntity() != null && p.getProveedorEntity() != null) {
                mapa.putIfAbsent(par(p.getProductoBasicoEntity().getId(), p.getProveedorEntity().getId()), p);
            }
        }
        return mapa;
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

    /** Inventarios ya registrados por almacén+producto (como el alta, sin filtrar borrados lógicos). */
    private Map<String, InventarioEntity> cargarExistentes(Set<UUID> idsAlmacen, Set<UUID> idsProducto) {
        Map<String, InventarioEntity> mapa = new HashMap<>();
        if (idsAlmacen.isEmpty() || idsProducto.isEmpty()) {
            return mapa;
        }
        for (InventarioEntity inv : inventarioRepository.findByAlmacen_IdInAndProductoBasicoEntity_IdIn(idsAlmacen, idsProducto)) {
            if (inv.getAlmacen() != null && inv.getProductoBasicoEntity() != null) {
                mapa.putIfAbsent(par(inv.getAlmacen().getId(), inv.getProductoBasicoEntity().getId()), inv);
            }
        }
        return mapa;
    }

    private static Set<UUID> idsDe(List<ImportacionFilaDTO<InventarioRequestDTO>> filas,
                                   Function<InventarioRequestDTO, UUID> campo) {
        Set<UUID> ids = new LinkedHashSet<>();
        for (ImportacionFilaDTO<InventarioRequestDTO> f : filas) {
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

    private static String par(UUID a, UUID b) {
        return Objects.toString(a) + "|" + Objects.toString(b);
    }

    /** Fila que no pasa validación; nunca sale de este servicio. */
    private static final class FilaInvalida extends RuntimeException {
        FilaInvalida(String mensaje) {
            super(mensaje);
        }
    }

    private record Pendiente(int indice, Integer fila, InventarioEntity inventario) {}

    private record PrecioPendiente(PresentacionProductoBasico presentacion) {}

    private record Catalogos(Map<UUID, AlmacenEntity> almacenes,
                             Map<UUID, ProductoBasicoEntity> productos,
                             Map<UUID, UnidadesMedidaEntity> unidades,
                             Map<UUID, ProveedorEntity> proveedores,
                             Map<String, InventarioEntity> existentes) {}
}
