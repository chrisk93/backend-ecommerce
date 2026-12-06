package com.prueba.thomas.order;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
