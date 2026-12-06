package com.prueba.thomas.common.exception;

/**
 * El stock disponible no alcanza para la operación (HTTP 409).
 */
public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(String message) {
        super(message);
    }
}
