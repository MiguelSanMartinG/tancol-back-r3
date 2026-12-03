package com.main.tancol.cliente.repositories;

import com.main.tancol.liquidacion.entities.LiquidacionPartidaEntity;
import com.main.tancol.liquidacion.enums.EstadosLiquidacion;
import com.main.tancol.liquidacion.enums.FormaPagoLiquidacion;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Ventas a crédito del cliente para su saldo (Buzón 22.3). Solo lectura. */
@org.springframework.stereotype.Repository
public interface CreditoClienteRepository extends Repository<LiquidacionPartidaEntity, UUID> {

    /**
     * Filas [fecha de la liquidación, importe, cantidad, precio, descuento] de las partidas no canceladas del cliente
     * con la forma de pago indicada, en liquidaciones no borradas con el estado indicado y desde la fecha dada.
     */
    @Query("""
            SELECT l.fecha, p.importe, p.cantidad, p.precio, p.descuento
            FROM LiquidacionPartidaEntity p
            JOIN p.liquidacionOrigen l
            WHERE p.cliente.id = :idCliente
              AND p.formaPago = :formaPago
              AND p.cancelada = false
              AND l.deleted = false
              AND l.estadosLiquidacion = :estado
              AND l.fecha >= :desde
            """)
    List<Object[]> ventas(@Param("idCliente") UUID idCliente,
                          @Param("formaPago") FormaPagoLiquidacion formaPago,
                          @Param("estado") EstadosLiquidacion estado,
                          @Param("desde") LocalDateTime desde);
}
