package com.prueba.thomas.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;

/**
 * Datos de entrada para crear o actualizar un usuario.
 * Al crear (grupo {@link OnCreate}) son obligatorios nombre, email y contraseña.
 * Al actualizar (grupo {@link OnUpdate}) todos los campos son opcionales: solo se modifican los que se envían,
 * pero nombre y email, si vienen, no pueden estar en blanco.
 */
public record UserRequest(
        @NotBlank(groups = OnCreate.class)
        @Pattern(regexp = ".*\\S.*", message = "no debe estar en blanco", groups = OnUpdate.class)
        @Size(max = 150) String name,
        @NotBlank(groups = OnCreate.class)
        @Pattern(regexp = ".*\\S.*", message = "no debe estar en blanco", groups = OnUpdate.class)
        @Email @Size(max = 150) String email,
        @NotBlank(groups = OnCreate.class) @Size(min = 8, max = 50) String password,
        @Size(max = 30) String phone,
        String address,
        @Size(max = 100) String city) {

    public interface OnCreate extends Default {
    }

    public interface OnUpdate extends Default {
    }
}
