package com.prueba.thomas.report.dto;

import java.math.BigDecimal;

public record TopCustomerResponse(Integer idUser, String name, String email, Long ordersCount,
        BigDecimal totalSpent) {
}
