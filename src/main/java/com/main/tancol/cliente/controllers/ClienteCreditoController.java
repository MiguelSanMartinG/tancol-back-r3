package com.main.tancol.cliente.controllers;

import com.main.tancol.cliente.dto.response.CreditoClienteResponseDTO;
import com.main.tancol.cliente.service.CreditoClienteService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Saldo y límite de crédito del cliente para la caja (Buzón 22.3). */
@RestController
@RequestMapping("/cliente")
@Tag(name = "👩🏾‍💼 Cliente")
@RequiredArgsConstructor
public class ClienteCreditoController {

    private final CreditoClienteService service;

    /** {@code GET cliente/{id}/credito} → {@code {limite, saldo, disponible, vencido}}. */
    @GetMapping("/{id}/credito")
    public ResponseEntity<CreditoClienteResponseDTO> credito(@PathVariable UUID id) {
        return ResponseEntity.ok(service.credito(id));
    }
}
