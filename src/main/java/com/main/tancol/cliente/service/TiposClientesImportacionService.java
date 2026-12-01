package com.main.tancol.cliente.service;

import com.main.tancol.cliente.dto.request.TiposClientesRequestDTO;
import com.main.tancol.cliente.entities.TipoClienteEntity;
import com.main.tancol.cliente.repositories.TiposClientesRepository;
import com.main.tancol.common.importacion.catalogo.ImportacionCatalogoBase;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Importación masiva de tipos de cliente; llave: nombre. */
@Service
public class TiposClientesImportacionService
        extends ImportacionCatalogoBase<TiposClientesRequestDTO, TipoClienteEntity, Void> {

    static final String MSG_YA_EXISTE = "Ya existe un tipo de cliente con ese nombre.";

    private final TiposClientesRepository repository;

    public TiposClientesImportacionService(TiposClientesRepository repository) {
        this.repository = repository;
    }

    @Override
    protected String llave(TiposClientesRequestDTO dto) {
        return dto.getNombre();
    }

    @Override
    protected String llaveEntidad(TipoClienteEntity entidad) {
        return entidad.getNombre();
    }

    @Override
    protected UUID id(TipoClienteEntity entidad) {
        return entidad.getId();
    }

    @Override
    protected List<TipoClienteEntity> buscarActivos(Collection<String> llavesNormalizadas) {
        return repository.findActivosPorNombres(llavesNormalizadas);
    }

    @Override
    protected Void precargar(List<TiposClientesRequestDTO> datos) {
        return null;
    }

    @Override
    protected TipoClienteEntity crear(TiposClientesRequestDTO dto, Void precarga) {
        return TipoClienteEntity.builder()
                .nombre(dto.getNombre().trim())
                .alias(recortar(dto.getAlias()))
                .clientes(new ArrayList<>())
                .build();
    }

    /** Solo cambia el alias si viene. */
    @Override
    protected void mezclar(TipoClienteEntity existente, TiposClientesRequestDTO dto, Void precarga) {
        siHayTexto(dto.getAlias(), existente::setAlias);
    }

    @Override
    protected void guardarTodos(List<TipoClienteEntity> entidades) {
        repository.saveAll(entidades);
    }

    @Override
    protected String mensajeYaExiste() {
        return MSG_YA_EXISTE;
    }
}
