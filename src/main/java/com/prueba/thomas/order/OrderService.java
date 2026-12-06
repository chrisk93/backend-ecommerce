package com.prueba.thomas.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Transactional
    public OrderResponse create(OrderRequest request) {
        User user = userRepository.findById(request.idUser())
                .orElseThrow(() -> new ResourceNotFoundException("El usuario " + request.idUser() + " no existe"));

        Order order = new Order();
        order.setUser(user);
        order.setDateOrder(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        order.setState(OrderState.PENDING);
        addItems(order, request.items());

        return OrderResponse.from(orderRepository.save(order));
    }

    /**
     * Agrega los ítems a la orden: agrupa los productos repetidos, valida que existan, estén activos
     * y tengan stock suficiente, descuenta el stock y recalcula el total. Las validaciones se hacen
     * antes de modificar cualquier stock.
     */
    private void addItems(Order order, List<OrderItemRequest> items) {
        Map<Integer, Integer> quantities = groupByProduct(items);
        Map<Integer, Product> products = lockProducts(quantities.keySet());

        quantities.forEach((idProduct, quantity) -> {
            Product product = products.get(idProduct);
            if (product == null) {
                throw new ResourceNotFoundException("El producto " + idProduct + " no existe");
            }
            if (!product.isActive()) {
                throw new ConflictException("El producto " + idProduct + " no está activo");
            }
            if (product.getStock() < quantity) {
                throw new InsufficientStockException("El producto " + idProduct + " tiene " + product.getStock()
                        + " unidades disponibles y se solicitaron " + quantity);
            }
        });

        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Integer, Integer> entry : quantities.entrySet()) {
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

    private static Map<Integer, Integer> groupByProduct(List<OrderItemRequest> items) {
        if (items == null || items.isEmpty()) {
            throw new BusinessRuleException("La orden debe tener al menos un ítem");
        }
        return items.stream().collect(Collectors.toMap(
                OrderItemRequest::idProduct, OrderItemRequest::quantity, Integer::sum, LinkedHashMap::new));
    }

    private Map<Integer, Product> lockProducts(Collection<Integer> ids) {
        return productRepository.findAllByIdProductIn(ids).stream()
                .collect(Collectors.toMap(Product::getIdProduct, Function.identity()));
    }
}
