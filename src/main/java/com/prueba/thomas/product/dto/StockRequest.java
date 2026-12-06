package com.prueba.thomas.product.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Ajuste de inventario: una cantidad positiva es una entrada y una negativa, una salida.
 */
public record StockRequest(@NotNull Integer quantity) {
}
