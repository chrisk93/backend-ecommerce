package com.prueba.thomas.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Base64;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import com.prueba.thomas.auth.dto.TokenResponse;
import com.prueba.thomas.common.config.JwtConfig;
import com.prueba.thomas.user.User;

class TokenServiceTest {

    private static final String SECRET = Base64.getEncoder().encodeToString(new byte[32]);

    private final JwtConfig config = new JwtConfig();
    private final SecretKey key = config.jwtSecretKey(SECRET);
    private final JwtDecoder decoder = config.jwtDecoder(key);
    private final TokenService service = new TokenService(config.jwtEncoder(key), Duration.ofMinutes(30));

    @Test
    void returnsABearerTokenWithTheConfiguredExpiration() {
        TokenResponse response = service.generate(user());

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(1800);
        assertThat(response.accessToken()).isNotBlank();
    }

    @Test
    void theTokenCarriesTheUserClaimsAndIsValidForTheConfiguredTime() {
        Jwt jwt = decoder.decode(service.generate(user()).accessToken());

        assertThat(jwt.getSubject()).isEqualTo("ana.perez@ejemplo.com");
        assertThat(jwt.<Long>getClaim("userId")).isEqualTo(1L);
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("thomas");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(30));
    }

    private static User user() {
        User user = new User();
        user.setIdUser(1);
        user.setEmail("ana.perez@ejemplo.com");
        return user;
    }
}
