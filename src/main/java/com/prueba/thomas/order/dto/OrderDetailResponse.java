package com.prueba.thomas.order.dto;

import java.math.BigDecimal;

import com.prueba.thomas.order.OrderDetail;

public record OrderDetailResponse(
        Integer idDetail,
        Integer idProduct,
        String productName,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal subtotal) {

    public static OrderDetailResponse from(OrderDetail detail) {
        return new OrderDetailResponse(
                detail.getIdDetail(),
                detail.getProduct().getIdProduct(),
                detail.getProduct().getName(),
                detail.getQuantity(),
                detail.getUnitPrice(),
                detail.getUnitPrice().multiply(BigDecimal.valueOf(detail.getQuantity())));
    }
}
