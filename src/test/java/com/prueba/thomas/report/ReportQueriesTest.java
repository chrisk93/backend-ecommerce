package com.prueba.thomas.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.PageRequest;

import com.prueba.thomas.order.Order;
import com.prueba.thomas.order.OrderRepository;
import com.prueba.thomas.order.OrderState;
import com.prueba.thomas.product.Product;
import com.prueba.thomas.product.ProductRepository;
import com.prueba.thomas.product.ProductSpecifications;
import com.prueba.thomas.report.dto.TopCustomerResponse;
import com.prueba.thomas.report.dto.TopProductResponse;
import com.prueba.thomas.user.User;

@DataJpaTest
class ReportQueriesTest {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private TestEntityManager entityManager;

    // ---------------------------------------------------------------- productos activos

    @Test
    void activeProductsAreTheTenActiveOnesOfTheSeed() {
        List<Product> active = productRepository.findAll(ProductSpecifications.isActive(true));

        assertThat(active).hasSize(10).allMatch(Product::isActive);
        assertThat(active).extracting(Product::getIdProduct).doesNotContain(11, 12);
    }

    // ---------------------------------------------------------------- top productos

    @Test
    void topSellingReturnsTheFiveProductsWithMostUnitsSold() {
        List<TopProductResponse> top = orderRepository.findTopSelling(PageRequest.of(0, 5));

        assertThat(top)
                .extracting(TopProductResponse::idProduct, TopProductResponse::name, TopProductResponse::unitsSold)
                .containsExactly(
                        tuple(6, "Medias deportivas (pack x3)", 14L),
                        tuple(1, "Camiseta básica", 11L),
                        tuple(5, "Gorra bordada", 9L),
                        tuple(4, "Zapatillas deportivas", 7L),
                        tuple(2, "Jean clásico", 5L));
        assertThat(top.get(0).totalSold()).isEqualByComparingTo("418600.00"); // 14 x 29900
        assertThat(top.get(3).totalSold()).isEqualByComparingTo("1539300.00"); // 7 x 219900
    }

    @Test
    void topSellingBreaksTiesByTheAmountSold() {
        List<TopProductResponse> all = orderRepository.findTopSelling(PageRequest.of(0, 50));

        // Bermuda y Correa empatan con 2 unidades; Chaqueta, Morral, Buzo y Gafas con 1.
        assertThat(all).extracting(TopProductResponse::idProduct)
                .containsExactly(6, 1, 5, 4, 2, 8, 9, 3, 10, 7, 12);
        assertThat(all.get(5).totalSold()).isEqualByComparingTo("179800.00"); // Bermuda 2 x 89900
        assertThat(all.get(6).totalSold()).isEqualByComparingTo("139800.00"); // Correa 2 x 69900
    }

    @Test
    void topSellingDoesNotCountCancelledOrders() {
        List<TopProductResponse> all = orderRepository.findTopSelling(PageRequest.of(0, 50));

        // La chaqueta tiene 20 unidades en la orden 7 (cancelada) y 1 en la orden 15 (pendiente).
        assertThat(all).filteredOn(p -> p.idProduct() == 3).singleElement()
                .satisfies(p -> {
                    assertThat(p.unitsSold()).isEqualTo(1L);
                    assertThat(p.totalSold()).isEqualByComparingTo("259900.00");
                });
        // El buzo tiene 1 unidad en la orden 6 y 2 en la orden 12 (cancelada).
        assertThat(all).filteredOn(p -> p.idProduct() == 7).singleElement()
                .extracting(TopProductResponse::unitsSold).isEqualTo(1L);
    }

    @Test
    void topSellingRespectsTheLimit() {
        assertThat(orderRepository.findTopSelling(PageRequest.of(0, 3)))
                .extracting(TopProductResponse::idProduct).containsExactly(6, 1, 5);
    }

    // ---------------------------------------------------------------- top clientes

    @Test
    void topCustomersCountsOnlyNonCancelledOrdersOfTheSeedUser() {
        List<TopCustomerResponse> top = orderRepository.findTopCustomers(PageRequest.of(0, 5));

        assertThat(top).singleElement().satisfies(c -> {
            assertThat(c.idUser()).isEqualTo(1);
            assertThat(c.name()).isEqualTo("Ana Pérez");
            assertThat(c.email()).isEqualTo("ana.perez@ejemplo.com");
            assertThat(c.ordersCount()).isEqualTo(13L); // 15 órdenes menos 2 canceladas
        });
        assertThat(top.get(0).totalSpent()).isEqualByComparingTo(nonCancelledTotalOfUser(1));
    }

