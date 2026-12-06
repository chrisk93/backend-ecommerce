package com.prueba.thomas.product.dto;

import java.math.BigDecimal;

import com.prueba.thomas.product.Product;

public record ProductResponse(
        Integer idProduct,
        String name,
        String description,
        BigDecimal price,
        Integer stock,
        String imageUrl,
        boolean active) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getIdProduct(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getStock(),
                product.getImageUrl(),
                product.isActive());
    }
}
