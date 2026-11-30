package com.main.tancol.codigopostal.service;

import com.main.tancol.common.exceptions.exeption.GenericExeption;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Lee el TXT del Catálogo Nacional de Códigos Postales de Correos de México: latin-1, separado por
 * «|», renglón 1 = aviso legal, renglón 2 = encabezados, desde el 3 = datos. También acepta el ZIP
 * que entrega la página (toma el primer .txt de adentro).
 * Descarta renglones mal formados y asentamientos repetidos dentro del mismo CP (mismo nombre y tipo).
 */
public final class CodigoPostalParser {

    static final String COL_CP = "d_codigo";
    static final String COL_ASENTAMIENTO = "d_asenta";
    static final String COL_TIPO = "d_tipo_asenta";
    static final String COL_MUNICIPIO = "d_mnpio";
    static final String COL_ESTADO = "d_estado";
    static final String COL_CIUDAD = "d_ciudad";
    private static final List<String> COLUMNAS = List.of(COL_CP, COL_ASENTAMIENTO, COL_TIPO, COL_MUNICIPIO, COL_ESTADO, COL_CIUDAD);
    private static final Pattern SEPARADOR = Pattern.compile("\\|");
    public static final Pattern CP_VALIDO = Pattern.compile("^\\d{5}$");

    /** Un asentamiento listo para insertar; {@code orden} empieza en 1 y sigue el orden del archivo. */
    public record Fila(String codigoPostal, String asentamiento, String tipo, String municipio,
                       String estado, String ciudad, int orden) {}

    private CodigoPostalParser() {}

    public static List<Fila> parsear(InputStream entrada) throws IOException {
        BufferedInputStream buffer = new BufferedInputStream(entrada);
        if (esZip(buffer)) {
            ZipInputStream zip = new ZipInputStream(buffer, StandardCharsets.ISO_8859_1);
            ZipEntry elemento;
            while ((elemento = zip.getNextEntry()) != null) {
                if (!elemento.isDirectory() && elemento.getName().toLowerCase(Locale.ROOT).endsWith(".txt")) {
                    return parsearTexto(zip);
                }
            }
            throw new GenericExeption("El ZIP no contiene el archivo TXT del catálogo de códigos postales.");
        }
        return parsearTexto(buffer);
    }

    private static boolean esZip(BufferedInputStream buffer) throws IOException {
        buffer.mark(4);
        byte[] firma = buffer.readNBytes(4);
        buffer.reset();
        return firma.length == 4 && firma[0] == 'P' && firma[1] == 'K' && firma[2] == 3 && firma[3] == 4;
    }

    private static List<Fila> parsearTexto(InputStream entrada) throws IOException {
        BufferedReader lector = new BufferedReader(new InputStreamReader(entrada, StandardCharsets.ISO_8859_1));
        String aviso = lector.readLine();
        String encabezados = lector.readLine();
        if (aviso == null || encabezados == null) {
            throw new GenericExeption("El archivo no tiene el formato del catálogo de Correos de México (faltan encabezados).");
        }
        Map<String, Integer> indices = indices(encabezados);
        int iCp = indices.get(COL_CP);
        int iAsenta = indices.get(COL_ASENTAMIENTO);
        int iTipo = indices.get(COL_TIPO);
        int iMunicipio = indices.get(COL_MUNICIPIO);
        int iEstado = indices.get(COL_ESTADO);
        int iCiudad = indices.get(COL_CIUDAD);
        int minimo = indices.values().stream().mapToInt(Integer::intValue).max().orElse(0) + 1;

        List<Fila> filas = new ArrayList<>();
        Set<String> vistos = new HashSet<>();
        String linea;
        while ((linea = lector.readLine()) != null) {
            String[] c = SEPARADOR.split(linea, -1);
            if (c.length < minimo) continue;
            String cp = c[iCp].trim();
            String asentamiento = c[iAsenta].trim();
            if (!CP_VALIDO.matcher(cp).matches() || asentamiento.isEmpty()) continue;
            String tipo = c[iTipo].trim();
            if (!vistos.add(cp + '|' + asentamiento + '|' + tipo)) continue;
            filas.add(new Fila(cp, asentamiento, vacioANulo(tipo), vacioANulo(c[iMunicipio].trim()),
                    vacioANulo(c[iEstado].trim()), vacioANulo(c[iCiudad].trim()), filas.size() + 1));
        }
        return filas;
    }

    private static Map<String, Integer> indices(String encabezados) {
        String[] nombres = SEPARADOR.split(encabezados.replace("﻿", ""), -1);
        Map<String, Integer> todos = new HashMap<>();
        for (int i = 0; i < nombres.length; i++) {
            todos.putIfAbsent(nombres[i].trim().toLowerCase(Locale.ROOT), i);
        }
        Map<String, Integer> usados = new HashMap<>();
        for (String columna : COLUMNAS) {
            Integer i = todos.get(columna);
            if (i == null) {
                throw new GenericExeption("El archivo no tiene la columna " + columna
                        + "; revisa que sea el TXT del catálogo de Correos de México.");
            }
            usados.put(columna, i);
        }
        return usados;
    }

    private static String vacioANulo(String valor) {
        return valor == null || valor.isEmpty() ? null : valor;
    }
}
