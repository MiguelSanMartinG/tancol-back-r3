package com.main.tancol.common.exceptions.exeption;

/** El empleado no tiene acceso al sistema (sin rol o sin contraseña). Se responde con 401. */
public class SinAccesoException extends RuntimeException {
    public SinAccesoException(String message) {
        super(message);
    }
}
