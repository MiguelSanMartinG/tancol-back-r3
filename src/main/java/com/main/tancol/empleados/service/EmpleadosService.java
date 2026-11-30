package com.main.tancol.empleados.service;

import com.main.tancol.cliente.service.interfaces.IClienteService;
import com.main.tancol.common.dto.CatalogPage;
import com.main.tancol.common.dto.PageResponse;
import com.main.tancol.common.exeptions.IDNotFound;
import com.main.tancol.empleados.dto.request.EmpleadosRequestDTO;
import com.main.tancol.empleados.dto.response.EmpleadosResponseDTO;
import com.main.tancol.empleados.entities.DepartamentoEntity;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.empleados.entities.TiposEmpleadosEntity;
import com.main.tancol.empleados.repositories.DepartamentoRepository;
import com.main.tancol.empleados.repositories.EmpleadosRepository;
import com.main.tancol.empleados.repositories.TiposEmpleadosRepository;
import com.main.tancol.empleados.service.interfaces.IEmpleadosService;
import com.main.tancol.empleados.util.EmpleadosPageSpecification;
import com.main.tancol.empleados.util.EmpleadosSpecification;
import com.main.tancol.empleados.util.EmpleadosValueMapper;
import com.main.tancol.permisos.entities.RoleEntity;
import com.main.tancol.permisos.repositories.RoleRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmpleadosService implements IEmpleadosService {

    private final EmpleadosRepository repository;
    private final DepartamentoRepository departamentoRepository;
    private final TiposEmpleadosRepository tiposEmpleadosRepository;
    private final PasswordEncoder passwordEncoder;
    private final RoleRepository roleRepository;
    private final IClienteService clienteService;
    private final EmpleadoDatosRhService datosRh;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public EmpleadosResponseDTO create(EmpleadosRequestDTO dto) {
        DepartamentoEntity query = departamentoRepository.findById(dto.getIdDepartamento()).orElseThrow(() -> new IllegalArgumentException("Departamento no encontrado"));
        TiposEmpleadosEntity query2 = tiposEmpleadosRepository.findById(dto.getIdTipoEmpleado()).orElseThrow(() -> new IllegalArgumentException("Tipo empleado no encontrado"));
        EmpleadosEntity entity =  EmpleadosValueMapper.EmpleadosRequestToEntity(dto,query2, query);
        entity.setIdEmpleado(Integer.toUnsignedLong(getNextIdExterno()));
        // Sin contraseña (ni rol) el empleado queda registrado sin acceso al sistema.
        entity.setContra(tieneTexto(dto.getPassword()) ? passwordEncoder.encode(dto.getPassword()) : null);
        entity.setEnabled(true);
        EmpleadoDatosLaborales.aplicar(entity, dto);
        datosRh.validarListas(dto);
        datosRh.aplicarPersonales(entity, dto);

        RoleEntity rol;
        if(dto.getIdRol() != null){
            rol = roleRepository.findById(dto.getIdRol()).orElseThrow(() -> new IllegalArgumentException("Rol no encontrado"));
            entity.setRole(rol);
        }

        EmpleadosEntity saved = repository.save(entity);
        datosRh.guardarListas(saved, dto);
        clienteService.crearDesdeEmpleado(saved);
        return datosRh.completar(EmpleadosValueMapper.EmpleadosEntityToResponse(saved), saved.getId());
    }

    @Override
    public EmpleadosResponseDTO getById(UUID id) {
        EmpleadosEntity query = repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Empleada no encontrada"));
        return datosRh.completar(EmpleadosValueMapper.EmpleadosEntityToResponse(query), query.getId());
    }

    @Override
    @Transactional
    public EmpleadosResponseDTO update(UUID id, EmpleadosRequestDTO dto) {

        EmpleadosEntity oldEmpleado = repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Empleada no encontrada"));

        if(oldEmpleado.getIdEmpleado() == 0) {
            throw new IDNotFound("No es posible modificar al Administrador");
        }

        TiposEmpleadosEntity TEentity = tiposEmpleadosRepository.findById(dto.getIdTipoEmpleado()).orElseThrow(() -> new IllegalArgumentException("Tipo empleado no encontrada"));
        DepartamentoEntity DEentity = departamentoRepository.findById(dto.getIdDepartamento()).orElseThrow(() -> new IllegalArgumentException("Departamento no encontrada"));
        RoleEntity rol = null;
        if (dto.getIdRol() != null){
           rol =  roleRepository.findById(dto.getIdRol()).orElseThrow(() -> new IllegalArgumentException("Rol no encontrado"));
        }

        oldEmpleado.setNombre(dto.getNombre());
        oldEmpleado.setPrimerApellido(dto.getApellidoPaterno());
        oldEmpleado.setSegundoApellido(dto.getApellidoMaterno());
        oldEmpleado.setFechaNacimiento(dto.getFechaNacimiento());
        oldEmpleado.setTelefono(dto.getTelefono());
        oldEmpleado.setDepartamento(DEentity);
        oldEmpleado.setTiposEmpleados(TEentity);
        oldEmpleado.setNombreUsuario(dto.getCorreo());
        oldEmpleado.setEnabled(dto.isEnabled());
        oldEmpleado.setRole(rol);
        oldEmpleado.setCorreo(dto.getCorreo());
        EmpleadoDatosLaborales.aplicar(oldEmpleado, dto);
        datosRh.validarListas(dto);
        datosRh.aplicarPersonales(oldEmpleado, dto);
        // idRol null = sin rol: pierde el acceso, pero se conservan su contraseña y su historial.
        if (tieneTexto(dto.getPassword())) {
            oldEmpleado.setContra(passwordEncoder.encode(dto.getPassword()));
        }
        EmpleadosEntity guardado = repository.save(oldEmpleado);
        datosRh.guardarListas(guardado, dto);
        return datosRh.completar(EmpleadosValueMapper.EmpleadosEntityToResponse(guardado), guardado.getId());
    }

    @Override
    public EmpleadosResponseDTO delete(UUID id) {
        EmpleadosEntity oldEmpleado = repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Empleado no encontrada"));
        if(oldEmpleado.getIdEmpleado() == 0) {
            throw new IDNotFound("No se puede modificar al Administrador");
        }

        oldEmpleado.setDeleted(true);
        this.repository.save(oldEmpleado);
        return EmpleadosValueMapper.EmpleadosEntityToResponse(oldEmpleado);
    }

    @Override
    public List<EmpleadosResponseDTO> getAll(Map<String, String> params) {
        List<EmpleadosEntity> list = repository.findAll(filterWithParameters(params));
        return list.stream().map(EmpleadosValueMapper::EmpleadosEntityToResponse).toList();
    }

    private static final Set<String> PAGE_FILTERS = Set.of(
            "nombreCompleto", "tipoEmpleado", "departamento", "role", "enabled", "createdAt", "updatedAt"
    );
    private static final Map<String, String> PAGE_SORTS = Map.of(
            "nombreCompleto", "nombre",
            "tipoEmpleado", "tiposEmpleados.nombre",
            "departamento", "departamento.nombre",
            "role", "role.name",
            "enabled", "enabled",
            "createdAt", "createdAt",
            "updatedAt", "updatedAt"
    );

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public PageResponse<EmpleadosResponseDTO> getPage(Map<String, String> params) {
        CatalogPage query = CatalogPage.parse(params, PAGE_FILTERS, PAGE_SORTS.keySet());
        var result = repository.findAll(
                new EmpleadosPageSpecification(query.search(), query.filters()),
                query.pageable(query.sort(
                        PAGE_SORTS,
                        Sort.by(Sort.Order.desc("enabled"), Sort.Order.asc("nombre")),
                        "id"
                ))
        );
        var items = result.getContent().stream().map(EmpleadosValueMapper::EmpleadosEntityToResponse).toList();
        return new PageResponse<>(items, result.getTotalElements(), query.page(), query.pageSize());
    }

    public Specification<EmpleadosEntity> filterWithParameters(Map<String, String> params) {
        return new EmpleadosSpecification().getSpecificationByFilters(params);
    }

    public Integer getNextIdExterno() {

            Integer numero =  ((Number) entityManager
                    .createNativeQuery("SELECT nextval('empleado_id_externo_seq')")
                    .getSingleResult()).intValue();
            return numero;

    }

    private static boolean tieneTexto(String v) {
        return v != null && !v.isBlank();
    }
}
