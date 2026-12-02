package com.main.tancol.empleados.util;


import com.main.tancol.empleados.dto.request.EmpleadosRequestDTO;
import com.main.tancol.empleados.dto.response.EmpleadosBasicResponseDTO;
import com.main.tancol.empleados.dto.response.EmpleadosResponseDTO;
import com.main.tancol.empleados.entities.DepartamentoEntity;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.empleados.entities.TiposEmpleadosEntity;
import com.main.tancol.permisos.util.RoleValueMapper;
import org.apache.commons.lang3.ObjectUtils;

import java.util.Optional;

public class EmpleadosValueMapper {

        public static EmpleadosEntity EmpleadosRequestToEntity(EmpleadosRequestDTO dto, TiposEmpleadosEntity empleadosEntity, DepartamentoEntity departamentoEntity) {
        return EmpleadosEntity.builder()
                .nombre(dto.getNombre())
                .primerApellido(dto.getApellidoPaterno())
                .segundoApellido(dto.getApellidoMaterno())
                .tiposEmpleados(empleadosEntity)
                .departamento(departamentoEntity)
                .fechaNacimiento(Optional.ofNullable(dto.getFechaNacimiento()).orElse(null))
                .correo(Optional.ofNullable(dto.getCorreo()).orElse(null))
                .telefono(Optional.ofNullable(dto.getTelefono()).orElse(null))
                .nombreUsuario(Optional.ofNullable(dto.getCorreo()).orElse(null))
                .contra(Optional.ofNullable(dto.getPassword()).orElse(null))
                .build();

    }

    public static EmpleadosResponseDTO EmpleadosEntityToResponse(EmpleadosEntity dto){
            if(dto == null)return null;
        return  EmpleadosResponseDTO.builder()
                .idEmpleado(dto.getId())
                .nombreUsuario(dto.getNombreUsuario())
                .nombre(dto.getNombre())
                .role(ObjectUtils.isNotEmpty(dto.getRole())? RoleValueMapper.RoleEntityToResponse(dto.getRole()) : null)
                .apellidoMaterno(Optional.ofNullable(dto.getSegundoApellido()).orElse(null))
                .apellidoPaterno(Optional.ofNullable(dto.getPrimerApellido()).orElse(null))
                .telefono(Optional.ofNullable(dto.getTelefono()).orElse(null))
                .email(Optional.ofNullable(dto.getCorreo()).orElse(null))
                .fechaNacimiento(Optional.ofNullable(dto.getFechaNacimiento()).orElse(null))
                .enabled(dto.isEnabled())
                .createdAt(dto.getCreatedAt())
                .updatedAt(dto.getUpdatedAt())
                .departamento(dto.getDepartamento() != null ? DepartamentoMapper.DepartamentoEntityToResponseSimpleDTO(dto.getDepartamento()): null)
                .tipoEmpleado(dto.getTiposEmpleados() != null ?TiposEmpleadosValueMapper.TiposEmpleadosEntityToResponseSimpleDTO(dto.getTiposEmpleados()): null)
                .nss(dto.getNss())
                .rfc(dto.getRfc())
                .curp(dto.getCurp())
                .fechaIngreso(dto.getFechaIngreso())
                .fechaEgreso(dto.getFechaEgreso())
                .observaciones(dto.getObservaciones())
                .tipoContratacion(dto.getTipoContratacion())
                .fechaVigencia(dto.getFechaVigencia())
                .nacionalidad(dto.getNacionalidad())
                .sexo(dto.getSexo())
                .estadoCivil(dto.getEstadoCivil())
                .tipoSangre(dto.getTipoSangre())
                .idImagen(dto.getIdImagen())
                .domicilio(domicilioToDto(dto.getDomicilio()))
                .build();
    }

