package com.prueba.thomas.order;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.prueba.thomas.report.dto.TopCustomerResponse;
import com.prueba.thomas.report.dto.TopProductResponse;

public interface OrderRepository extends JpaRepository<Order, Integer> {

    /**
     * Carga la orden con su usuario, sus detalles y los productos de cada detalle en una sola consulta.
     */
    @Override
    @EntityGraph(attributePaths = {"user", "details", "details.product"})
    Optional<Order> findById(Integer id);

    /**
     * Lista paginada con filtros opcionales. Solo se trae el usuario en la misma consulta: unir la
     * colección de detalles obligaría a Hibernate a paginar en memoria. Los detalles y sus productos
     * se cargan por lotes ({@code @BatchSize}), no uno por fila.
     */
    @EntityGraph(attributePaths = "user")
    @Query("""
            SELECT o FROM PurchaseOrder o
            WHERE (:idUser IS NULL OR o.user.idUser = :idUser)
              AND (:state IS NULL OR o.state = :state)
            """)
    Page<Order> search(@Param("idUser") Integer idUser, @Param("state") OrderState state, Pageable pageable);

    /**
     * Productos más vendidos por unidades, sin contar órdenes canceladas; desempata el monto vendido.
     * El tamaño de {@code limit} define cuántos se devuelven.
     */
    @Query("""
            SELECT new com.prueba.thomas.report.dto.TopProductResponse(
                     p.idProduct, p.name, SUM(d.quantity), SUM(d.quantity * d.unitPrice))
            FROM OrderDetail d JOIN d.product p JOIN d.order o
            WHERE o.state <> com.prueba.thomas.order.OrderState.CANCELLED
            GROUP BY p.idProduct, p.name
            ORDER BY SUM(d.quantity) DESC, SUM(d.quantity * d.unitPrice) DESC
            """)
    List<TopProductResponse> findTopSelling(Pageable limit);

    /**
     * Clientes con más órdenes no canceladas; desempata el monto total gastado.
     * El tamaño de {@code limit} define cuántos se devuelven.
     */
    @Query("""
            SELECT new com.prueba.thomas.report.dto.TopCustomerResponse(
                     u.idUser, u.name, u.email, COUNT(o), SUM(o.total))
            FROM PurchaseOrder o JOIN o.user u
            WHERE o.state <> com.prueba.thomas.order.OrderState.CANCELLED
            GROUP BY u.idUser, u.name, u.email
            ORDER BY COUNT(o) DESC, SUM(o.total) DESC
            """)
    List<TopCustomerResponse> findTopCustomers(Pageable limit);
}
