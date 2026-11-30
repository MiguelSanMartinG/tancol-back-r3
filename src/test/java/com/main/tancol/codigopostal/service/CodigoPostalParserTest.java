package com.main.tancol.codigopostal.service;

import com.main.tancol.codigopostal.service.CodigoPostalParser.Fila;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CodigoPostalParserTest {

    static final String MUESTRA = String.join("\r\n",
            "El Catálogo Nacional de Códigos Postales, es elaborado por Correos de México y se proporciona en forma gratuita para uso particular",
            "d_codigo|d_asenta|d_tipo_asenta|D_mnpio|d_estado|d_ciudad|d_CP|c_estado|c_oficina|c_CP|c_tipo_asenta|c_mnpio|id_asenta_cpcons|d_zona|c_cve_ciudad",
            "01000|San Ángel|Colonia|Álvaro Obregón|Ciudad de México|Ciudad de México|01001|09|01001||09|010|0001|Urbano|01",
            "64000|Monterrey Centro|Colonia|Monterrey|Nuevo León|Monterrey|64001|19|64001||09|039|0001|Urbano|07",
            "64000|La Finca|Colonia|Monterrey|Nuevo León|Monterrey|64001|19|64001||09|039|0002|Urbano|07",
            // Repetido: mismo CP, nombre y tipo.
            "64000|Monterrey Centro|Colonia|Monterrey|Nuevo León|Monterrey|64001|19|64001||09|039|0001|Urbano|07",
            // Mal formados: sin separadores, columnas incompletas y CP de 4 dígitos.
            "renglon roto sin separadores",
            "64010|Incompleto|Colonia",
            "6400|Corto|Colonia|Monterrey|Nuevo León|Monterrey|64001|19|64001||09|039|0003|Urbano|07",
            "20000|Rancho Viejo|Ranchería|Aguascalientes|Aguascalientes||20001|01|20001||29|001|0004|Rural|",
            "");

    static byte[] muestraLatin1() {
        return MUESTRA.getBytes(StandardCharsets.ISO_8859_1);
    }

    @Test
    void parseaLatin1DescartaMalFormadosYRepetidosConservandoElOrden() throws IOException {
        List<Fila> filas = CodigoPostalParser.parsear(new ByteArrayInputStream(muestraLatin1()));

        assertEquals(4, filas.size());
        Fila sanAngel = filas.get(0);
        assertEquals("01000", sanAngel.codigoPostal());
        assertEquals("San Ángel", sanAngel.asentamiento());
        assertEquals("Colonia", sanAngel.tipo());
        assertEquals("Álvaro Obregón", sanAngel.municipio());
        assertEquals("Ciudad de México", sanAngel.estado());
        assertEquals("Ciudad de México", sanAngel.ciudad());
        assertEquals(1, sanAngel.orden());

        assertEquals("Monterrey Centro", filas.get(1).asentamiento());
        assertEquals("La Finca", filas.get(2).asentamiento());
        assertEquals("Nuevo León", filas.get(2).estado());

        Fila rancho = filas.get(3);
        assertEquals("20000", rancho.codigoPostal());
        assertNull(rancho.ciudad());
        assertEquals(List.of(1, 2, 3, 4), filas.stream().map(Fila::orden).toList());
    }

    @Test
    void aceptaElZipDeCorreos() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("CPdescarga.txt"));
            zip.write(muestraLatin1());
            zip.closeEntry();
        }

        List<Fila> filas = CodigoPostalParser.parsear(new ByteArrayInputStream(bytes.toByteArray()));

        assertEquals(4, filas.size());
        assertEquals("San Ángel", filas.get(0).asentamiento());
    }

    @Test
    void rechazaArchivoSinLasColumnasDelCatalogo() {
        byte[] archivo = "aviso\nuna|otra\n01000|x\n".getBytes(StandardCharsets.ISO_8859_1);

        assertThrows(GenericExeption.class, () -> CodigoPostalParser.parsear(new ByteArrayInputStream(archivo)));
    }
}
