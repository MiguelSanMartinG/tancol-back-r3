package com.main.tancol.common.importacion.catalogo;

import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ExistenteDTO;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLimites;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.PersistenceException;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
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

/**
 * Importación por lotes de un catálogo con llave única de texto (p. ej. el nombre).
 * La llave se compara sin mayúsculas ni espacios extremos y solo contra registros no borrados.
 *
 * @param <D> DTO del alta
 * @param <E> entidad
 * @param <P> datos precargados para validar (catálogos relacionados); Void si no hace falta
 */
public abstract class ImportacionCatalogoBase<D, E, P> {

    private static final int TAMANO_BLOQUE_CONSULTA = 1000;

    @PersistenceContext
    private EntityManager entityManager;

    // --- Lo que define cada módulo ---

    /** Valor de la llave en el DTO, tal como viene. */
    protected abstract String llave(D dto);

    /** Valor de la llave en la entidad, tal como está en BD. */
    protected abstract String llaveEntidad(E entidad);

    protected abstract UUID id(E entidad);

    /** Registros no borrados cuya llave (trim + minúsculas) está en la lista. */
    protected abstract List<E> buscarActivos(Collection<String> llavesNormalizadas);

    /** Carga en pocas consultas lo que se necesita para validar las filas. */
    protected abstract P precargar(List<D> datos);

    /** Validaciones comunes a alta y actualización; lanza FilaInvalida. */
    protected void validar(D dto, P precarga) {
    }

    /** Construye la entidad nueva; lanza FilaInvalida si falta algo obligatorio del alta. */
    protected abstract E crear(D dto, P precarga);

    /** Mezcla en el existente solo los campos con valor; la llave no se toca. */
    protected abstract void mezclar(E existente, D dto, P precarga);

    protected abstract void guardarTodos(List<E> entidades);

    protected abstract String mensajeYaExiste();

    /** Nombre de la llave para los mensajes («El nombre es obligatorio.»). */
    protected String nombreLlave() {
        return "nombre";
    }

    // --- Flujo común ---

    /** Devuelve los registros activos cuya llave coincide (sin mayúsculas ni espacios extremos). */
    @Transactional(readOnly = true)
    public List<ExistenteDTO> existentes(List<String> valores) {
        if (valores == null || valores.isEmpty()) {
            return List.of();
        }
        List<String> normalizados = valores.stream()
                .map(ImportacionCatalogoBase::normalizar)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (normalizados.size() > ImportacionLimites.MAX_VALORES_EXISTENTES) {
            throw new GenericExeption("Máximo " + ImportacionLimites.MAX_VALORES_EXISTENTES + " valores por consulta.");
        }
        List<ExistenteDTO> resultado = new ArrayList<>();
        for (List<String> bloque : bloques(normalizados)) {
            for (E e : buscarActivos(bloque)) {
                resultado.add(new ExistenteDTO(llaveEntidad(e), id(e)));
            }
        }
        return resultado;
    }

    /** Crea (o actualiza, si se pide) los registros del lote. Un resultado por fila, en el mismo orden. */
    @Transactional
    public List<ImportacionResultadoDTO> importar(ImportacionLoteDTO<D> lote) {
        if (lote == null || lote.filas() == null || lote.filas().isEmpty()) {
            return List.of();
        }
        List<ImportacionFilaDTO<D>> filas = lote.filas();
        if (filas.size() > ImportacionLimites.MAX_FILAS_POR_LOTE) {
            throw new GenericExeption("Máximo " + ImportacionLimites.MAX_FILAS_POR_LOTE + " filas por lote.");
        }

        List<D> datos = filas.stream()
                .filter(Objects::nonNull)
                .map(ImportacionFilaDTO::datos)
                .filter(Objects::nonNull)
                .toList();
        P precarga = precargar(datos);
        Map<String, E> existentes = cargarExistentes(datos);

        ImportacionResultadoDTO[] resultados = new ImportacionResultadoDTO[filas.size()];
        Map<String, Integer> primeraFilaPorLlave = new HashMap<>();
        List<Pendiente<E>> porGuardar = new ArrayList<>();
        List<Pendiente<E>> actualizados = new ArrayList<>();

        for (int i = 0; i < filas.size(); i++) {
            ImportacionFilaDTO<D> f = filas.get(i);
            Integer numFila = f == null ? null : f.fila();
            D dto = f == null ? null : f.datos();
            try {
                if (dto == null) {
                    throw new FilaInvalida("Fila sin datos.");
                }
                String clave = normalizar(llave(dto));
                if (clave == null) {
                    throw new FilaInvalida("El " + nombreLlave() + " es obligatorio.");
                }
                int filaVisible = numFila != null ? numFila : i + 1;
                Integer filaPrevia = primeraFilaPorLlave.putIfAbsent(clave, filaVisible);
                if (filaPrevia != null) {
                    throw new FilaInvalida("Repetido en el archivo: mismo " + nombreLlave()
                            + " que la fila " + filaPrevia + ".");
                }
                validar(dto, precarga);

                E existente = existentes.get(clave);
                if (existente != null) {
                    if (!lote.actualizarExistentes()) {
                        resultados[i] = new ImportacionResultadoDTO(
                                numFila, EstadoImportacion.OMITIDO, mensajeYaExiste(), id(existente));
                        continue;
                    }
                    mezclar(existente, dto, precarga);
                    actualizados.add(new Pendiente<>(i, numFila, existente, EstadoImportacion.ACTUALIZADO));
                } else {
                    porGuardar.add(new Pendiente<>(i, numFila, crear(dto, precarga), EstadoImportacion.CREADO));
                }
            } catch (FilaInvalida | IllegalArgumentException e) {
                resultados[i] = new ImportacionResultadoDTO(numFila, EstadoImportacion.ERROR, e.getMessage(), null);
            }
        }

        porGuardar.addAll(actualizados);
        if (!porGuardar.isEmpty()) {
            guardar(porGuardar, resultados);
        }
        return Arrays.asList(resultados);
    }

