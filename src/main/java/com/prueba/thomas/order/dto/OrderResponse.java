package com.prueba.thomas.order.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.prueba.thomas.order.Order;
import com.prueba.thomas.order.OrderState;

public record OrderResponse(
        Integer idOrder,
        Integer idUser,
        String userName,
        LocalDateTime dateOrder,
        OrderState state,
        BigDecimal total,
        List<OrderDetailResponse> details) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getIdOrder(),
                order.getUser().getIdUser(),
                order.getUser().getName(),
                order.getDateOrder(),
                order.getState(),
                order.getTotal(),
                order.getDetails().stream().map(OrderDetailResponse::from).toList());
    }
}
