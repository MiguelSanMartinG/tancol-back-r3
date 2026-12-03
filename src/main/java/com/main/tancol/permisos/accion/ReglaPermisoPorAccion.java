package com.main.tancol.permisos.accion;

import com.main.tancol.common.exceptions.exeption.PermisoDenegadoException;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.permisos.entities.ModuleEntity;
import com.main.tancol.permisos.entities.ProfileEntity;

import java.util.Collection;
import java.util.Objects;

/**
 * Regla de permisos por acción, sin dependencias de Spring ni de la base: decide con el empleado autenticado (que ya
 * trae su rol, perfiles y módulos desde {@code findWithPermisosByNombreUsuario}).
 */
public final class ReglaPermisoPorAccion {

    private ReglaPermisoPorAccion() {
    }

    /**
     * Lanza {@link PermisoDenegadoException} si el rol del empleado no tiene el permiso de {@code accion} en el módulo.
     * Sin empleado (petición sin token) o con acción {@link Accion#LIBRE} no hace nada; el administrador siempre pasa.
     */
    public static void verificar(EmpleadosEntity empleado, PermisoModulo modulo, Accion accion) {
        if (empleado == null || modulo == null || accion == null || accion == Accion.LIBRE) {
            return;
        }
        if (esAdmin(empleado)) {
            return;
        }
        if (!puede(empleado, modulo.value(), modulo.nombre(), accion)) {
            throw new PermisoDenegadoException(mensaje(accion, modulo.nombre()));
        }
    }

    /** ¿Alguno de los perfiles vigentes del rol en ese módulo tiene el permiso de la acción? */
    static boolean puede(EmpleadosEntity empleado, String ruta, String nombre, Accion accion) {
        if (empleado.getRole() == null || empleado.getRole().isDeleted()) {
            return false;
        }
        Collection<ProfileEntity> perfiles = empleado.getRole().getRoleProfile();
        if (perfiles == null) {
            return false;
        }
        return perfiles.stream()
                .filter(Objects::nonNull)
                .filter(p -> !p.isDeleted())
                .filter(p -> esModulo(p.getModule(), ruta, nombre))
                .anyMatch(p -> switch (accion) {
                    case REGISTRAR -> p.isCanWrite();
                    case EDITAR -> p.isCanUpdate();
                    case ELIMINAR -> p.isCanDelete();
                    case LIBRE -> true;
                });
    }

    /** Mismo criterio que el front: último segmento de {@code ruta_modulo}; si no tiene ruta, por nombre. */
    static boolean esModulo(ModuleEntity modulo, String ruta, String nombre) {
        if (modulo == null || modulo.isDeleted()) {
            return false;
        }
        String rutaModulo = modulo.getRutaModulo();
        if (rutaModulo != null && !rutaModulo.isBlank()) {
            return segmento(rutaModulo).equalsIgnoreCase(ruta);
        }
        return modulo.getName() != null && modulo.getName().trim().equalsIgnoreCase(nombre);
    }

    static String segmento(String ruta) {
        String[] partes = ruta.split("[?#]")[0].split("/");
        for (int i = partes.length - 1; i >= 0; i--) {
            if (!partes[i].isBlank()) {
                return partes[i].trim();
            }
        }
        return "";
    }

    /** Mismo criterio que {@code CodigoPostalService.esAdmin} e {@code InventarioDiarioService.esAdmin}. */
    static boolean esAdmin(EmpleadosEntity e) {
        return "admin".equalsIgnoreCase(e.getNombreUsuario()) || Long.valueOf(0L).equals(e.getIdEmpleado());
    }

    public static String mensaje(Accion accion, String modulo) {
        return "Tu rol no tiene permiso para " + accion.verbo() + " en " + modulo + ".";
    }
}
