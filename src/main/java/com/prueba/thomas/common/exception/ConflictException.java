package com.prueba.thomas.common.exception;

/**
 * La operación entra en conflicto con el estado actual de los datos (HTTP 409).
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
