package com.main.tancol.proveedor.service;

import com.main.tancol.proveedor.enums.TipoPago;

import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ExistenteDTO;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLimites;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import com.main.tancol.proveedor.dto.request.InformacionFiscalRequestDTO;
import com.main.tancol.proveedor.dto.request.ProveedorRequestDTO;
import com.main.tancol.proveedor.entity.InformacionFiscal;
import com.main.tancol.proveedor.entity.ProveedorEntity;
import com.main.tancol.proveedor.entity.TipoProveedorEntity;
import com.main.tancol.proveedor.repositories.ProveedorRepository;
import com.main.tancol.proveedor.repositories.TipoProveedorRepository;
import com.main.tancol.proveedor.util.ProveedorValueMapper;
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

/** Importación masiva de proveedores: consulta de existentes y alta/actualización por lote. */
@Service
public class ProveedorImportacionService {

    static final String MSG_YA_EXISTE = "Ya existe un proveedor con ese nombre comercial.";
    private static final int TAMANO_BLOQUE_CONSULTA = 1000;

    private final ProveedorRepository repository;
    private final TipoProveedorRepository tipoProveedorRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public ProveedorImportacionService(ProveedorRepository repository,
                                       TipoProveedorRepository tipoProveedorRepository) {
        this.repository = repository;
        this.tipoProveedorRepository = tipoProveedorRepository;
    }

    /** Devuelve los proveedores activos cuyo nombre comercial coincide (sin mayúsculas ni espacios extremos). */
    @Transactional(readOnly = true)
    public List<ExistenteDTO> existentes(List<String> nombres) {
        if (nombres == null || nombres.isEmpty()) {
            return List.of();
        }
        List<String> normalizados = nombres.stream()
                .map(ProveedorImportacionService::normalizar)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (normalizados.size() > ImportacionLimites.MAX_VALORES_EXISTENTES) {
            throw new GenericExeption("Máximo " + ImportacionLimites.MAX_VALORES_EXISTENTES + " nombres por consulta.");
        }
        List<ExistenteDTO> resultado = new ArrayList<>();
        for (List<String> bloque : bloques(normalizados)) {
            for (ProveedorEntity p : repository.findActivosPorNombres(bloque)) {
                resultado.add(new ExistenteDTO(p.getNombreComercial(), p.getId()));
            }
        }
        return resultado;
    }

    /** Crea (o actualiza, si se pide) los proveedores del lote. Devuelve un resultado por fila, en el mismo orden. */
    @Transactional
    public List<ImportacionResultadoDTO> importar(ImportacionLoteDTO<ProveedorRequestDTO> lote) {
        if (lote == null || lote.filas() == null || lote.filas().isEmpty()) {
            return List.of();
        }
        List<ImportacionFilaDTO<ProveedorRequestDTO>> filas = lote.filas();
        if (filas.size() > ImportacionLimites.MAX_FILAS_POR_LOTE) {
            throw new GenericExeption("Máximo " + ImportacionLimites.MAX_FILAS_POR_LOTE + " filas por lote.");
        }

        // Precarga en pocas consultas.
        Map<UUID, TipoProveedorEntity> tipos = cargarTipos(filas);
        Map<String, ProveedorEntity> existentes = cargarExistentes(filas);

        ImportacionResultadoDTO[] resultados = new ImportacionResultadoDTO[filas.size()];
        Map<String, Integer> primeraFilaPorNombre = new HashMap<>();
        List<Pendiente> porGuardar = new ArrayList<>();

        for (int i = 0; i < filas.size(); i++) {
            ImportacionFilaDTO<ProveedorRequestDTO> f = filas.get(i);
            Integer numFila = f == null ? null : f.fila();
            ProveedorRequestDTO dto = f == null ? null : f.datos();
            try {
                Contexto ctx = new Contexto(i, numFila, lote.actualizarExistentes(), tipos, existentes,
                        primeraFilaPorNombre, porGuardar);
                resultados[i] = procesarFila(dto, ctx);
            } catch (FilaInvalida | IllegalArgumentException e) {
                resultados[i] = error(numFila, e.getMessage());
            }
        }

        if (!porGuardar.isEmpty()) {
            guardar(porGuardar, resultados);
        }
        return Arrays.asList(resultados);
    }

