package com.prueba.thomas.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class UserRepositoryTest {

    private static final String SEEDED_EMAIL = "ana.perez@ejemplo.com";

    @Autowired
    private UserRepository repository;

    @Test
    void readsTheSeededUserWithAllColumns() {
        User user = repository.findById(1).orElseThrow();

        assertThat(user.getName()).isEqualTo("Ana Pérez");
        assertThat(user.getEmail()).isEqualTo(SEEDED_EMAIL);
        assertThat(user.getPassword()).startsWith("$2a$10$").hasSize(60);
        assertThat(user.getPhone()).isEqualTo("+57 300 123 4567");
        assertThat(user.getAddress()).isEqualTo("Calle 10 # 20-30, apto 501");
        assertThat(user.getCity()).isEqualTo("Bogotá");
    }

    @Test
    void savesANewUserAndAssignsAnIdAfterTheSeededOne() {
        User saved = repository.saveAndFlush(newUser("nuevo@ejemplo.com"));

        assertThat(saved.getIdUser()).isGreaterThan(1);
        User found = repository.findById(saved.getIdUser()).orElseThrow();
        assertThat(found.getEmail()).isEqualTo("nuevo@ejemplo.com");
        assertThat(found.getAddress()).isEqualTo("Carrera 7 # 45-10");
        assertThat(found.getCity()).isEqualTo("Medellín");
    }

    @Test
    void findByEmailReturnsTheRegisteredUserOnly() {
        assertThat(repository.findByEmail(SEEDED_EMAIL))
                .hasValueSatisfying(user -> assertThat(user.getIdUser()).isEqualTo(1));
        assertThat(repository.findByEmail("nadie@ejemplo.com")).isEmpty();
    }

    @Test
    void existsByEmailFindsOnlyRegisteredEmails() {
        assertThat(repository.existsByEmail(SEEDED_EMAIL)).isTrue();
        assertThat(repository.existsByEmail("nadie@ejemplo.com")).isFalse();
    }

    @Test
    void existsByEmailAndIdUserNotIgnoresTheSameUser() {
        User other = repository.saveAndFlush(newUser("otro@ejemplo.com"));

        assertThat(repository.existsByEmailAndIdUserNot(SEEDED_EMAIL, 1)).isFalse();
        assertThat(repository.existsByEmailAndIdUserNot(SEEDED_EMAIL, other.getIdUser())).isTrue();
        assertThat(repository.existsByEmailAndIdUserNot("nadie@ejemplo.com", 1)).isFalse();
    }

    @Test
    void hasOrdersDetectsUsersWithOrders() {
        User withoutOrders = repository.saveAndFlush(newUser("sin-ordenes@ejemplo.com"));

        assertThat(repository.hasOrders(1)).isTrue();
        assertThat(repository.hasOrders(withoutOrders.getIdUser())).isFalse();
    }

    @Test
    void rejectsADuplicateEmail() {
        assertThatThrownBy(() -> repository.saveAndFlush(newUser(SEEDED_EMAIL)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static User newUser(String email) {
        User user = new User();
        user.setName("Usuario de prueba");
        user.setEmail(email);
        user.setPassword("$2a$10$abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ012");
        user.setPhone("+57 310 000 0000");
        user.setAddress("Carrera 7 # 45-10");
        user.setCity("Medellín");
        return user;
    }
}
