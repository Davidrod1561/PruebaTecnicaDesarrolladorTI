package com.prueba.polizas.exception;

/**
 * Violación de una regla de negocio (se traduce a HTTP 409).
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