    /** Valida una fila. Devuelve su resultado, o null si quedó pendiente de guardar. */
    private ImportacionResultadoDTO procesarFila(ProveedorRequestDTO dto, Contexto ctx) {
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

        // Misma regla que el alta: idsTipoProveedor manda; si no viene, se usa idTipoProveedor.
        Set<TipoProveedorEntity> tiposFila = new LinkedHashSet<>();
        for (UUID id : idsTipo(dto)) {
            TipoProveedorEntity tipo = ctx.tipos().get(id);
            if (tipo == null) {
                throw new FilaInvalida("No existe el tipo de proveedor indicado.");
            }
            tiposFila.add(tipo);
        }

        if (dto.getDiasDeCredito() != null && dto.getDiasDeCredito() < 1) {
            throw new FilaInvalida("Los días de crédito deben ser al menos 1.");
        }

        ProveedorEntity existente = ctx.existentes().get(nombre);
        if (existente != null) {
            if (!ctx.actualizarExistentes()) {
                return new ImportacionResultadoDTO(ctx.fila(), EstadoImportacion.OMITIDO, MSG_YA_EXISTE, existente.getId());
            }
            // Si queda a crédito, debe tener días: los de la fila o los que ya tenía.
            TipoPago condicion = dto.getCondicionPago() != null ? dto.getCondicionPago() : existente.getCondicionPago();
            Long dias = dto.getDiasDeCredito() != null ? dto.getDiasDeCredito() : existente.getDiasDeCredito();
            if (condicion == TipoPago.CREDITO && dias == null) {
                throw new FilaInvalida("Para pago a crédito se requieren los días de crédito.");
            }
            actualizar(existente, dto, tiposFila);
            ctx.porGuardar().add(new Pendiente(ctx.indice(), ctx.fila(), existente, EstadoImportacion.ACTUALIZADO));
            return null;
        }

        // Alta: mismos obligatorios que en create.
        if (tiposFila.isEmpty()) {
            throw new FilaInvalida("El tipo de proveedor es obligatorio para dar de alta.");
        }
        if (dto.getCondicionPago() == TipoPago.CREDITO && dto.getDiasDeCredito() == null) {
            throw new FilaInvalida("Para pago a crédito se requieren los días de crédito.");
        }
        ProveedorEntity nuevo = ProveedorValueMapper.ProveedorRequestToEntity(dto);
        nuevo.setConstanciaFiscal(null); // La constancia no se importa.
        nuevo.setTiposProveedor(tiposFila);
        ctx.porGuardar().add(new Pendiente(ctx.indice(), ctx.fila(), nuevo, EstadoImportacion.CREADO));
        return null;
    }

    /** Mezcla: solo cambia los campos que vienen con valor. No toca nombre comercial ni constancia fiscal. */
    private static void actualizar(ProveedorEntity proveedor, ProveedorRequestDTO dto, Set<TipoProveedorEntity> tipos) {
        if (!tipos.isEmpty()) {
            if (proveedor.getTiposProveedor() == null) {
                proveedor.setTiposProveedor(new LinkedHashSet<>());
            }
            proveedor.getTiposProveedor().clear();
            proveedor.getTiposProveedor().addAll(tipos);
        }
        if (dto.getCondicionPago() != null) {
            proveedor.setCondicionPago(dto.getCondicionPago());
        }
        if (dto.getDiasDeCredito() != null) {
            proveedor.setDiasDeCredito(dto.getDiasDeCredito());
        }
        // Fuera de crédito no se guardan días, igual que en el alta y la edición.
        proveedor.setDiasDeCredito(ProveedorValueMapper.diasDeCredito(proveedor.getCondicionPago(), proveedor.getDiasDeCredito()));
        copiarTexto(dto.getCorreo(), proveedor::setCorreo);
        copiarTexto(dto.getTelefono(), proveedor::setTelefono);
        if (dto.getInformacionFiscal() != null) {
            mezclarInformacionFiscal(proveedor, dto.getInformacionFiscal());
        }
    }