    static com.main.tancol.empleados.dto.EmpleadoRhDTOs.Domicilio domicilioToDto(com.main.tancol.empleados.entities.EmpleadoDomicilio d) {
        if (d == null) return null;
        return com.main.tancol.empleados.dto.EmpleadoRhDTOs.Domicilio.builder()
                .codigoPostal(d.getCodigoPostal())
                .tipoVialidad(d.getTipoVialidad())
                .nombreVialidad(d.getNombreVialidad())
                .numeroExterior(d.getNumeroExterior())
                .numeroInterior(d.getNumeroInterior())
                .colonia(d.getColonia())
                .localidad(d.getLocalidad())
                .municipio(d.getMunicipio())
                .entidadFederativa(d.getEntidadFederativa())
                .calle1(d.getCalle1())
                .calle2(d.getCalle2())
                .build();
    }

    public static EmpleadosResponseDTO EmpleadosEntityToSimpleResponse(EmpleadosEntity dto){
        return  EmpleadosResponseDTO.builder()
                .idEmpleado(dto.getId())
                .nombreUsuario(dto.getNombreUsuario())
                .nombre(dto.getNombre())
                .apellidoMaterno(Optional.ofNullable(dto.getSegundoApellido()).orElse(null))
                .apellidoPaterno(Optional.ofNullable(dto.getPrimerApellido()).orElse(null))
                .telefono(Optional.ofNullable(dto.getTelefono()).orElse(null))
                .email(Optional.ofNullable(dto.getCorreo()).orElse(null))
                .fechaNacimiento(Optional.ofNullable(dto.getFechaNacimiento()).orElse(null))
                .enabled(dto.isEnabled())
                .createdAt(dto.getCreatedAt())
                .updatedAt(dto.getUpdatedAt())
                .departamento(dto.getDepartamento() != null ? DepartamentoMapper.DepartamentoEntityToResponseSimpleDTO(dto.getDepartamento()): null)
                .tipoEmpleado(dto.getTiposEmpleados() != null ?TiposEmpleadosValueMapper.TiposEmpleadosEntityToResponseSimpleDTO(dto.getTiposEmpleados()): null)
                .build();
    }

    /**
     * Empleado dentro de otro catálogo (empleados[] de departamento o tipo de empleado): la misma forma que
     * {@link #EmpleadosEntityToResponse}, con los nombres sin espacios sobrantes.
     */
    public static EmpleadosResponseDTO EmpleadosEntityToNestedResponse(EmpleadosEntity dto) {
        EmpleadosResponseDTO respuesta = EmpleadosEntityToResponse(dto);
        if (respuesta == null) return null;
        return respuesta.toBuilder()
                .nombre(recortar(respuesta.getNombre()))
                .apellidoPaterno(recortar(respuesta.getApellidoPaterno()))
                .apellidoMaterno(recortar(respuesta.getApellidoMaterno()))
                .build();
    }

    /** Empleados no borrados de una relación, en la forma de {@link #EmpleadosEntityToNestedResponse}. */
    public static java.util.List<EmpleadosResponseDTO> EmpleadosEntitiesToNestedResponse(java.util.List<EmpleadosEntity> empleados) {
        if (empleados == null) return null;
        return empleados.stream()
                .filter(e -> e != null && !e.isDeleted())
                .map(EmpleadosValueMapper::EmpleadosEntityToNestedResponse)
                .toList();
    }

    private static String recortar(String valor) {
        return valor == null ? null : valor.strip();
    }

    public static EmpleadosBasicResponseDTO EmpleadosEntityToBasicResponse(EmpleadosEntity dto){
        return  EmpleadosBasicResponseDTO.builder()
                .idEmpleado(dto.getId())
                .nombre(dto.getNombre())
                .nombreUsuario(dto.getNombreUsuario())
                .enabled(dto.isEnabled())
                .departamento(dto.getDepartamento() != null ? DepartamentoMapper.DepartamentoEntityToResponseSimpleDTO(dto.getDepartamento()): null)
                .tipoEmpleado(dto.getTiposEmpleados() != null ?TiposEmpleadosValueMapper.TiposEmpleadosEntityToResponseSimpleDTO(dto.getTiposEmpleados()): null)
                .build();
    }


}
