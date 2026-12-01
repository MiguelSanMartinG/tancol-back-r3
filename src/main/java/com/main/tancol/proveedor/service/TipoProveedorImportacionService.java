package com.main.tancol.proveedor.service;

import com.main.tancol.common.importacion.catalogo.ImportacionCatalogoBase;
import com.main.tancol.proveedor.dto.request.TipoProveedorRequestDTO;
import com.main.tancol.proveedor.entity.TipoProveedorEntity;
import com.main.tancol.proveedor.repositories.TipoProveedorRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Importación masiva de tipos de proveedor; llave: nombre. */
@Service
public class TipoProveedorImportacionService
        extends ImportacionCatalogoBase<TipoProveedorRequestDTO, TipoProveedorEntity, Void> {

    static final String MSG_YA_EXISTE = "Ya existe un tipo de proveedor con ese nombre.";

    private final TipoProveedorRepository repository;

    public TipoProveedorImportacionService(TipoProveedorRepository repository) {
        this.repository = repository;
    }

    @Override
    protected String llave(TipoProveedorRequestDTO dto) {
        return dto.getNombre();
    }

    @Override
    protected String llaveEntidad(TipoProveedorEntity entidad) {
        return entidad.getNombre();
    }

    @Override
    protected UUID id(TipoProveedorEntity entidad) {
        return entidad.getId();
    }

    @Override
    protected List<TipoProveedorEntity> buscarActivos(Collection<String> llavesNormalizadas) {
        return repository.findActivosPorNombres(llavesNormalizadas);
    }

    @Override
    protected Void precargar(List<TipoProveedorRequestDTO> datos) {
        return null;
    }

    @Override
    protected TipoProveedorEntity crear(TipoProveedorRequestDTO dto, Void precarga) {
        return TipoProveedorEntity.builder()
                .nombre(dto.getNombre().trim())
                .alias(recortar(dto.getAlias()))
                .proveedorEntities(new ArrayList<>())
                .build();
    }

    /** Solo cambia el alias si viene. */
    @Override
    protected void mezclar(TipoProveedorEntity existente, TipoProveedorRequestDTO dto, Void precarga) {
        siHayTexto(dto.getAlias(), existente::setAlias);
    }

    @Override
    protected void guardarTodos(List<TipoProveedorEntity> entidades) {
        repository.saveAll(entidades);
    }

    @Override
    protected String mensajeYaExiste() {
        return MSG_YA_EXISTE;
    }
}
