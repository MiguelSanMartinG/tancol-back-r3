package com.main.tancol.common.exceptions.exeption;

/**
 * El rol del usuario no tiene el permiso de la acción (registrar, editar o eliminar) en el módulo.
 * Se responde con 403 y el mensaje tal cual, que el front muestra al usuario.
 */
public class PermisoDenegadoException extends RuntimeException {
    public PermisoDenegadoException(String message) {
        super(message);
    }
}
