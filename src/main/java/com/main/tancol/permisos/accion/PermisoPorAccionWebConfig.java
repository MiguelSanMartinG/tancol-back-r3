package com.main.tancol.permisos.accion;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Registra el interceptor de permisos por acción; solo actúa en controladores con {@link PermisoModulo}. */
@Configuration
public class PermisoPorAccionWebConfig implements WebMvcConfigurer {

    private final PermisoPorAccionInterceptor interceptor;

    public PermisoPorAccionWebConfig(PermisoPorAccionInterceptor interceptor) {
        this.interceptor = interceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor);
    }
}
