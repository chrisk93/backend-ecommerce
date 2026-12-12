package com.prueba.thomas.user;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Integer> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdUserNot(String email, Integer idUser);

    @Query(value = "SELECT COUNT(*) > 0 FROM orders WHERE id_user = :idUser", nativeQuery = true)
    boolean hasOrders(@Param("idUser") Integer idUser);
}
