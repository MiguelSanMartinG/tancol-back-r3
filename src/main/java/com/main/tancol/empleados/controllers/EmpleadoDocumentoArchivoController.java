package com.main.tancol.empleados.controllers;

import com.main.tancol.common.documentos.ArchivosDocumento;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

/**
 * Archivos del expediente de RH de los empleados (PDF, JPG o PNG, hasta 10 MB).
 * Requieren sesión (no están en la lista de rutas públicas), a diferencia de las imágenes de catálogo.
 */
@RestController
@RequestMapping("/empleados/documentos/archivo")
@Tag(name = "📄 Documentos de empleados")
public class EmpleadoDocumentoArchivoController {

    private final ArchivosDocumento archivos = new ArchivosDocumento("empleados");

    @PostMapping
    public ResponseEntity<Map<String, String>> subir(@RequestParam("file") MultipartFile file) throws IOException {
        return archivos.subir(file);
    }

    @GetMapping("/{nombre:.+}")
    public ResponseEntity<Resource> ver(@PathVariable String nombre) throws IOException {
        return archivos.ver(nombre);
    }
}
