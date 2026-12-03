package com.main.tancol.permisos.accion;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Fija a mano la acción que pide un endpoint de un controlador con {@link PermisoModulo}, en lugar de deducirla del
 * método HTTP. {@code @AccionPermiso(Accion.LIBRE)} lo deja fuera de la regla (p. ej. una búsqueda por {@code POST}
 * o algo propio del usuario, como cambiar su contraseña).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface AccionPermiso {
    Accion value();
}
