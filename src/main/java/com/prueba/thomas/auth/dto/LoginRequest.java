package com.prueba.thomas.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Credenciales para obtener un token de acceso.
 */
public record LoginRequest(
        @NotBlank @Email String email,
        @NotBlank String password) {
}
