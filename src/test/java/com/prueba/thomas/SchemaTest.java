package com.prueba.thomas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifica que schema.sql crea las tablas y que la base de datos hace cumplir sus restricciones.
 * Cada prueba corre en una transacción que se revierte al terminar.
 */
@SpringBootTest
@Transactional
class SchemaTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void createsTheFourTables() {
        List<String> tables = jdbc.queryForList(
                "SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'",
                String.class);

        assertThat(tables).contains("USERS", "PRODUCTS", "ORDERS", "DETAIL_ORDER");
    }

    @Test
    void appliesProductDefaults() {
        jdbc.update("INSERT INTO products (name, price) VALUES ('Default product', 10.00)");

        Integer stock = jdbc.queryForObject(
                "SELECT stock FROM products WHERE name = 'Default product'", Integer.class);
        Boolean active = jdbc.queryForObject(
                "SELECT active FROM products WHERE name = 'Default product'", Boolean.class);

        assertThat(stock).isZero();
        assertThat(active).isTrue();
    }

    @Test
    void rejectsNegativeStock() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO products (name, price, stock) VALUES ('Negative stock', 10.00, -1)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsNegativePrice() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO products (name, price, stock) VALUES ('Negative price', -0.01, 1)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsDuplicateEmail() {
        insertUser("dup@test.com");

        assertThatThrownBy(() -> insertUser("dup@test.com"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsOrderWithUnknownUser() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO orders (id_user, state, total) VALUES (?, 'PENDING', 0)", -999))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsZeroQuantity() {
        int orderId = insertOrder(insertUser("qty@test.com"));
        int productId = insertProduct();

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO detail_order (id_order, id_product, quantity, unit_price) VALUES (?, ?, 0, 10.00)",
                orderId, productId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingAnOrderDeletesItsDetails() {
        int orderId = insertOrder(insertUser("cascade@test.com"));
        int productId = insertProduct();
        jdbc.update(
                "INSERT INTO detail_order (id_order, id_product, quantity, unit_price) VALUES (?, ?, 2, 10.00)",
                orderId, productId);

        jdbc.update("DELETE FROM orders WHERE id_order = ?", orderId);

        Integer details = jdbc.queryForObject(
                "SELECT COUNT(*) FROM detail_order WHERE id_order = ?", Integer.class, orderId);
        assertThat(details).isZero();
    }

    private int insertUser(String email) {
        jdbc.update("INSERT INTO users (name, email, password) VALUES ('Test user', ?, 'hash')", email);
        return jdbc.queryForObject("SELECT id_user FROM users WHERE email = ?", Integer.class, email);
    }

    private int insertOrder(int userId) {
        jdbc.update("INSERT INTO orders (id_user, state, total) VALUES (?, 'PENDING', 0)", userId);
        return jdbc.queryForObject(
                "SELECT MAX(id_order) FROM orders WHERE id_user = ?", Integer.class, userId);
    }

    private int insertProduct() {
        jdbc.update("INSERT INTO products (name, price, stock) VALUES ('Test product', 10.00, 5)");
        return jdbc.queryForObject(
                "SELECT MAX(id_product) FROM products WHERE name = 'Test product'", Integer.class);
    }
}
