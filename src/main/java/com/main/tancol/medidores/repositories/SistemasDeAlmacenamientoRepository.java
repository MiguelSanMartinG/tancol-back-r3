package com.main.tancol.medidores.repositories;

import com.main.tancol.medidores.entities.SistemasDeAlmacenamientoEntity;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface SistemasDeAlmacenamientoRepository extends CrudRepository<SistemasDeAlmacenamientoEntity, UUID>, JpaSpecificationExecutor<SistemasDeAlmacenamientoEntity>{
    // Agrega m??todos personalizados aqu??

    /** No borrados cuyo nombre (trim + minúsculas) está en la lista; los nombres ya van normalizados. */
    @org.springframework.data.jpa.repository.Query(
            "SELECT e FROM SistemasDeAlmacenamientoEntity e WHERE e.deleted = false AND LOWER(TRIM(e.nombre)) IN :nombres")
    java.util.List<SistemasDeAlmacenamientoEntity> findActivosPorNombres(
            @org.springframework.data.repository.query.Param("nombres") java.util.Collection<String> nombres);
}
