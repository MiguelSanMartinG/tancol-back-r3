package com.main.tancol.cliente.service;

import com.main.tancol.cliente.dto.response.CreditoClienteResponseDTO;
import com.main.tancol.cliente.entities.ClienteEntity;
import com.main.tancol.cliente.repositories.ClienteRepository;
import com.main.tancol.cliente.repositories.CreditoClienteRepository;
import com.main.tancol.common.exeptions.IDNotFound;
import com.main.tancol.liquidacion.enums.EstadosLiquidacion;
import com.main.tancol.liquidacion.enums.FormaPagoLiquidacion;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Saldo y límite de crédito del cliente (Buzón 22.3). El saldo sale de las partidas con forma de pago CREDITO en
 * liquidaciones FINALIZADAS; como el modelo no registra abonos, solo cuenta las de los últimos
 * {@code tancol.credito.ventana-dias} días (90 por defecto; 0 = todo el historial), para no acumular para siempre
 * ventas que ya se cobraron fuera del sistema.
 */
@Service
public class CreditoClienteService {

    private final ClienteRepository clienteRepository;
    private final CreditoClienteRepository creditoRepository;
    private final int ventanaDias;

    public CreditoClienteService(ClienteRepository clienteRepository,
                                 CreditoClienteRepository creditoRepository,
                                 @Value("${tancol.credito.ventana-dias:90}") int ventanaDias) {
        this.clienteRepository = clienteRepository;
        this.creditoRepository = creditoRepository;
        this.ventanaDias = ventanaDias;
    }

    @Transactional(readOnly = true)
    public CreditoClienteResponseDTO credito(UUID idCliente) {
        ClienteEntity cliente = clienteRepository.findById(idCliente)
                .orElseThrow(() -> new IDNotFound("Cliente no encontrado"));
        LocalDate hoy = LocalDate.now();
        LocalDateTime desde = ventanaDias > 0
                ? hoy.minusDays(ventanaDias).atStartOfDay()
                : LocalDateTime.of(1900, 1, 1, 0, 0);
        var filas = creditoRepository.ventas(idCliente, FormaPagoLiquidacion.CREDITO,
                EstadosLiquidacion.FINALIZADA, desde);
        return CreditoClienteCalculadora.calcular(cliente.getLimiteCredito(), cliente.getDiasDeCredito(),
                CreditoClienteCalculadora.desdeFilas(filas), hoy);
    }
}
