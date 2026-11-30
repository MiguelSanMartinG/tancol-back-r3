package com.main.tancol.codigopostal.service;

import com.main.tancol.codigopostal.dto.CodigoPostalDTOs.Asentamiento;
import com.main.tancol.codigopostal.dto.CodigoPostalDTOs.Importacion;
import com.main.tancol.codigopostal.dto.CodigoPostalDTOs.InfoCodigoPostal;
import com.main.tancol.codigopostal.entities.CodigoPostalEntity;
import com.main.tancol.codigopostal.repositories.CodigoPostalRepository;
import com.main.tancol.codigopostal.service.CodigoPostalParser.Fila;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.empleados.helpers.EmpleadoContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Catálogo de códigos postales (Buzón 14). La consulta es para cualquier usuario con sesión; la
 * importación (reemplaza todo el catálogo) solo para el usuario admin.
 */
@Slf4j
@Service
public class CodigoPostalService {

    static final int TAMANO_LOTE = 2000;
    static final String SQL_BORRAR = "DELETE FROM codigos_postales";
    static final String SQL_INSERTAR = "INSERT INTO codigos_postales "
            + "(codigo_postal, asentamiento, tipo_asentamiento, municipio, estado, ciudad, orden) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?)";

    private final CodigoPostalRepository repository;
    private final JdbcTemplate jdbcTemplate;

    public CodigoPostalService(CodigoPostalRepository repository, JdbcTemplate jdbcTemplate) {
        this.repository = repository;
        this.jdbcTemplate = jdbcTemplate;
    }

    public static boolean esCodigoValido(String cp) {
        return cp != null && CodigoPostalParser.CP_VALIDO.matcher(cp).matches();
    }

    /** Datos del CP, o vacío si no existe. Asentamientos sin repetidos y en el orden del catálogo. */
    @Transactional(readOnly = true)
    public Optional<InfoCodigoPostal> buscar(String cp) {
        if (!esCodigoValido(cp)) {
            throw new IllegalArgumentException("El código postal debe tener 5 dígitos.");
        }
        List<CodigoPostalEntity> filas = repository.findByCodigoPostalOrderByOrdenAsc(cp);
        if (filas.isEmpty()) {
            return Optional.empty();
        }
        CodigoPostalEntity primera = filas.get(0);
        Set<Asentamiento> asentamientos = new LinkedHashSet<>();
        for (CodigoPostalEntity fila : filas) {
            asentamientos.add(new Asentamiento(fila.getAsentamiento(), texto(fila.getTipoAsentamiento())));
        }
        return Optional.of(new InfoCodigoPostal(cp, texto(primera.getEstado()), texto(primera.getMunicipio()),
                texto(primera.getCiudad()), List.copyOf(asentamientos)));
    }

    /** Reemplaza todo el catálogo con el TXT (o ZIP) de Correos de México, en una sola transacción. */
    @Transactional
    public Importacion importar(MultipartFile archivo) {
        if (!esAdmin(EmpleadoContext.getEmpleadoActual())) {
            throw new AccessDeniedException("Solo el usuario admin puede importar el catálogo de códigos postales.");
        }
        if (archivo == null || archivo.isEmpty()) {
            throw new GenericExeption("Adjunta el archivo TXT del catálogo de Correos de México.");
        }
        List<Fila> filas;
        try (InputStream entrada = archivo.getInputStream()) {
            filas = CodigoPostalParser.parsear(entrada);
        } catch (IOException ex) {
            throw new GenericExeption("No se pudo leer el archivo del catálogo de códigos postales.");
        }
        return reemplazar(filas);
    }

    Importacion reemplazar(List<Fila> filas) {
        if (filas.isEmpty()) {
            // No se borra el catálogo actual con un archivo sin datos.
            throw new GenericExeption("El archivo no tiene códigos postales válidos; el catálogo no se modificó.");
        }
        jdbcTemplate.update(SQL_BORRAR);
        jdbcTemplate.batchUpdate(SQL_INSERTAR, filas, TAMANO_LOTE, (ps, f) -> {
            ps.setString(1, f.codigoPostal());
            ps.setString(2, f.asentamiento());
            setTexto(ps, 3, f.tipo());
            setTexto(ps, 4, f.municipio());
            setTexto(ps, 5, f.estado());
            setTexto(ps, 6, f.ciudad());
            ps.setInt(7, f.orden());
        });
        int codigos = (int) filas.stream().map(Fila::codigoPostal).distinct().count();
        log.info("Catálogo de códigos postales importado: {} CP, {} asentamientos", codigos, filas.size());
        return new Importacion(codigos, filas.size());
    }

    private static void setTexto(PreparedStatement ps, int indice, String valor) throws SQLException {
        if (valor == null) {
            ps.setNull(indice, Types.VARCHAR);
        } else {
            ps.setString(indice, valor);
        }
    }

    /** Mismo criterio que InventarioDiarioService.esAdmin. */
    static boolean esAdmin(EmpleadosEntity e) {
        return e != null && ("admin".equalsIgnoreCase(e.getNombreUsuario()) || Long.valueOf(0L).equals(e.getIdEmpleado()));
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor.trim();
    }
}
