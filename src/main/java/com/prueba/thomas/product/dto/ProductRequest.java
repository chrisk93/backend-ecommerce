package com.prueba.thomas.product.dto;

import java.math.BigDecimal;

import org.hibernate.validator.constraints.URL;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Datos de entrada para crear o actualizar un producto.
 * {@code active} es opcional: al crear, si no viene, el producto queda activo;
 * al actualizar, si no viene, se conserva el valor actual.
 */
public record ProductRequest(
        @NotBlank @Size(max = 150) String name,
        String description,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal price,
        @NotNull @PositiveOrZero Integer stock,
        @Size(max = 500) @URL String imageUrl,
        Boolean active) {
}
