package com.prueba.thomas.report;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.prueba.thomas.product.dto.ProductResponse;
import com.prueba.thomas.report.dto.TopCustomerResponse;
import com.prueba.thomas.report.dto.TopProductResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private static final String DEFAULT_LIMIT = "5";

    private final ReportService service;

    @GetMapping("/active-products")
    public List<ProductResponse> activeProducts() {
        return service.activeProducts();
    }

    @GetMapping("/top-products")
    public List<TopProductResponse> topProducts(@RequestParam(defaultValue = DEFAULT_LIMIT) int limit) {
        return service.topProducts(limit);
    }

    @GetMapping("/top-customers")
    public List<TopCustomerResponse> topCustomers(@RequestParam(defaultValue = DEFAULT_LIMIT) int limit) {
        return service.topCustomers(limit);
    }
}
