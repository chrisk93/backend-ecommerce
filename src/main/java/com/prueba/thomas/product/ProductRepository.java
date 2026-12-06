package com.prueba.thomas.product;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

public interface ProductRepository extends JpaRepository<Product, Integer>, JpaSpecificationExecutor<Product> {

    /**
     * Carga los productos bloqueando sus filas hasta el fin de la transacción, para que dos
     * operaciones simultáneas no descuenten el mismo stock.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Product> findAllByIdProductIn(Collection<Integer> ids);
}
