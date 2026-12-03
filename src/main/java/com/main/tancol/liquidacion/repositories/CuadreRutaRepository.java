package com.main.tancol.liquidacion.repositories;

import com.main.tancol.logistica.entities.bitacora.VentaTrayectoEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Consultas de solo lectura para el cuadre en vivo de la caja (Buzón 22.2). Lee la bitácora de ventas
 * ({@code bitacora_rutas_ventas} → trayectos → productos del trayecto → mermas) de una ruta en un día.
 */
@org.springframework.stereotype.Repository
public interface CuadreRutaRepository extends Repository<VentaTrayectoEntity, UUID> {

    /** Filas [idProducto, nombre, suma cantidad_salida, suma cantidad_llegada] por producto. */
    @Query("""
            SELECT v.producto.id, v.producto.nombre,
                   COALESCE(SUM(v.cantidadSalida), 0), COALESCE(SUM(v.cantidadLlegada), 0)
            FROM VentaTrayectoEntity v
            WHERE v.trayectoOrigen.ruta.id = :idRuta
              AND v.trayectoOrigen.bitacoraOrigen.fecha = :fecha
              AND v.producto IS NOT NULL
            GROUP BY v.producto.id, v.producto.nombre
            """)
    List<Object[]> salidasYRegresos(@Param("idRuta") UUID idRuta, @Param("fecha") LocalDate fecha);

    /** Filas [idProducto, nombre, suma de mermas] por producto (todas: rotas por persona y por máquina). */
    @Query("""
            SELECT m.ventaOrigen.producto.id, m.ventaOrigen.producto.nombre, COALESCE(SUM(m.cantidad), 0)
            FROM MermaVentaTrayectoEntity m
            WHERE m.ventaOrigen.trayectoOrigen.ruta.id = :idRuta
              AND m.ventaOrigen.trayectoOrigen.bitacoraOrigen.fecha = :fecha
              AND m.ventaOrigen.producto IS NOT NULL
            GROUP BY m.ventaOrigen.producto.id, m.ventaOrigen.producto.nombre
            """)
    List<Object[]> mermas(@Param("idRuta") UUID idRuta, @Param("fecha") LocalDate fecha);
}
