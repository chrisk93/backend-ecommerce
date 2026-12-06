package com.prueba.thomas;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class DataSeedTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void loadsOneUser() {
        assertThat(count("SELECT COUNT(*) FROM users")).isEqualTo(1);
    }

    @Test
    void storesTheUserPasswordOnlyAsBcryptHash() {
        String password = jdbc.queryForObject("SELECT password FROM users", String.class);

        assertThat(password).hasSize(60).matches("^\\$2[aby]\\$\\d{2}\\$.+");
    }

    @Test
    void loadsTwelveProductsTenActiveAndTwoInactive() {
        assertThat(count("SELECT COUNT(*) FROM products")).isEqualTo(12);
        assertThat(count("SELECT COUNT(*) FROM products WHERE active = TRUE")).isEqualTo(10);
        assertThat(count("SELECT COUNT(*) FROM products WHERE active = FALSE")).isEqualTo(2);
    }

    @Test
    void loadsFifteenOrdersOfTheInitialUserInSeveralStates() {
        assertThat(count("SELECT COUNT(*) FROM orders")).isEqualTo(15);
        assertThat(count("SELECT COUNT(*) FROM orders WHERE id_user <> 1")).isZero();

        List<String> states = jdbc.queryForList("SELECT DISTINCT state FROM orders", String.class);
        assertThat(states).containsExactlyInAnyOrder("PENDING", "PAID", "SHIPPED", "CANCELLED");
    }

    @Test
    void loadsOrderDetails() {
        assertThat(count("SELECT COUNT(*) FROM detail_order")).isEqualTo(34);
        assertThat(count("SELECT COUNT(*) FROM orders o WHERE NOT EXISTS "
                + "(SELECT 1 FROM detail_order d WHERE d.id_order = o.id_order)")).isZero();
    }

    @Test
    void everyOrderTotalMatchesTheSumOfItsDetails() {
        int inconsistent = count("""
                SELECT COUNT(*) FROM orders o
                WHERE o.total <> (SELECT SUM(d.quantity * d.unit_price)
                                  FROM detail_order d WHERE d.id_order = o.id_order)
                """);

        assertThat(inconsistent).isZero();
        BigDecimal firstTotal = jdbc.queryForObject(
                "SELECT total FROM orders WHERE id_order = 1", BigDecimal.class);
        assertThat(firstTotal).isEqualByComparingTo("189500.00"); // 2 x 49900 + 3 x 29900
    }

    @Test
    void newRowsGetIdsAfterTheSeededOnes() {
        jdbc.update("INSERT INTO products (name, price) VALUES ('After seed', 1.00)");

        Integer id = jdbc.queryForObject(
                "SELECT id_product FROM products WHERE name = 'After seed'", Integer.class);
        assertThat(id).isGreaterThan(12);
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }
}
