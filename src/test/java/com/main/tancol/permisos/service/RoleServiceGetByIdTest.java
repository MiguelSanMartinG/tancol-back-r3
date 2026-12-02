package com.main.tancol.permisos.service;

import com.main.tancol.empleados.repositories.EmpleadosRepository;
import com.main.tancol.permisos.dto.response.RoleResponseDTO;
import com.main.tancol.permisos.entities.ModuleEntity;
import com.main.tancol.permisos.entities.ProfileEntity;
import com.main.tancol.permisos.entities.RoleEntity;
import com.main.tancol.permisos.repositories.ModuleRepository;
import com.main.tancol.permisos.repositories.ProfileRepository;
import com.main.tancol.permisos.repositories.RoleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RoleServiceGetByIdTest {

    @Test
    @SuppressWarnings("unchecked")
    void getById_traePermisosDeLosPerfilesDelRol() {
        RoleRepository roleRepository = mock(RoleRepository.class);
        ProfileRepository profileRepository = mock(ProfileRepository.class);
        RoleService service = new RoleService(roleRepository, mock(ModuleRepository.class),
                mock(EmpleadosRepository.class), roleRepository, profileRepository);

        RoleEntity rol = new RoleEntity();
        rol.setId(3L);
        rol.setName("Chofer");
        rol.setEnabled(true);
        ModuleEntity modulo = new ModuleEntity();
        modulo.setId(UUID.randomUUID());
        modulo.setName("Clientes");
        ProfileEntity perfil = new ProfileEntity();
        perfil.setModule(modulo);
        perfil.setCanRead(true);

        when(roleRepository.findById(3L)).thenReturn(Optional.of(rol));
        when(profileRepository.findAll(any(Specification.class))).thenReturn(List.of(perfil));

        RoleResponseDTO dto = service.getById(3L);

        assertEquals("Chofer", dto.getName());
        assertTrue(dto.getEnabled());
        assertEquals(1, dto.getPermisos().size());
        assertEquals("Clientes", dto.getPermisos().get(0).getModulo());
        assertTrue(dto.getPermisos().get(0).isVer());
        verify(profileRepository).findAll(any(Specification.class));
    }
}
