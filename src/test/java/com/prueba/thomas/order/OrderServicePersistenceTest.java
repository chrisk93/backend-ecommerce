package com.prueba.thomas.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.prueba.thomas.order.dto.OrderDetailResponse;
import com.prueba.thomas.order.dto.OrderItemRequest;
import com.prueba.thomas.order.dto.OrderRequest;
import com.prueba.thomas.order.dto.OrderResponse;

@DataJpaTest
@Import(OrderService.class)
class OrderServicePersistenceTest {

    @Autowired
    private OrderService service;

    @Test
    void createReturnsTheGeneratedIdsOfTheOrderAndItsDetails() {
        OrderResponse created = service.create(new OrderRequest(1, List.of(new OrderItemRequest(1, 2))));

        assertThat(created.idOrder()).isNotNull();
        assertThat(created.details()).extracting(OrderDetailResponse::idDetail).doesNotContainNull();
    }

    @Test
    void updateReturnsTheGeneratedIdsOfTheNewDetails() {
        OrderResponse updated = service.update(13, new OrderRequest(1, List.of(
                new OrderItemRequest(2, 1), new OrderItemRequest(5, 1))));

        assertThat(updated.details()).hasSize(2)
                .extracting(OrderDetailResponse::idDetail).doesNotContainNull();
    }
}
