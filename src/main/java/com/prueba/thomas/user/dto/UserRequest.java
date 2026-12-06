package com.prueba.thomas.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;

/**
 * Datos de entrada para crear o actualizar un usuario.
 * La contraseña es obligatoria solo al crear (grupo {@link OnCreate}); al actualizar es opcional.
 * BCrypt solo procesa hasta 72 bytes, por eso se limita su longitud.
 */
public record UserRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank(groups = OnCreate.class) @Size(min = 8, max = 72) String password,
        @Size(max = 30) String phone,
        String address,
        @Size(max = 100) String city) {

    public interface OnCreate extends Default {
    }
}