    /** Guarda nuevos y actualizados juntos; si la BD falla, esas filas quedan en ERROR y se revierte el lote. */
    private void guardar(List<Pendiente<E>> porGuardar, ImportacionResultadoDTO[] resultados) {
        try {
            guardarTodos(porGuardar.stream().map(Pendiente::entidad).toList());
            sincronizar();
            for (Pendiente<E> p : porGuardar) {
                resultados[p.indice()] = new ImportacionResultadoDTO(p.fila(), p.estado(), null, id(p.entidad()));
            }
        } catch (DataAccessException | PersistenceException e) {
            marcarRollback();
            String motivo = "No se pudo guardar: " + NestedExceptionUtils.getMostSpecificCause(e).getMessage();
            for (Pendiente<E> p : porGuardar) {
                UUID id = p.estado() == EstadoImportacion.ACTUALIZADO ? id(p.entidad()) : null;
                resultados[p.indice()] = new ImportacionResultadoDTO(p.fila(), EstadoImportacion.ERROR, motivo, id);
            }
        }
    }

    /** Manda los cambios a la BD para que los errores salgan aquí y no al hacer commit. */
    protected void sincronizar() {
        if (entityManager != null) {
            entityManager.flush();
        }
    }

    /** Revierte la transacción sin que el commit lance UnexpectedRollbackException. */
    protected void marcarRollback() {
        try {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        } catch (NoTransactionException ignorada) {
            // Sin transacción (p. ej. en pruebas): nada que revertir.
        }
    }

    private Map<String, E> cargarExistentes(List<D> datos) {
        List<String> llaves = datos.stream()
                .map(d -> normalizar(llave(d)))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<String, E> mapa = new HashMap<>();
        for (List<String> bloque : bloques(llaves)) {
            for (E e : buscarActivos(bloque)) {
                String clave = normalizar(llaveEntidad(e));
                if (clave != null) {
                    mapa.putIfAbsent(clave, e);
                }
            }
        }
        return mapa;
    }

    // --- Utilidades para los módulos ---

    /** Ids distintos (no nulos) que trae un campo de las filas. */
    protected static <D> Set<UUID> idsDe(List<D> datos, Function<D, UUID> campo) {
        Set<UUID> ids = new LinkedHashSet<>();
        for (D d : datos) {
            UUID id = campo.apply(d);
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    /** Carga por id en una consulta; sin ids no consulta. */
    protected static <X> Map<UUID, X> cargarPorId(Set<UUID> ids,
                                                  Function<Set<UUID>, Iterable<X>> buscar,
                                                  Function<X, UUID> idDe) {
        Map<UUID, X> mapa = new HashMap<>();
        if (ids.isEmpty()) {
            return mapa;
        }
        for (X x : buscar.apply(ids)) {
            mapa.put(idDe.apply(x), x);
        }
        return mapa;
    }

    /** Aplica el texto solo si trae valor. */
    protected static void siHayTexto(String valor, Consumer<String> setter) {
        if (StringUtils.hasText(valor)) {
            setter.accept(valor.trim());
        }
    }

    /** Texto recortado, o null si viene vacío. */
    protected static String recortar(String valor) {
        return StringUtils.hasText(valor) ? valor.trim() : null;
    }

    public static String normalizar(String valor) {
        if (!StringUtils.hasText(valor)) {
            return null;
        }
        return valor.trim().toLowerCase(Locale.ROOT);
    }

    private static List<List<String>> bloques(List<String> valores) {
        List<List<String>> bloques = new ArrayList<>();
        for (int i = 0; i < valores.size(); i += TAMANO_BLOQUE_CONSULTA) {
            bloques.add(valores.subList(i, Math.min(i + TAMANO_BLOQUE_CONSULTA, valores.size())));
        }
        return bloques;
    }

    private record Pendiente<E>(int indice, Integer fila, E entidad, EstadoImportacion estado) {}
}
