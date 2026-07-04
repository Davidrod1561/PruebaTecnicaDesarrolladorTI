package com.prueba.polizas.exception;

/**
 * Credenciales de login incorrectas (se traduce a HTTP 401). El mensaje es
 * genérico a propósito: no revelar si el usuario existe o no.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Usuario o contraseña incorrectos");
    }
}
