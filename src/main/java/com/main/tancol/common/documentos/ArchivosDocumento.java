package com.main.tancol.common.documentos;

import com.main.tancol.common.exceptions.exeption.GenericExeption;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Archivos de documentos (PDF, JPG o PNG, hasta 10 MB) guardados en {@code uploads/<carpeta>}.
 * Se usan con sesión: los expedientes de empleados y las constancias fiscales de clientes y proveedores.
 */
public final class ArchivosDocumento {

    private static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final Map<String, String> EXTENSIONES = Map.of(
            "application/pdf", ".pdf",
            "image/jpeg", ".jpg",
            "image/png", ".png");
    private static final Map<String, MediaType> TIPOS = Map.of(
            ".pdf", MediaType.APPLICATION_PDF,
            ".jpg", MediaType.IMAGE_JPEG,
            ".png", MediaType.IMAGE_PNG);
    /** Solo nombres generados aquí: UUID + extensión (evita rutas como ../). */
    public static final Pattern NOMBRE = Pattern.compile("^[0-9a-f-]{36}\\.(pdf|jpg|png)$");

    private final Path carpeta;

    public ArchivosDocumento(String carpeta) {
        this.carpeta = Paths.get("uploads", carpeta);
        try {
            Files.createDirectories(this.carpeta);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Guarda el archivo y responde {@code { fileName }}. */
    public ResponseEntity<Map<String, String>> subir(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new GenericExeption("El archivo está vacío.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new GenericExeption("El archivo no puede pasar de 10 MB.");
        }
        String extension = EXTENSIONES.get(file.getContentType());
        if (extension == null) {
            throw new GenericExeption("Solo se permiten archivos PDF, JPG o PNG.");
        }
        String nombre = UUID.randomUUID() + extension;
        Files.copy(file.getInputStream(), carpeta.resolve(nombre), StandardCopyOption.REPLACE_EXISTING);
        return ResponseEntity.ok(Map.of("fileName", nombre));
    }

    /** El archivo para verlo en línea, o 404 si el nombre no es válido o no existe. */
    public ResponseEntity<Resource> ver(String nombre) throws IOException {
        if (nombre == null || !NOMBRE.matcher(nombre).matches()) {
            return ResponseEntity.notFound().build();
        }
        Path archivo = carpeta.resolve(nombre);
        if (!Files.exists(archivo)) {
            return ResponseEntity.notFound().build();
        }
        String extension = nombre.substring(nombre.lastIndexOf('.'));
        return ResponseEntity.ok()
                .contentType(TIPOS.get(extension))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + nombre + "\"")
                .body(new UrlResource(archivo.toUri()));
    }
}
