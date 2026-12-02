package com.main.tancol.almacen.repositories;

import com.main.tancol.almacen.entities.WhitelistProductoEmpleadoEntity;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WhitelistProductoEmpleadoRepository extends CrudRepository<WhitelistProductoEmpleadoEntity, UUID>, JpaSpecificationExecutor<WhitelistProductoEmpleadoEntity> {

    Optional<WhitelistProductoEmpleadoEntity> findFirstByEmpleado_IdAndProducto_IdAndDeletedFalse(UUID empleadoId, UUID productoId);

    List<WhitelistProductoEmpleadoEntity> findByEmpleado_IdAndDeletedFalse(UUID empleadoId);

    @Query("""
            SELECT w FROM WhitelistProductoEmpleadoEntity w
            JOIN FETCH w.producto p
            LEFT JOIN FETCH p.categoriaProductoEntity
            WHERE w.empleado.id = :empleadoId
              AND w.deleted = false
              AND w.enabled = true
              AND p.deleted = false
              AND p.enabled = true
            ORDER BY p.nombre
            """)
    List<WhitelistProductoEmpleadoEntity> findActivasConProducto(@Param("empleadoId") UUID empleadoId);

    /**
     * Departamentos con al menos un empleado activo con acceso al producto:
     * [idDepartamento, nombre, empleadosConAcceso]. Una sola consulta agrupada.
     */
    @Query("""
            SELECT d.id, d.nombre, COUNT(DISTINCT e.id)
            FROM WhitelistProductoEmpleadoEntity w
            JOIN w.empleado e
            JOIN e.departamento d
            WHERE w.producto.id = :productoId
              AND w.deleted = false
              AND w.enabled = true
              AND e.deleted = false
              AND e.enabled = true
              AND d.deleted = false
            GROUP BY d.id, d.nombre
            ORDER BY d.nombre
            """)
    List<Object[]> departamentosConAcceso(@Param("productoId") UUID productoId);

    /** Empleados activos por departamento: [idDepartamento, empleadosTotales]. */
    @Query("""
            SELECT e.departamento.id, COUNT(e.id)
            FROM EmpleadosEntity e
            WHERE e.departamento.id IN :departamentoIds
              AND e.deleted = false
              AND e.enabled = true
            GROUP BY e.departamento.id
            """)
    List<Object[]> empleadosActivosPorDepartamento(@Param("departamentoIds") Collection<UUID> departamentoIds);

    /**
     * Empleados activos con acceso al producto:
     * [idEmpleado, nombre, primerApellido, segundoApellido, nombreDepartamento].
     */
    @Query("""
            SELECT DISTINCT e.id, e.nombre, e.primerApellido, e.segundoApellido, d.nombre
            FROM WhitelistProductoEmpleadoEntity w
            JOIN w.empleado e
            LEFT JOIN e.departamento d
            WHERE w.producto.id = :productoId
              AND w.deleted = false
              AND w.enabled = true
              AND e.deleted = false
              AND e.enabled = true
            ORDER BY d.nombre, e.nombre, e.primerApellido, e.segundoApellido, e.id
            """)
    List<Object[]> empleadosConAcceso(@Param("productoId") UUID productoId);
}
