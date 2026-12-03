package com.main.tancol.permisos.accion;

import java.util.Locale;
import java.util.Set;

/** Acción de escritura sobre un módulo y el permiso del perfil que la autoriza. */
public enum Accion {
    /** Alta: {@code canWrite}. */
    REGISTRAR("registrar"),
    /** Edición: {@code canUpdate}. */
    EDITAR("editar"),
    /** Baja, activar o desactivar: {@code canDelete}. */
    ELIMINAR("eliminar"),
    /** No se revisa (consultas o endpoints excluidos). */
    LIBRE(null);

    /** Último segmento de ruta de los endpoints de activar/desactivar, que piden {@code canDelete}. */
    private static final Set<String> SEGMENTOS_BAJA = Set.of(
            "activar", "desactivar", "habilitar", "deshabilitar", "reactivar", "eliminar");

    private final String verbo;

    Accion(String verbo) {
        this.verbo = verbo;
    }

    /** Verbo para el mensaje: «Tu rol no tiene permiso para {verbo} en …». */
    public String verbo() {
        return verbo;
    }

    /** Acción que pide una petición según su método HTTP y su ruta. */
    public static Accion de(String metodoHttp, String ruta) {
        String metodo = metodoHttp == null ? "" : metodoHttp.toUpperCase(Locale.ROOT);
        return switch (metodo) {
            case "POST" -> esBaja(ruta) ? ELIMINAR : REGISTRAR;
            case "PUT", "PATCH" -> esBaja(ruta) ? ELIMINAR : EDITAR;
            case "DELETE" -> ELIMINAR;
            default -> LIBRE;
        };
    }

    private static boolean esBaja(String ruta) {
        if (ruta == null) {
            return false;
        }
        String limpia = ruta.split("[?#;]")[0];
        while (limpia.endsWith("/")) {
            limpia = limpia.substring(0, limpia.length() - 1);
        }
        String ultimo = limpia.substring(limpia.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
        return SEGMENTOS_BAJA.contains(ultimo);
    }
}