    @Test
    void topCustomersOrdersByNumberOfOrdersAndBreaksTiesByAmountSpent() {
        User bruno = user("Bruno Díaz", "bruno@ejemplo.com");
        User carla = user("Carla Ruiz", "carla@ejemplo.com");
        User dario = user("Darío Gómez", "dario@ejemplo.com");
        order(bruno, OrderState.PAID, "100000.00");
        order(bruno, OrderState.SHIPPED, "50000.00");
        order(carla, OrderState.PENDING, "200000.00");
        order(carla, OrderState.PAID, "10000.00");
        order(dario, OrderState.PAID, "900000.00");
        entityManager.flush();

        List<TopCustomerResponse> top = orderRepository.findTopCustomers(PageRequest.of(0, 5));

        // Bruno y Carla empatan con 2 órdenes; Carla gastó más.
        assertThat(top)
                .extracting(TopCustomerResponse::name, TopCustomerResponse::ordersCount)
                .containsExactly(
                        tuple("Ana Pérez", 13L),
                        tuple("Carla Ruiz", 2L),
                        tuple("Bruno Díaz", 2L),
                        tuple("Darío Gómez", 1L));
        assertThat(top.get(1).totalSpent()).isEqualByComparingTo("210000.00");
        assertThat(top.get(2).totalSpent()).isEqualByComparingTo("150000.00");
    }

    @Test
    void topCustomersDoesNotCountCancelledOrders() {
        User bruno = user("Bruno Díaz", "bruno@ejemplo.com");
        User elena = user("Elena Mora", "elena@ejemplo.com");
        User fabio = user("Fabio León", "fabio@ejemplo.com");
        order(bruno, OrderState.PAID, "10000.00");
        order(elena, OrderState.CANCELLED, "500000.00");
        order(elena, OrderState.CANCELLED, "500000.00");
        order(elena, OrderState.PENDING, "5000.00");
        order(fabio, OrderState.CANCELLED, "80000.00");
        entityManager.flush();

        List<TopCustomerResponse> top = orderRepository.findTopCustomers(PageRequest.of(0, 5));

        // Elena tiene 3 órdenes, pero solo 1 cuenta; Fabio solo tiene canceladas y no aparece.
        assertThat(top).extracting(TopCustomerResponse::name)
                .containsExactly("Ana Pérez", "Bruno Díaz", "Elena Mora");
        assertThat(top.get(2).ordersCount()).isEqualTo(1L);
        assertThat(top.get(2).totalSpent()).isEqualByComparingTo("5000.00");
    }

    @Test
    void topCustomersRespectsTheLimit() {
        order(user("Bruno Díaz", "bruno@ejemplo.com"), OrderState.PAID, "10000.00");
        order(user("Carla Ruiz", "carla@ejemplo.com"), OrderState.PAID, "20000.00");
        entityManager.flush();

        assertThat(orderRepository.findTopCustomers(PageRequest.of(0, 2)))
                .extracting(TopCustomerResponse::name).containsExactly("Ana Pérez", "Carla Ruiz");
    }

    // ---------------------------------------------------------------- utilidades

    private BigDecimal nonCancelledTotalOfUser(int idUser) {
        return entityManager.getEntityManager().createQuery("""
                SELECT SUM(o.total) FROM PurchaseOrder o
                WHERE o.user.idUser = :idUser AND o.state <> com.prueba.thomas.order.OrderState.CANCELLED
                """, BigDecimal.class)
                .setParameter("idUser", idUser)
                .getSingleResult();
    }

    private User user(String name, String email) {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword("$2a$10$hash");
        return entityManager.persist(user);
    }

    private void order(User user, OrderState state, String total) {
        Order order = new Order();
        order.setUser(user);
        order.setDateOrder(LocalDateTime.of(2026, 11, 1, 10, 0));
        order.setState(state);
        order.setTotal(new BigDecimal(total));
        entityManager.persist(order);
    }
}
