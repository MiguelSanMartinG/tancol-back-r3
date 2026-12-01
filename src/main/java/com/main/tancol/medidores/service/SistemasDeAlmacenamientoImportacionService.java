package com.main.tancol.medidores.service;

import com.main.tancol.common.importacion.catalogo.FilaInvalida;
import com.main.tancol.common.importacion.catalogo.ImportacionCatalogoBase;
import com.main.tancol.empleados.entities.DepartamentoEntity;
import com.main.tancol.empleados.repositories.DepartamentoRepository;
import com.main.tancol.medidores.dto.request.SistemasDeAlmacenamientoRequestDTO;
import com.main.tancol.medidores.entities.SistemasDeAlmacenamientoEntity;
import com.main.tancol.medidores.repositories.SistemasDeAlmacenamientoRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Importación masiva de sistemas de almacenamiento; llave: nombre. */
@Service
public class SistemasDeAlmacenamientoImportacionService extends ImportacionCatalogoBase<
        SistemasDeAlmacenamientoRequestDTO, SistemasDeAlmacenamientoEntity, Map<UUID, DepartamentoEntity>> {

    static final String MSG_YA_EXISTE = "Ya existe un sistema de almacenamiento con ese nombre.";

    private final SistemasDeAlmacenamientoRepository repository;
    private final DepartamentoRepository departamentoRepository;

    public SistemasDeAlmacenamientoImportacionService(SistemasDeAlmacenamientoRepository repository,
                                                      DepartamentoRepository departamentoRepository) {
        this.repository = repository;
        this.departamentoRepository = departamentoRepository;
    }

    @Override
    protected String llave(SistemasDeAlmacenamientoRequestDTO dto) {
        return dto.getNombre();
    }

    @Override
    protected String llaveEntidad(SistemasDeAlmacenamientoEntity entidad) {
        return entidad.getNombre();
    }

    @Override
    protected UUID id(SistemasDeAlmacenamientoEntity entidad) {
        return entidad.getId();
    }

    @Override
    protected List<SistemasDeAlmacenamientoEntity> buscarActivos(Collection<String> llavesNormalizadas) {
        return repository.findActivosPorNombres(llavesNormalizadas);
    }

    @Override
    protected Map<UUID, DepartamentoEntity> precargar(List<SistemasDeAlmacenamientoRequestDTO> datos) {
        return cargarPorId(
                idsDe(datos, SistemasDeAlmacenamientoRequestDTO::getIdDepartamento),
                departamentoRepository::findAllById, DepartamentoEntity::getId);
    }

    @Override
    protected void validar(SistemasDeAlmacenamientoRequestDTO dto, Map<UUID, DepartamentoEntity> departamentos) {
        if (dto.getIdDepartamento() != null && !departamentos.containsKey(dto.getIdDepartamento())) {
            throw new FilaInvalida("No existe el departamento indicado.");
        }
        if (dto.getCapacidad() != null && dto.getCapacidad().compareTo(BigDecimal.ZERO) < 0) {
            throw new FilaInvalida("La capacidad no puede ser negativa.");
        }
    }

    @Override
    protected SistemasDeAlmacenamientoEntity crear(SistemasDeAlmacenamientoRequestDTO dto,
                                                   Map<UUID, DepartamentoEntity> departamentos) {
        return SistemasDeAlmacenamientoEntity.builder()
                .nombre(dto.getNombre().trim())
                .alias(recortar(dto.getAlias()))
                .capacidad(dto.getCapacidad())
                .departamento(departamento(dto, departamentos))
                .build();
    }

    /** Solo cambia alias, capacidad y departamento si vienen. */
    @Override
    protected void mezclar(SistemasDeAlmacenamientoEntity existente, SistemasDeAlmacenamientoRequestDTO dto,
                           Map<UUID, DepartamentoEntity> departamentos) {
        siHayTexto(dto.getAlias(), existente::setAlias);
        if (dto.getCapacidad() != null) {
            existente.setCapacidad(dto.getCapacidad());
        }
        DepartamentoEntity departamento = departamento(dto, departamentos);
        if (departamento != null) {
            existente.setDepartamento(departamento);
        }
    }

    @Override
    protected void guardarTodos(List<SistemasDeAlmacenamientoEntity> entidades) {
        repository.saveAll(entidades);
    }

    @Override
    protected String mensajeYaExiste() {
        return MSG_YA_EXISTE;
    }

    private static DepartamentoEntity departamento(SistemasDeAlmacenamientoRequestDTO dto,
                                                   Map<UUID, DepartamentoEntity> departamentos) {
        return dto.getIdDepartamento() == null ? null : departamentos.get(dto.getIdDepartamento());
    }
}
