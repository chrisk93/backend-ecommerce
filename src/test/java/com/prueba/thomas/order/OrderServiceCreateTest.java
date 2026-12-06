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
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class OrderServiceCreateTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private OrderService service;

    @Test
    void createsAPendingOrderWithPricesFromTheProductsAndTheTotal() {
        Product camiseta = product(1, "Camiseta básica", "49900.00", 40, true);
        Product jean = product(2, "Jean clásico", "129900.00", 25, true);
        givenUser();
        givenLockedProducts(camiseta, jean);
        givenSaveAssignsIds();
        LocalDateTime before = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);

        OrderResponse response = service.create(new OrderRequest(1, List.of(item(1, 2), item(2, 1))));

        assertThat(response.idOrder()).isEqualTo(16);
        assertThat(response.idUser()).isEqualTo(1);
        assertThat(response.userName()).isEqualTo("Ana Pérez");
        assertThat(response.state()).isEqualTo(OrderState.PENDING);
        assertThat(response.dateOrder()).isBetween(before, LocalDateTime.now());
        assertThat(response.dateOrder().getNano()).isZero();
        assertThat(response.total()).isEqualByComparingTo("229700.00"); // 2 x 49900 + 1 x 129900
        assertThat(response.details())
                .extracting(OrderDetailResponse::idProduct, OrderDetailResponse::quantity)
                .containsExactly(tuple(1, 2), tuple(2, 1));
        assertThat(response.details().get(0).unitPrice()).isEqualByComparingTo("49900.00");
        assertThat(response.details().get(0).subtotal()).isEqualByComparingTo("99800.00");
        assertThat(response.details().get(1).productName()).isEqualTo("Jean clásico");
    }

    @Test
    void deductsTheStockOfEachProduct() {
        Product camiseta = product(1, "Camiseta básica", "49900.00", 40, true);
        Product jean = product(2, "Jean clásico", "129900.00", 25, true);
        givenUser();
        givenLockedProducts(camiseta, jean);
        givenSaveAssignsIds();

        service.create(new OrderRequest(1, List.of(item(1, 2), item(2, 1))));

        assertThat(camiseta.getStock()).isEqualTo(38);
        assertThat(jean.getStock()).isEqualTo(24);
    }

    @Test
    void allowsUsingAllTheAvailableStock() {
        Product camiseta = product(1, "Camiseta básica", "49900.00", 3, true);
        givenUser();
        givenLockedProducts(camiseta);
        givenSaveAssignsIds();

        service.create(new OrderRequest(1, List.of(item(1, 3))));

        assertThat(camiseta.getStock()).isZero();
    }

    @Test
    @SuppressWarnings("unchecked")
    void groupsRepeatedProductsSummingTheirQuantities() {
        Product camiseta = product(1, "Camiseta básica", "49900.00", 40, true);
        Product jean = product(2, "Jean clásico", "129900.00", 25, true);
        givenUser();
        givenLockedProducts(camiseta, jean);
        givenSaveAssignsIds();

        OrderResponse response = service.create(new OrderRequest(1, List.of(item(1, 2), item(2, 1), item(1, 3))));

        assertThat(response.details())
                .extracting(OrderDetailResponse::idProduct, OrderDetailResponse::quantity)
                .containsExactly(tuple(1, 5), tuple(2, 1));
        assertThat(response.total()).isEqualByComparingTo("379400.00"); // 5 x 49900 + 1 x 129900
        assertThat(camiseta.getStock()).isEqualTo(35);

        ArgumentCaptor<Collection<Integer>> ids = ArgumentCaptor.forClass(Collection.class);
        verify(productRepository).findAllByIdProductIn(ids.capture());
        assertThat(ids.getValue()).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void savesTheOrderWithItsDetailsLinked() {
        givenUser();
        givenLockedProducts(product(1, "Camiseta básica", "49900.00", 40, true));
        givenSaveAssignsIds();

        service.create(new OrderRequest(1, List.of(item(1, 2))));

        ArgumentCaptor<Order> saved = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(saved.capture());
        assertThat(saved.getValue().getDetails()).singleElement()
                .satisfies(detail -> assertThat(detail.getOrder()).isSameAs(saved.getValue()));
    }

    @Test
    void failsWhenTheUserDoesNotExist() {
        when(userRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new OrderRequest(99, List.of(item(1, 1)))))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("El usuario 99 no existe");
        verifyNoInteractions(productRepository, orderRepository);
    }

    @Test
    void failsWhenThereAreNoItems() {
        givenUser();

        assertThatThrownBy(() -> service.create(new OrderRequest(1, List.of())))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("La orden debe tener al menos un ítem");
        assertThatThrownBy(() -> service.create(new OrderRequest(1, null)))
                .isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(productRepository, orderRepository);
    }

    @Test
    void failsWhenAProductDoesNotExistWithoutChangingAnyStock() {
        Product camiseta = product(1, "Camiseta básica", "49900.00", 40, true);
        givenUser();
        givenLockedProducts(camiseta);

        assertThatThrownBy(() -> service.create(new OrderRequest(1, List.of(item(1, 2), item(99, 1)))))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("El producto 99 no existe");
        assertThat(camiseta.getStock()).isEqualTo(40);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void failsWhenAProductIsInactive() {
        Product camiseta = product(1, "Camiseta básica", "49900.00", 40, true);
        Product gafas = product(12, "Gafas de sol clásicas", "99900.00", 5, false);
        givenUser();
        givenLockedProducts(camiseta, gafas);

        assertThatThrownBy(() -> service.create(new OrderRequest(1, List.of(item(1, 1), item(12, 1)))))
                .isInstanceOf(ConflictException.class)
                .hasMessage("El producto 12 no está activo");
        assertThat(camiseta.getStock()).isEqualTo(40);
        assertThat(gafas.getStock()).isEqualTo(5);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void failsWhenTheStockIsInsufficientWithoutChangingAnyStock() {
        Product camiseta = product(1, "Camiseta básica", "49900.00", 40, true);
        Product chaqueta = product(3, "Chaqueta impermeable", "259900.00", 1, true);
        givenUser();
        givenLockedProducts(camiseta, chaqueta);

        assertThatThrownBy(() -> service.create(new OrderRequest(1, List.of(item(1, 2), item(3, 2)))))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessage("El producto 3 tiene 1 unidades disponibles y se solicitaron 2");
        assertThat(camiseta.getStock()).isEqualTo(40);
        assertThat(chaqueta.getStock()).isEqualTo(1);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checksTheStockAgainstTheGroupedQuantity() {
        Product chaqueta = product(3, "Chaqueta impermeable", "259900.00", 3, true);
        givenUser();
        givenLockedProducts(chaqueta);

        assertThatThrownBy(() -> service.create(new OrderRequest(1, List.of(item(3, 2), item(3, 2)))))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("se solicitaron 4");
        assertThat(chaqueta.getStock()).isEqualTo(3);
    }

    private void givenUser() {
        User user = new User();
        user.setIdUser(1);
        user.setName("Ana Pérez");
        when(userRepository.findById(1)).thenReturn(Optional.of(user));
    }

    private void givenLockedProducts(Product... products) {
        when(productRepository.findAllByIdProductIn(anyCollection())).thenReturn(List.of(products));
    }

    private void givenSaveAssignsIds() {
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setIdOrder(16);
            int id = 35;
            for (OrderDetail detail : order.getDetails()) {
                detail.setIdDetail(id++);
            }
            return order;
        });
    }

    private static OrderItemRequest item(int idProduct, int quantity) {
        return new OrderItemRequest(idProduct, quantity);
    }

    private static Product product(int id, String name, String price, int stock, boolean active) {
        Product product = new Product();
        product.setIdProduct(id);
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStock(stock);
        product.setActive(active);
        return product;
    }
}
