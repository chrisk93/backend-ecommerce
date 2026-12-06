package com.prueba.thomas.report.dto;

import java.math.BigDecimal;

public record TopProductResponse(Integer idProduct, String name, Long unitsSold, BigDecimal totalSold) {
}
