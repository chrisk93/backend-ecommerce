package com.prueba.thomas.order.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OrderItemRequest(
        @NotNull Integer idProduct,
        @NotNull @Positive Integer quantity) {
}
