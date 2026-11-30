package com.main.tancol.proveedor.controller;

import com.main.tancol.common.documentos.ArchivosDocumento;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

/** Archivos de documentos de proveedores (constancia fiscal, Buzón 15). Requieren sesión. */
@RestController
@RequestMapping("/proveedor/documentos/archivo")
@Tag(name = "📄 Documentos de proveedores")
public class ProveedorDocumentoArchivoController {

    private final ArchivosDocumento archivos = new ArchivosDocumento("proveedores");

    @PostMapping
    public ResponseEntity<Map<String, String>> subir(@RequestParam("file") MultipartFile file) throws IOException {
        return archivos.subir(file);
    }

    @GetMapping("/{nombre:.+}")
    public ResponseEntity<Resource> ver(@PathVariable String nombre) throws IOException {
        return archivos.ver(nombre);
    }
}
