package com.prueba.thomas.order.dto;

import com.prueba.thomas.order.OrderState;

import jakarta.validation.constraints.NotNull;

public record StateRequest(@NotNull OrderState state) {
}
