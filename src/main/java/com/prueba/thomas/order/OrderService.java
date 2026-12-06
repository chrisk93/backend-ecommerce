package com.prueba.thomas.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.prueba.thomas.common.dto.PageResponse;
import com.prueba.thomas.common.exception.BusinessRuleException;
import com.prueba.thomas.common.exception.ConflictException;
import com.prueba.thomas.common.exception.InsufficientStockException;
import com.prueba.thomas.common.exception.ResourceNotFoundException;
import com.prueba.thomas.order.dto.OrderItemRequest;
import com.prueba.thomas.order.dto.OrderRequest;
import com.prueba.thomas.order.dto.OrderResponse;
import com.prueba.thomas.product.Product;
import com.prueba.thomas.product.ProductRepository;
import com.prueba.thomas.user.User;
import com.prueba.thomas.user.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    public PageResponse<OrderResponse> findAll(Integer idUser, OrderState state, Pageable pageable) {
        return PageResponse.from(orderRepository.search(idUser, state, pageable).map(OrderResponse::from));
    }

    public OrderResponse findById(Integer id) {
        return OrderResponse.from(getOrder(id));
    }

    @Transactional
    public OrderResponse create(OrderRequest request) {
        User user = userRepository.findById(request.idUser())
                .orElseThrow(() -> new ResourceNotFoundException("El usuario " + request.idUser() + " no existe"));

        Order order = new Order();
        order.setUser(user);
        order.setDateOrder(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        order.setState(OrderState.PENDING);
        replaceItems(order, request.items());

        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse update(Integer id, OrderRequest request) {
        Order order = getOrder(id);
        if (order.getState() != OrderState.PENDING) {
            throw new ConflictException("Solo se pueden modificar órdenes en estado PENDING; la orden " + id
                    + " está en " + order.getState());
        }
        if (!order.getUser().getIdUser().equals(request.idUser())) {
            throw new BusinessRuleException("No se puede cambiar el usuario de la orden " + id);
        }
        replaceItems(order, request.items());
        // Envía los detalles nuevos a la base para que la respuesta incluya sus IDs generados.
        orderRepository.flush();
        return OrderResponse.from(order);
    }

    @Transactional
    public OrderResponse changeState(Integer id, OrderState newState) {
        Order order = getOrder(id);
        if (!order.getState().canTransitionTo(newState)) {
            throw new ConflictException("No se puede pasar la orden " + id + " de " + order.getState()
                    + " a " + newState);
        }
        if (newState == OrderState.CANCELLED) {
            restoreStock(order);
        }
        order.setState(newState);
        return OrderResponse.from(order);
    }

    @Transactional
    public void delete(Integer id) {
        Order order = getOrder(id);
        switch (order.getState()) {
            case PENDING -> restoreStock(order);
            case CANCELLED -> {
                // El stock ya se repuso al cancelar la orden.
            }
            default -> throw new ConflictException("Solo se pueden eliminar órdenes en estado PENDING o CANCELLED; "
                    + "la orden " + id + " está en " + order.getState());
        }
        orderRepository.delete(order);
    }

    private Order getOrder(Integer id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("La orden " + id + " no existe"));
    }

    /**
     * Reemplaza los ítems de la orden. Agrupa los productos repetidos y valida que existan, estén
     * activos y tengan stock suficiente, contando como disponible el stock que la orden libera
     * de sus ítems actuales. Solo si todo es válido repone el stock anterior, descuenta el nuevo
     * y recalcula el total.
     */
    private void replaceItems(Order order, List<OrderItemRequest> items) {
        Map<Integer, Integer> requested = groupByProduct(items);
        Map<Integer, Integer> released = quantitiesOf(order.getDetails());

        Set<Integer> ids = new HashSet<>(requested.keySet());
        ids.addAll(released.keySet());
        Map<Integer, Product> products = lockProducts(ids);

        requested.forEach((idProduct, quantity) -> {
            Product product = products.get(idProduct);
            if (product == null) {
                throw new ResourceNotFoundException("El producto " + idProduct + " no existe");
            }
            if (!product.isActive()) {
                throw new ConflictException("El producto " + idProduct + " no está activo");
            }
            int available = product.getStock() + released.getOrDefault(idProduct, 0);
            if (available < quantity) {
                throw new InsufficientStockException("El producto " + idProduct + " tiene " + available
                        + " unidades disponibles y se solicitaron " + quantity);
            }
        });

        released.forEach((idProduct, quantity) -> increaseStock(products.get(idProduct), quantity));
        order.getDetails().clear();

        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Integer, Integer> entry : requested.entrySet()) {
            Product product = products.get(entry.getKey());
            int quantity = entry.getValue();
            product.setStock(product.getStock() - quantity);

            OrderDetail detail = new OrderDetail();
            detail.setProduct(product);
            detail.setQuantity(quantity);
            detail.setUnitPrice(product.getPrice());
            order.addDetail(detail);

            total = total.add(product.getPrice().multiply(BigDecimal.valueOf(quantity)));
        }
        order.setTotal(total);
    }

    private void restoreStock(Order order) {
        Map<Integer, Integer> released = quantitiesOf(order.getDetails());
        Map<Integer, Product> products = lockProducts(released.keySet());
        released.forEach((idProduct, quantity) -> increaseStock(products.get(idProduct), quantity));
    }

    private static void increaseStock(Product product, int quantity) {
        product.setStock(product.getStock() + quantity);
    }

    private static Map<Integer, Integer> groupByProduct(List<OrderItemRequest> items) {
        if (items == null || items.isEmpty()) {
            throw new BusinessRuleException("La orden debe tener al menos un ítem");
        }
        return items.stream().collect(Collectors.toMap(
                OrderItemRequest::idProduct, OrderItemRequest::quantity, Integer::sum, LinkedHashMap::new));
    }

    private static Map<Integer, Integer> quantitiesOf(List<OrderDetail> details) {
        return details.stream().collect(Collectors.toMap(
                detail -> detail.getProduct().getIdProduct(), OrderDetail::getQuantity, Integer::sum));
    }

    private Map<Integer, Product> lockProducts(Set<Integer> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return productRepository.findAllByIdProductIn(ids).stream()
                .collect(Collectors.toMap(Product::getIdProduct, Function.identity()));
    }
}
