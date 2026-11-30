package com.main.tancol.empleados.repositories;

import com.main.tancol.empleados.entities.EmpleadoDocumentoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface EmpleadoDocumentoRepository extends JpaRepository<EmpleadoDocumentoEntity, UUID> {

    List<EmpleadoDocumentoEntity> findByEmpleado_IdAndDeletedFalseOrderByTipoAsc(UUID empleadoId);

    void deleteByEmpleado_Id(UUID empleadoId);

    /** Documentos con vigencia hasta {@code hasta} (incluye los ya vencidos) de empleados activos. */
    @Query("""
            SELECT d FROM EmpleadoDocumentoEntity d
            JOIN FETCH d.empleado e
            WHERE d.deleted = false
              AND d.fechaVigencia IS NOT NULL
              AND d.fechaVigencia <= :hasta
              AND e.deleted = false
              AND e.enabled = true
            ORDER BY d.fechaVigencia ASC
            """)
    List<EmpleadoDocumentoEntity> findConVigenciaHasta(@Param("hasta") LocalDate hasta);
}
