package com.prueba.thomas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.prueba.thomas.auth.dto.LoginRequest;
import com.prueba.thomas.auth.dto.TokenResponse;
import com.prueba.thomas.common.exception.InvalidCredentialsException;
import com.prueba.thomas.user.User;
import com.prueba.thomas.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String EMAIL = "ana.perez@ejemplo.com";
    private static final String STORED_HASH = "$2a$10$storedhashstoredhashstoredhashstoredhashstoredhashst";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    @InjectMocks
    private AuthService service;

    @Test
    void returnsATokenWhenTheCredentialsAreValid() {
        User user = user();
        TokenResponse token = new TokenResponse("jwt", "Bearer", 3600);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("S3gura!2026", STORED_HASH)).thenReturn(true);
        when(tokenService.generate(user)).thenReturn(token);

        assertThat(service.login(new LoginRequest(EMAIL, "S3gura!2026"))).isEqualTo(token);
    }

    @Test
    void rejectsAWrongPassword() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user()));
        when(passwordEncoder.matches("otra-clave", STORED_HASH)).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginRequest(EMAIL, "otra-clave")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);
        verify(tokenService, never()).generate(any());
    }

    @Test
    void rejectsAnUnknownEmailWithTheSameMessage() {
        when(userRepository.findByEmail("nadie@ejemplo.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("nadie@ejemplo.com", "S3gura!2026")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(tokenService, never()).generate(any());
    }

    private static User user() {
        User user = new User();
        user.setIdUser(1);
        user.setEmail(EMAIL);
        user.setPassword(STORED_HASH);
        return user;
    }
}
