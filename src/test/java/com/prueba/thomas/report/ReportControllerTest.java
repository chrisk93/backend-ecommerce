package com.prueba.thomas.report;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.prueba.thomas.common.exception.BusinessRuleException;
import com.prueba.thomas.product.dto.ProductResponse;
import com.prueba.thomas.report.dto.TopCustomerResponse;
import com.prueba.thomas.report.dto.TopProductResponse;

@WebMvcTest(ReportController.class)
class ReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReportService service;

    @Test
    void activeProductsReturns200() throws Exception {
        when(service.activeProducts()).thenReturn(List.of(new ProductResponse(1, "Camiseta básica", null,
                new BigDecimal("49900.00"), 40, null, true)));

        mockMvc.perform(get("/api/reports/active-products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idProduct").value(1))
                .andExpect(jsonPath("$[0].active").value(true));
    }

    @Test
    void topProductsUsesFiveByDefault() throws Exception {
        when(service.topProducts(5)).thenReturn(List.of(
                new TopProductResponse(6, "Medias deportivas (pack x3)", 14L, new BigDecimal("418600.00"))));

        mockMvc.perform(get("/api/reports/top-products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idProduct").value(6))
                .andExpect(jsonPath("$[0].name").value("Medias deportivas (pack x3)"))
                .andExpect(jsonPath("$[0].unitsSold").value(14))
                .andExpect(jsonPath("$[0].totalSold").value(418600.00));
        verify(service).topProducts(5);
    }

    @Test
    void topProductsPassesTheLimit() throws Exception {
        when(service.topProducts(10)).thenReturn(List.of());

        mockMvc.perform(get("/api/reports/top-products").param("limit", "10")).andExpect(status().isOk());
        verify(service).topProducts(10);
    }

    @Test
    void topCustomersUsesFiveByDefault() throws Exception {
        when(service.topCustomers(5)).thenReturn(List.of(new TopCustomerResponse(1, "Ana Pérez",
                "ana.perez@ejemplo.com", 13L, new BigDecimal("2500000.00"))));

        mockMvc.perform(get("/api/reports/top-customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idUser").value(1))
                .andExpect(jsonPath("$[0].email").value("ana.perez@ejemplo.com"))
                .andExpect(jsonPath("$[0].ordersCount").value(13))
                .andExpect(jsonPath("$[0].totalSpent").value(2500000.00));
        verify(service).topCustomers(5);
    }

    @Test
    void returns400WhenTheLimitIsOutOfRange() throws Exception {
        when(service.topProducts(51)).thenThrow(
                new BusinessRuleException("El parámetro limit debe estar entre 1 y 50; se recibió 51"));
        when(service.topCustomers(0)).thenThrow(
                new BusinessRuleException("El parámetro limit debe estar entre 1 y 50; se recibió 0"));

        mockMvc.perform(get("/api/reports/top-products").param("limit", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El parámetro limit debe estar entre 1 y 50; se recibió 51"));
        mockMvc.perform(get("/api/reports/top-customers").param("limit", "0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returns400WhenTheLimitIsNotNumeric() throws Exception {
        mockMvc.perform(get("/api/reports/top-products").param("limit", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mockMvc.perform(get("/api/reports/top-customers").param("limit", "abc"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
