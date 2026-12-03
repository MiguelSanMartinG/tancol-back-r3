package com.main.tancol.permisos.repositories;

import com.main.tancol.permisos.entities.ProfileEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import java.util.*;

@Repository
public interface ProfileRepository extends CrudRepository<ProfileEntity, UUID>, JpaSpecificationExecutor<ProfileEntity>{
    Optional<ProfileEntity> findByRoleIdAndModuleName(Long id, String moduleName);

    /** Perfiles no eliminados de roles y módulos no eliminados, con rol y módulo cargados (reporte del buzón 21). */
    @Query("""
            SELECT p FROM ProfileEntity p
            JOIN FETCH p.role r
            JOIN FETCH p.module m
            WHERE p.deleted = false AND r.deleted = false AND m.deleted = false
            """)
    List<ProfileEntity> findVigentesConRolYModulo();
    // Agrega m??todos personalizados aqu??
}
