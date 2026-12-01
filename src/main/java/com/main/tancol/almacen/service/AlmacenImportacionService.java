package com.main.tancol.almacen.service;

import com.main.tancol.almacen.dto.request.AlmacenRequestDTO;
import com.main.tancol.almacen.entities.AlmacenEntity;
import com.main.tancol.almacen.repositories.AlmacenRepository;
import com.main.tancol.common.importacion.catalogo.FilaInvalida;
import com.main.tancol.common.importacion.catalogo.ImportacionCatalogoBase;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.empleados.repositories.EmpleadosRepository;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Importación masiva de almacenes; llave: nombre. */
@Service
public class AlmacenImportacionService
        extends ImportacionCatalogoBase<AlmacenRequestDTO, AlmacenEntity, Map<UUID, EmpleadosEntity>> {

    static final String MSG_YA_EXISTE = "Ya existe un almacén con ese nombre.";

    private final AlmacenRepository repository;
    private final EmpleadosRepository empleadosRepository;

    public AlmacenImportacionService(AlmacenRepository repository, EmpleadosRepository empleadosRepository) {
        this.repository = repository;
        this.empleadosRepository = empleadosRepository;
    }

    @Override
    protected String llave(AlmacenRequestDTO dto) {
        return dto.getNombre();
    }

    @Override
    protected String llaveEntidad(AlmacenEntity entidad) {
        return entidad.getNombre();
    }

    @Override
    protected UUID id(AlmacenEntity entidad) {
        return entidad.getId();
    }

    @Override
    protected List<AlmacenEntity> buscarActivos(Collection<String> llavesNormalizadas) {
        return repository.findActivosPorNombres(llavesNormalizadas);
    }

    /** Responsables (empleados no borrados), como en el alta. */
    @Override
    protected Map<UUID, EmpleadosEntity> precargar(List<AlmacenRequestDTO> datos) {
        Map<UUID, EmpleadosEntity> empleados = cargarPorId(
                idsDe(datos, AlmacenRequestDTO::getIdResponsable),
                empleadosRepository::findAllById, EmpleadosEntity::getId);
        empleados.values().removeIf(EmpleadosEntity::isDeleted);
        return empleados;
    }

    @Override
    protected void validar(AlmacenRequestDTO dto, Map<UUID, EmpleadosEntity> empleados) {
        if (dto.getIdResponsable() != null && !empleados.containsKey(dto.getIdResponsable())) {
            throw new FilaInvalida("No existe el empleado responsable indicado.");
        }
    }

    @Override
    protected AlmacenEntity crear(AlmacenRequestDTO dto, Map<UUID, EmpleadosEntity> empleados) {
        return AlmacenEntity.builder()
                .nombre(dto.getNombre().trim())
                .responsable(responsable(dto, empleados))
                .build();
    }

    /** Solo cambia responsable y estado si vienen. */
    @Override
    protected void mezclar(AlmacenEntity existente, AlmacenRequestDTO dto, Map<UUID, EmpleadosEntity> empleados) {
        EmpleadosEntity responsable = responsable(dto, empleados);
        if (responsable != null) {
            existente.setResponsable(responsable);
        }
        if (dto.getStatus() != null) {
            existente.setEnabled(dto.getStatus());
        }
    }

    @Override
    protected void guardarTodos(List<AlmacenEntity> entidades) {
        repository.saveAll(entidades);
    }

    @Override
    protected String mensajeYaExiste() {
        return MSG_YA_EXISTE;
    }

    private static EmpleadosEntity responsable(AlmacenRequestDTO dto, Map<UUID, EmpleadosEntity> empleados) {
        return dto.getIdResponsable() == null ? null : empleados.get(dto.getIdResponsable());
    }
}
