package com.main.tancol.cliente.repositories;

import com.main.tancol.cliente.entities.TipoClienteEntity;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import java.util.*;

@Repository
public interface TiposClientesRepository extends CrudRepository<TipoClienteEntity, UUID>, JpaSpecificationExecutor<TipoClienteEntity>{
    Optional<TipoClienteEntity> findByNombreIgnoreCaseAndDeletedFalse(String nombre);

    /** No borrados cuyo nombre (trim + minúsculas) está en la lista; los nombres ya van normalizados. */
    @org.springframework.data.jpa.repository.Query(
            "SELECT e FROM TipoClienteEntity e WHERE e.deleted = false AND LOWER(TRIM(e.nombre)) IN :nombres")
    java.util.List<TipoClienteEntity> findActivosPorNombres(
            @org.springframework.data.repository.query.Param("nombres") java.util.Collection<String> nombres);
}
