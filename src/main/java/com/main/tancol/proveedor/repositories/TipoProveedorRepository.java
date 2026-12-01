package com.main.tancol.proveedor.repositories;

import com.main.tancol.proveedor.entity.TipoProveedorEntity;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import java.util.*;

@Repository
public interface TipoProveedorRepository extends CrudRepository<TipoProveedorEntity, UUID>, JpaSpecificationExecutor<TipoProveedorEntity>{
    // Agrega m??todos personalizados aqu??

    /** No borrados cuyo nombre (trim + minúsculas) está en la lista; los nombres ya van normalizados. */
    @org.springframework.data.jpa.repository.Query(
            "SELECT e FROM TipoProveedorEntity e WHERE e.deleted = false AND LOWER(TRIM(e.nombre)) IN :nombres")
    java.util.List<TipoProveedorEntity> findActivosPorNombres(
            @org.springframework.data.repository.query.Param("nombres") java.util.Collection<String> nombres);
}