    private static void mezclarInformacionFiscal(ProveedorEntity proveedor, InformacionFiscalRequestDTO dto) {
        InformacionFiscal actual = proveedor.getInformacionFiscal();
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
            proveedor.setInformacionFiscal(destino);
        }
    }

    /** Guarda nuevos y actualizados juntos; si la BD falla, esas filas quedan en ERROR y se revierte el lote. */
    private void guardar(List<Pendiente> porGuardar, ImportacionResultadoDTO[] resultados) {
        try {
            repository.saveAll(porGuardar.stream().map(Pendiente::proveedor).toList());
            sincronizar();
            for (Pendiente p : porGuardar) {
                resultados[p.indice()] = new ImportacionResultadoDTO(p.fila(), p.estado(), null, p.proveedor().getId());
            }
        } catch (DataAccessException | PersistenceException e) {
            marcarRollback();
            String motivo = "No se pudo guardar: " + NestedExceptionUtils.getMostSpecificCause(e).getMessage();
            for (Pendiente p : porGuardar) {
                UUID id = p.estado() == EstadoImportacion.ACTUALIZADO ? p.proveedor().getId() : null;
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

    private Map<UUID, TipoProveedorEntity> cargarTipos(List<ImportacionFilaDTO<ProveedorRequestDTO>> filas) {
        Set<UUID> ids = new LinkedHashSet<>();
        for (ImportacionFilaDTO<ProveedorRequestDTO> f : filas) {
            if (f != null && f.datos() != null) {
                ids.addAll(idsTipo(f.datos()));
            }
        }
        Map<UUID, TipoProveedorEntity> mapa = new HashMap<>();
        if (ids.isEmpty()) {
            return mapa;
        }
        for (TipoProveedorEntity t : tipoProveedorRepository.findAllById(ids)) {
            mapa.put(t.getId(), t);
        }
        return mapa;
    }

    private Map<String, ProveedorEntity> cargarExistentes(List<ImportacionFilaDTO<ProveedorRequestDTO>> filas) {
        List<String> nombres = filas.stream()
                .filter(Objects::nonNull)
                .map(ImportacionFilaDTO::datos)
                .filter(Objects::nonNull)
                .map(d -> normalizar(d.getNombreComercial()))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<String, ProveedorEntity> mapa = new HashMap<>();
        for (List<String> bloque : bloques(nombres)) {
            for (ProveedorEntity p : repository.findActivosPorNombres(bloque)) {
                String clave = normalizar(p.getNombreComercial());
                if (clave != null) {
                    mapa.putIfAbsent(clave, p);
                }
            }
        }
        return mapa;
    }

    private static Set<UUID> idsTipo(ProveedorRequestDTO dto) {
        Set<UUID> ids = new LinkedHashSet<>();
        if (dto.getIdsTipoProveedor() != null) {
            dto.getIdsTipoProveedor().stream().filter(Objects::nonNull).forEach(ids::add);
        } else if (dto.getIdTipoProveedor() != null) {
            ids.add(dto.getIdTipoProveedor());
        }
        return ids;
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

    private record Pendiente(int indice, Integer fila, ProveedorEntity proveedor, EstadoImportacion estado) {}

    private record Contexto(int indice,
                            Integer fila,
                            boolean actualizarExistentes,
                            Map<UUID, TipoProveedorEntity> tipos,
                            Map<String, ProveedorEntity> existentes,
                            Map<String, Integer> primeraFilaPorNombre,
                            List<Pendiente> porGuardar) {}
}
