package com.main.tancol.permisos.accion;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Activa en un controlador la regla de permisos por acción del rol (buzón 21):
 * <ul>
 *   <li>{@code POST} pide {@code canWrite} (registrar);</li>
 *   <li>{@code PUT}/{@code PATCH} piden {@code canUpdate} (editar), salvo activar/desactivar, que pide {@code canDelete};</li>
 *   <li>{@code DELETE} pide {@code canDelete} (eliminar);</li>
 *   <li>las consultas ({@code GET}) no se revisan aquí.</li>
 * </ul>
 * Sin permiso responde 403 {@code {"status":403,"message":"Tu rol no tiene permiso para … en …."}}.
 *
 * <p><b>Activación gradual, igual que {@code MODULOS_CON_PERMISO_POR_ACCION} del front:</b> la regla solo corre en
 * los controladores que llevan esta anotación. Para sumar un módulo basta una línea en su controlador, con la
 * {@code ruta_modulo} de la tabla {@code modulos} (la misma que usa el front para identificarlo) y el nombre que verá
 * el usuario en el mensaje:
 * <pre>{@code @PermisoModulo(value = "clientes", nombre = "Clientes")}</pre>
 * Antes de activarlo, revisar con {@code GET /rol/reporte-permisos-incompletos} qué roles capturan hoy con permisos
 * incompletos en ese módulo. Un endpoint que no es alta/edición del catálogo se excluye o reasigna con
 * {@link AccionPermiso}.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface PermisoModulo {

    /** {@code ruta_modulo} del módulo (tabla {@code modulos}), p. ej. {@code "empleados"}. */
    String value();

    /** Nombre del módulo para el mensaje, p. ej. {@code "Empleados"}. */
    String nombre();
}
