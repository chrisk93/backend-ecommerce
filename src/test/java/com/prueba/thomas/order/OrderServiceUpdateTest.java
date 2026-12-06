package com.prueba.thomas.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.prueba.thomas.common.dto.PageResponse;
import com.prueba.thomas.common.exception.BusinessRuleException;
import com.prueba.thomas.common.exception.ConflictException;
import com.prueba.thomas.common.exception.InsufficientStockException;
import com.prueba.thomas.common.exception.ResourceNotFoundException;
import com.prueba.thomas.order.dto.OrderDetailResponse;
import com.prueba.thomas.order.dto.OrderItemRequest;
import com.prueba.thomas.order.dto.OrderRequest;
import com.prueba.thomas.order.dto.OrderResponse;
import com.prueba.thomas.product.Product;
import com.prueba.thomas.product.ProductRepository;
import com.prueba.thomas.user.User;
import com.prueba.thomas.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class OrderServiceUpdateTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private OrderService service;

    private Product camiseta;
    private Product jean;
    private Product chaqueta;

    @BeforeEach
    void setUp() {
        camiseta = product(1, "Camiseta básica", "49900.00", 40);
        jean = product(2, "Jean clásico", "129900.00", 25);
        chaqueta = product(3, "Chaqueta impermeable", "259900.00", 1);
    }

    // ---------------------------------------------------------------- consultar y listar

    @Test
    void findByIdReturnsTheOrder() {
        givenOrder(order(OrderState.PAID, detail(camiseta, 2)));

        OrderResponse response = service.findById(16);

        assertThat(response.idOrder()).isEqualTo(16);
        assertThat(response.state()).isEqualTo(OrderState.PAID);
        assertThat(response.details()).singleElement().extracting(OrderDetailResponse::quantity).isEqualTo(2);
    }

    @Test
    void findByIdFailsWhenTheOrderDoesNotExist() {
        when(orderRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(99))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("La orden 99 no existe");
    }

    @Test
    void findAllPassesTheFiltersAndMapsThePage() {
        Pageable pageable = PageRequest.of(0, 20);
        when(orderRepository.search(1, OrderState.PENDING, pageable))
                .thenReturn(new PageImpl<>(List.of(order(OrderState.PENDING, detail(camiseta, 2))), pageable, 1));

        PageResponse<OrderResponse> page = service.findAll(1, OrderState.PENDING, pageable);

        assertThat(page.content()).extracting(OrderResponse::idOrder).containsExactly(16);
        assertThat(page.totalElements()).isEqualTo(1);
    }

    // ---------------------------------------------------------------- actualizar ítems

    @Test
    void updateReplacesTheItemsRestoresTheOldStockAndDeductsTheNew() {
        Order order = order(OrderState.PENDING, detail(camiseta, 2));
        givenOrder(order);
        givenLockedProducts(camiseta, jean);

        OrderResponse response = service.update(16, new OrderRequest(1, List.of(item(2, 3))));

        assertThat(camiseta.getStock()).isEqualTo(42);
        assertThat(jean.getStock()).isEqualTo(22);
        assertThat(order.getDetails()).singleElement()
                .satisfies(d -> assertThat(d.getProduct()).isSameAs(jean));
        assertThat(response.total()).isEqualByComparingTo("389700.00"); // 3 x 129900
        assertThat(response.details())
                .extracting(OrderDetailResponse::idProduct, OrderDetailResponse::quantity)
                .containsExactly(tuple(2, 3));
        verify(orderRepository).flush();
    }

    @Test
    void updateCountsTheStockReleasedByTheOrderAsAvailable() {
        Order order = order(OrderState.PENDING, detail(chaqueta, 2));
        givenOrder(order);
        givenLockedProducts(chaqueta);

        service.update(16, new OrderRequest(1, List.of(item(3, 3))));

        assertThat(chaqueta.getStock()).isZero();
        assertThat(order.getTotal()).isEqualByComparingTo("779700.00"); // 3 x 259900
    }

    @Test
    void updateFailsWithInsufficientStockWithoutChangingAnything() {
        Order order = order(OrderState.PENDING, detail(camiseta, 2));
        givenOrder(order);
        givenLockedProducts(camiseta, chaqueta);

        assertThatThrownBy(() -> service.update(16, new OrderRequest(1, List.of(item(3, 2)))))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessage("El producto 3 tiene 1 unidades disponibles y se solicitaron 2");
        assertThat(camiseta.getStock()).isEqualTo(40);
        assertThat(chaqueta.getStock()).isEqualTo(1);
        assertThat(order.getDetails()).singleElement().satisfies(d -> assertThat(d.getProduct()).isSameAs(camiseta));
        assertThat(order.getTotal()).isEqualByComparingTo("99800.00");
    }

    @Test
    void updateAppliesTheSameProductValidationsAsCreate() {
        Product gafas = product(12, "Gafas de sol clásicas", "99900.00", 5);
        gafas.setActive(false);
        givenOrder(order(OrderState.PENDING, detail(camiseta, 2)));
        givenLockedProducts(camiseta, gafas);

        assertThatThrownBy(() -> service.update(16, new OrderRequest(1, List.of(item(12, 1)))))
                .isInstanceOf(ConflictException.class)
                .hasMessage("El producto 12 no está activo");
        assertThatThrownBy(() -> service.update(16, new OrderRequest(1, List.of(item(99, 1)))))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("El producto 99 no existe");
        assertThatThrownBy(() -> service.update(16, new OrderRequest(1, List.of())))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(camiseta.getStock()).isEqualTo(40);
    }

    @ParameterizedTest
    @EnumSource(value = OrderState.class, names = {"PAID", "SHIPPED", "CANCELLED"})
    void updateIsOnlyAllowedForPendingOrders(OrderState state) {
        givenOrder(order(state, detail(camiseta, 2)));

        assertThatThrownBy(() -> service.update(16, new OrderRequest(1, List.of(item(1, 1)))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("PENDING")
                .hasMessageContaining(state.name());
        assertThat(camiseta.getStock()).isEqualTo(40);
        verifyNoInteractions(productRepository);
    }

    @Test
    void updateRejectsChangingTheUser() {
        givenOrder(order(OrderState.PENDING, detail(camiseta, 2)));

        assertThatThrownBy(() -> service.update(16, new OrderRequest(2, List.of(item(1, 1)))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("No se puede cambiar el usuario de la orden 16");
        assertThat(camiseta.getStock()).isEqualTo(40);
        verifyNoInteractions(productRepository);
    }

    @Test
    void updateFailsWhenTheOrderDoesNotExist() {
        when(orderRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(99, new OrderRequest(1, List.of(item(1, 1)))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---------------------------------------------------------------- cambiar estado

    @Test
    void payingAPendingOrderDoesNotChangeTheStock() {
        Order order = order(OrderState.PENDING, detail(camiseta, 2));
        givenOrder(order);

        OrderResponse response = service.changeState(16, OrderState.PAID);

        assertThat(response.state()).isEqualTo(OrderState.PAID);
        assertThat(order.getState()).isEqualTo(OrderState.PAID);
        assertThat(camiseta.getStock()).isEqualTo(40);
        verifyNoInteractions(productRepository);
    }

    @Test
    void shippingAPaidOrderDoesNotChangeTheStock() {
        Order order = order(OrderState.PAID, detail(camiseta, 2));
        givenOrder(order);

        service.changeState(16, OrderState.SHIPPED);

        assertThat(order.getState()).isEqualTo(OrderState.SHIPPED);
        assertThat(camiseta.getStock()).isEqualTo(40);
    }

    @ParameterizedTest
    @EnumSource(value = OrderState.class, names = {"PENDING", "PAID"})
    void cancellingRestoresTheStockOfEveryItem(OrderState from) {
        Order order = order(from, detail(camiseta, 2), detail(jean, 1));
        givenOrder(order);
        givenLockedProducts(camiseta, jean);

        service.changeState(16, OrderState.CANCELLED);

        assertThat(order.getState()).isEqualTo(OrderState.CANCELLED);
        assertThat(camiseta.getStock()).isEqualTo(42);
        assertThat(jean.getStock()).isEqualTo(26);
    }

    @Test
    void rejectsTransitionsThatAreNotAllowed() {
        Order shipped = order(OrderState.SHIPPED, detail(camiseta, 2));
        givenOrder(shipped);

        assertThatThrownBy(() -> service.changeState(16, OrderState.CANCELLED))
                .isInstanceOf(ConflictException.class)
                .hasMessage("No se puede pasar la orden 16 de SHIPPED a CANCELLED");
        assertThat(shipped.getState()).isEqualTo(OrderState.SHIPPED);
        assertThat(camiseta.getStock()).isEqualTo(40);
    }

    @Test
    void rejectsLeavingACancelledOrderOrRepeatingTheState() {
        givenOrder(order(OrderState.CANCELLED, detail(camiseta, 2)));

        assertThatThrownBy(() -> service.changeState(16, OrderState.PAID)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.changeState(16, OrderState.CANCELLED)).isInstanceOf(ConflictException.class);
        assertThat(camiseta.getStock()).isEqualTo(40);
    }

    @Test
    void changeStateFailsWhenTheOrderDoesNotExist() {
        when(orderRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.changeState(99, OrderState.PAID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---------------------------------------------------------------- eliminar

    @Test
    void deletingAPendingOrderRestoresTheStock() {
        Order order = order(OrderState.PENDING, detail(camiseta, 2));
        givenOrder(order);
        givenLockedProducts(camiseta);

        service.delete(16);

        assertThat(camiseta.getStock()).isEqualTo(42);
        verify(orderRepository).delete(order);
    }

    @Test
    void deletingACancelledOrderDoesNotRestoreTheStockAgain() {
        Order order = order(OrderState.CANCELLED, detail(camiseta, 2));
        givenOrder(order);

        service.delete(16);

        assertThat(camiseta.getStock()).isEqualTo(40);
        verify(orderRepository).delete(order);
        verifyNoInteractions(productRepository);
    }

    @ParameterizedTest
    @EnumSource(value = OrderState.class, names = {"PAID", "SHIPPED"})
    void deletingAPaidOrShippedOrderIsNotAllowed(OrderState state) {
        givenOrder(order(state, detail(camiseta, 2)));

        assertThatThrownBy(() -> service.delete(16))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining(state.name());
        assertThat(camiseta.getStock()).isEqualTo(40);
        verify(orderRepository, never()).delete(any(Order.class));
    }

    @Test
    void deleteFailsWhenTheOrderDoesNotExist() {
        when(orderRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99)).isInstanceOf(ResourceNotFoundException.class);
        verify(orderRepository, never()).delete(any(Order.class));
    }

    // ---------------------------------------------------------------- utilidades

    private void givenOrder(Order order) {
        when(orderRepository.findById(16)).thenReturn(Optional.of(order));
    }

    private void givenLockedProducts(Product... products) {
        when(productRepository.findAllByIdProductIn(anyCollection())).thenReturn(List.of(products));
    }

    private static Order order(OrderState state, OrderDetail... details) {
        User user = new User();
        user.setIdUser(1);
        user.setName("Ana Pérez");

        Order order = new Order();
        order.setIdOrder(16);
        order.setUser(user);
        order.setDateOrder(LocalDateTime.of(2026, 12, 6, 10, 0));
        order.setState(state);
        BigDecimal total = BigDecimal.ZERO;
        for (OrderDetail detail : details) {
            order.addDetail(detail);
            total = total.add(detail.getUnitPrice().multiply(BigDecimal.valueOf(detail.getQuantity())));
        }
        order.setTotal(total);
        return order;
    }

    private static OrderDetail detail(Product product, int quantity) {
        OrderDetail detail = new OrderDetail();
        detail.setProduct(product);
        detail.setQuantity(quantity);
        detail.setUnitPrice(product.getPrice());
        return detail;
    }

    private static OrderItemRequest item(int idProduct, int quantity) {
        return new OrderItemRequest(idProduct, quantity);
    }

    private static Product product(int id, String name, String price, int stock) {
        Product product = new Product();
        product.setIdProduct(id);
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStock(stock);
        product.setActive(true);
        return product;
    }
}
