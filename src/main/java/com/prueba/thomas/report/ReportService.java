package com.prueba.thomas.report;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.prueba.thomas.common.exception.BusinessRuleException;
import com.prueba.thomas.order.OrderRepository;
import com.prueba.thomas.product.ProductRepository;
import com.prueba.thomas.product.ProductSpecifications;
import com.prueba.thomas.product.dto.ProductResponse;
import com.prueba.thomas.report.dto.TopCustomerResponse;
import com.prueba.thomas.report.dto.TopProductResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    static final int MIN_LIMIT = 1;
    static final int MAX_LIMIT = 50;

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    public List<ProductResponse> activeProducts() {
        return productRepository.findAll(ProductSpecifications.isActive(true), Sort.by("idProduct")).stream()
                .map(ProductResponse::from)
                .toList();
    }

    public List<TopProductResponse> topProducts(int limit) {
        return orderRepository.findTopSelling(firstResults(limit));
    }

    public List<TopCustomerResponse> topCustomers(int limit) {
        return orderRepository.findTopCustomers(firstResults(limit));
    }

    private static PageRequest firstResults(int limit) {
        if (limit < MIN_LIMIT || limit > MAX_LIMIT) {
            throw new BusinessRuleException(
                    "El parámetro limit debe estar entre " + MIN_LIMIT + " y " + MAX_LIMIT + "; se recibió " + limit);
        }
        return PageRequest.of(0, limit);
    }
}
