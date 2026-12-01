package com.main.tancol.proveedor.repositories;

import com.main.tancol.proveedor.entity.ProveedorEntity;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProveedorRepository extends CrudRepository<ProveedorEntity, UUID>, JpaSpecificationExecutor<ProveedorEntity> {
    Optional<ProveedorEntity> findByNombreComercial(@NotNull String nombre);

    /** Proveedores activos cuyo nombre comercial (trim + minúsculas) está en la lista; los nombres ya van normalizados. */
    @Query("SELECT p FROM ProveedorEntity p WHERE p.deleted = false AND LOWER(TRIM(p.nombreComercial)) IN :nombres")
    List<ProveedorEntity> findActivosPorNombres(@Param("nombres") Collection<String> nombresNormalizados);

    // Los tipos (ManyToMany) se cargan por lotes con hibernate.default_batch_fetch_size;
    // un fetch de la colección aquí obligaría a paginar en memoria.
}
