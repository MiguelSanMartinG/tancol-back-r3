package com.main.tancol.permisos.accion;

import com.main.tancol.empleados.helpers.EmpleadoContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Aplica {@link ReglaPermisoPorAccion} a los endpoints de controladores marcados con {@link PermisoModulo}.
 * La excepción que lanza la convierte en 403 el {@code GlobalExceptionHandler}.
 */
@Component
public class PermisoPorAccionInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                             @NonNull Object handler) {
        if (!(handler instanceof HandlerMethod metodo)) {
            return true;
        }
        PermisoModulo modulo = AnnotatedElementUtils.findMergedAnnotation(metodo.getMethod(), PermisoModulo.class);
        if (modulo == null) {
            modulo = AnnotatedElementUtils.findMergedAnnotation(metodo.getBeanType(), PermisoModulo.class);
        }
        if (modulo == null) {
            return true;
        }
        AccionPermiso fija = metodo.getMethodAnnotation(AccionPermiso.class);
        Accion accion = fija != null ? fija.value() : Accion.de(request.getMethod(), request.getRequestURI());
        ReglaPermisoPorAccion.verificar(EmpleadoContext.getEmpleadoActual(), modulo, accion);
        return true;
    }
}
