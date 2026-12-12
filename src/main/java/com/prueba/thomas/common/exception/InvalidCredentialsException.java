package com.prueba.thomas.common.exception;

/**
 * El email o la contraseña enviados en el login no son válidos (HTTP 401).
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
