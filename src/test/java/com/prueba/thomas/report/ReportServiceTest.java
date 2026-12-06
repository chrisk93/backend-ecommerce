package com.prueba.thomas.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import com.prueba.thomas.common.exception.BusinessRuleException;
import com.prueba.thomas.order.OrderRepository;
import com.prueba.thomas.product.Product;
import com.prueba.thomas.product.ProductRepository;
import com.prueba.thomas.product.dto.ProductResponse;
import com.prueba.thomas.report.dto.TopCustomerResponse;
import com.prueba.thomas.report.dto.TopProductResponse;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private ReportService service;

    @Test
    @SuppressWarnings("unchecked")
    void activeProductsMapsTheActiveProductsSortedById() {
        Product camiseta = new Product();
        camiseta.setIdProduct(1);
        camiseta.setName("Camiseta básica");
        camiseta.setPrice(new BigDecimal("49900.00"));
        camiseta.setStock(40);
        when(productRepository.findAll(any(Specification.class), eq(Sort.by("idProduct"))))
                .thenReturn(List.of(camiseta));

        List<ProductResponse> active = service.activeProducts();

        assertThat(active).extracting(ProductResponse::idProduct, ProductResponse::active)
                .containsExactly(tuple(1, true));
    }

    @Test
    void topProductsAsksTheRepositoryForTheFirstNResults() {
        List<TopProductResponse> top = List.of(
                new TopProductResponse(6, "Medias deportivas (pack x3)", 14L, new BigDecimal("418600.00")));
        when(orderRepository.findTopSelling(PageRequest.of(0, 5))).thenReturn(top);

        assertThat(service.topProducts(5)).isEqualTo(top);
    }

    @Test
    void topCustomersAsksTheRepositoryForTheFirstNResults() {
        List<TopCustomerResponse> top = List.of(
                new TopCustomerResponse(1, "Ana Pérez", "ana.perez@ejemplo.com", 13L, new BigDecimal("1000.00")));
        when(orderRepository.findTopCustomers(PageRequest.of(0, 3))).thenReturn(top);

        assertThat(service.topCustomers(3)).isEqualTo(top);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 50})
    void acceptsTheLimitsOfTheRange(int limit) {
        service.topProducts(limit);
        service.topCustomers(limit);

        verify(orderRepository).findTopSelling(PageRequest.of(0, limit));
        verify(orderRepository).findTopCustomers(PageRequest.of(0, limit));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 51})
    void rejectsALimitOutOfRange(int limit) {
        assertThatThrownBy(() -> service.topProducts(limit))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("El parámetro limit debe estar entre 1 y 50; se recibió " + limit);
        assertThatThrownBy(() -> service.topCustomers(limit))
                .isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(orderRepository);
    }
}
