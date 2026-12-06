package com.prueba.thomas.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class PasswordConfigTest {

    private final PasswordEncoder encoder = new PasswordConfig().passwordEncoder();

    @Test
    void usesBcrypt() {
        assertThat(encoder).isInstanceOf(BCryptPasswordEncoder.class);
    }

    @Test
    void encodesIntoABcryptHashThatIsNotThePlainText() {
        String hash = encoder.encode("S3gura!2026");

        assertThat(hash).isNotEqualTo("S3gura!2026");
        assertThat(hash).hasSize(60).matches("^\\$2[aby]\\$10\\$.+");
    }

    @Test
    void matchesTheOriginalPasswordOnly() {
        String hash = encoder.encode("S3gura!2026");

        assertThat(encoder.matches("S3gura!2026", hash)).isTrue();
        assertThat(encoder.matches("otra-clave", hash)).isFalse();
    }

    @Test
    void producesDifferentHashesForTheSamePassword() {
        String first = encoder.encode("S3gura!2026");
        String second = encoder.encode("S3gura!2026");

        assertThat(first).isNotEqualTo(second);
        assertThat(encoder.matches("S3gura!2026", first)).isTrue();
        assertThat(encoder.matches("S3gura!2026", second)).isTrue();
    }
}
