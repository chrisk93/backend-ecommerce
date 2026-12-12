package com.prueba.thomas.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.prueba.thomas.auth.dto.LoginRequest;
import com.prueba.thomas.auth.dto.TokenResponse;
import com.prueba.thomas.common.exception.InvalidCredentialsException;
import com.prueba.thomas.user.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    static final String INVALID_CREDENTIALS = "Email o contraseña incorrectos";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    /**
     * Valida las credenciales y genera el token. El mismo error cubre el email inexistente y la contraseña
     * incorrecta, para no revelar qué emails están registrados.
     */
    public TokenResponse login(LoginRequest request) {
        return userRepository.findByEmail(request.email())
                .filter(user -> passwordEncoder.matches(request.password(), user.getPassword()))
                .map(tokenService::generate)
                .orElseThrow(() -> new InvalidCredentialsException(INVALID_CREDENTIALS));
    }
}
