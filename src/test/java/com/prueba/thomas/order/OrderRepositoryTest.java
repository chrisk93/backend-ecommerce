package com.prueba.thomas.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.prueba.thomas.product.Product;
import com.prueba.thomas.user.User;

import jakarta.persistence.PersistenceUnitUtil;

@DataJpaTest
class OrderRepositoryTest {

    @Autowired
    private OrderRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void findByIdLoadsUserDetailsAndProductsTogether() {
        entityManager.clear();

        Order order = repository.findById(1).orElseThrow();

        PersistenceUnitUtil util = entityManager.getEntityManager().getEntityManagerFactory().getPersistenceUnitUtil();
        assertThat(util.isLoaded(order, "user")).isTrue();
        assertThat(util.isLoaded(order, "details")).isTrue();
        assertThat(order.getDetails()).allSatisfy(detail -> assertThat(util.isLoaded(detail, "product")).isTrue());
    }

    @Test
    void readsASeededOrderWithAllItsData() {
        Order order = repository.findById(1).orElseThrow();

        assertThat(order.getUser().getName()).isEqualTo("Ana Pérez");
        assertThat(order.getDateOrder()).isEqualTo(LocalDateTime.of(2026, 1, 10, 9, 15));
        assertThat(order.getState()).isEqualTo(OrderState.SHIPPED);
        assertThat(order.getTotal()).isEqualByComparingTo("189500.00");
        assertThat(order.getDetails())
                .extracting(detail -> detail.getProduct().getName(), OrderDetail::getQuantity)
                .containsExactlyInAnyOrder(
                        tuple("Camiseta básica", 2),
                        tuple("Medias deportivas (pack x3)", 3));
        assertThat(order.getDetails()).extracting(OrderDetail::getUnitPrice)
                .usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactlyInAnyOrder(new BigDecimal("49900.00"), new BigDecimal("29900.00"));
    }

    @Test
    void everySeededOrderIsReadWithDetailsMatchingItsTotal() {
        List<Order> orders = repository.findAll();

        assertThat(orders).hasSize(15).allSatisfy(order -> {
            assertThat(order.getDetails()).isNotEmpty();
            BigDecimal sum = order.getDetails().stream()
                    .map(detail -> detail.getUnitPrice().multiply(BigDecimal.valueOf(detail.getQuantity())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            assertThat(order.getTotal()).isEqualByComparingTo(sum);
        });
    }

    @Test
    void searchWithoutFiltersReturnsAllOrdersPaged() {
        Page<Order> page = repository.search(null, null, PageRequest.of(0, 5, Sort.by("idOrder")));

        assertThat(page.getTotalElements()).isEqualTo(15);
        assertThat(page.getTotalPages()).isEqualTo(3);
        assertThat(page.getContent()).extracting(Order::getIdOrder).containsExactly(1, 2, 3, 4, 5);
    }

    @Test
    void searchFiltersByState() {
        assertThat(repository.search(null, OrderState.CANCELLED, PageRequest.of(0, 20)).getContent())
                .extracting(Order::getIdOrder).containsExactlyInAnyOrder(7, 12);
        assertThat(repository.search(null, OrderState.PENDING, PageRequest.of(0, 20)).getTotalElements()).isEqualTo(3);
    }

    @Test
    void searchFiltersByUserAndCombinesFilters() {
        assertThat(repository.search(1, null, PageRequest.of(0, 20)).getTotalElements()).isEqualTo(15);
        assertThat(repository.search(99, null, PageRequest.of(0, 20)).getTotalElements()).isZero();
        assertThat(repository.search(1, OrderState.PAID, PageRequest.of(0, 20)).getTotalElements()).isEqualTo(4);
        assertThat(repository.search(99, OrderState.PAID, PageRequest.of(0, 20)).getTotalElements()).isZero();
    }

    @Test
    void searchResultsGiveAccessToDetailsAndProducts() {
        Page<Order> page = repository.search(null, OrderState.CANCELLED, PageRequest.of(0, 20, Sort.by("idOrder")));

        Order cancelled = page.getContent().get(0);
        assertThat(cancelled.getUser().getEmail()).isEqualTo("ana.perez@ejemplo.com");
        assertThat(cancelled.getDetails()).singleElement()
                .satisfies(detail -> {
                    assertThat(detail.getProduct().getName()).isEqualTo("Chaqueta impermeable");
                    assertThat(detail.getQuantity()).isEqualTo(20);
                });
    }

    @Test
    void savesANewOrderWithItsDetailsInCascade() {
        Order order = new Order();
        order.setUser(entityManager.find(User.class, 1));
        order.setDateOrder(LocalDateTime.of(2026, 12, 6, 10, 0));
        order.setState(OrderState.PENDING);
        order.setTotal(new BigDecimal("99800.00"));
        OrderDetail detail = new OrderDetail();
        detail.setProduct(entityManager.find(Product.class, 1));
        detail.setQuantity(2);
        detail.setUnitPrice(new BigDecimal("49900.00"));
        order.addDetail(detail);

        Order saved = repository.saveAndFlush(order);
        entityManager.clear();

        assertThat(saved.getIdOrder()).isGreaterThan(15);
        Order found = repository.findById(saved.getIdOrder()).orElseThrow();
        assertThat(found.getDetails()).singleElement()
                .satisfies(d -> {
                    assertThat(d.getIdDetail()).isGreaterThan(34);
                    assertThat(d.getProduct().getIdProduct()).isEqualTo(1);
                });
    }

    @Test
    void deletingAnOrderDeletesItsDetails() {
        Order order = repository.findById(1).orElseThrow();

        repository.delete(order);
        repository.flush();

        assertThat(repository.findById(1)).isEmpty();
        assertThat(countDetailsOf(1)).isZero();
    }

    @Test
    void removingADetailFromTheOrderDeletesIt() {
        Order order = repository.findById(1).orElseThrow();

        order.getDetails().remove(0);
        repository.flush();

        assertThat(countDetailsOf(1)).isEqualTo(1);
    }

    private long countDetailsOf(int idOrder) {
        Number count = (Number) entityManager.getEntityManager()
                .createNativeQuery("SELECT COUNT(*) FROM detail_order WHERE id_order = ?1")
                .setParameter(1, idOrder)
                .getSingleResult();
        return count.longValue();
    }
}
