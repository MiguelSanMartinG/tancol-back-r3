package com.main.tancol.codigopostal.controllers;

import com.main.tancol.codigopostal.dto.CodigoPostalDTOs.Importacion;
import com.main.tancol.codigopostal.dto.CodigoPostalDTOs.InfoCodigoPostal;
import com.main.tancol.codigopostal.service.CodigoPostalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Códigos postales (Buzón 14). Requiere sesión normal (anyRequest().authenticated()); no depende de
 * ningún módulo ni perfil. 200 = encontrado, 204 sin cuerpo = no existe, 400 = no son 5 dígitos.
 */
@RestController
@RequestMapping("/codigos-postales")
@Tag(name = "Códigos postales")
public class CodigoPostalController {

    private final CodigoPostalService service;

    public CodigoPostalController(CodigoPostalService service) {
        this.service = service;
    }

    @GetMapping("/{cp}")
    @Operation(summary = "Estado, municipio, ciudad y asentamientos de un código postal")
    public ResponseEntity<InfoCodigoPostal> buscar(@PathVariable String cp) {
        if (!CodigoPostalService.esCodigoValido(cp)) {
            return ResponseEntity.badRequest().build();
        }
        return service.buscar(cp)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping(value = "/importar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Reemplaza el catálogo con el TXT (o ZIP) de Correos de México (solo admin)")
    public ResponseEntity<Importacion> importar(@RequestParam("archivo") MultipartFile archivo) {
        return ResponseEntity.ok(service.importar(archivo));
    }
}
