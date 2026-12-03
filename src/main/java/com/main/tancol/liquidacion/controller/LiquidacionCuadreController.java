package com.main.tancol.liquidacion.controller;

import com.main.tancol.liquidacion.dto.cuadre.CuadreRutaResponseDTO;
import com.main.tancol.liquidacion.service.CuadreRutaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

/** Cuadre en vivo de la ruta para la caja (Buzón 22.2). */
@RestController
@RequestMapping("/liquidacion")
@Tag(name = "💰 Liquidaciones")
@RequiredArgsConstructor
public class LiquidacionCuadreController {

    private final CuadreRutaService service;

    /** {@code GET liquidacion/cuadre?idRuta={id}&fecha=AAAA-MM-DD}. */
    @GetMapping("/cuadre")
    public ResponseEntity<CuadreRutaResponseDTO> cuadre(
            @RequestParam UUID idRuta,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return ResponseEntity.ok(service.cuadre(idRuta, fecha));
    }
}
