package com.prueba.thomas.common.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Controlador solo para pruebas: lanza cada excepción que maneja {@link GlobalExceptionHandler}.
 */
@RestController
@RequestMapping("/test")
class ThrowingTestController {

    record SampleRequest(@NotBlank String name, @PositiveOrZero Integer stock) {
    }

    @GetMapping("/not-found")
    void notFound() {
        throw new ResourceNotFoundException("Producto 99 no existe");
    }

    @GetMapping("/business-rule")
    void businessRule() {
        throw new BusinessRuleException("La orden debe tener al menos un ítem");
    }

    @GetMapping("/conflict")
    void conflict() {
        throw new ConflictException("El email ya está registrado");
    }

    @GetMapping("/invalid-credentials")
    void invalidCredentials() {
        throw new InvalidCredentialsException("Email o contraseña incorrectos");
    }

    @GetMapping("/insufficient-stock")
    void insufficientStock() {
        throw new InsufficientStockException("El producto 3 tiene 1 unidad disponible y se solicitaron 2");
    }

    @GetMapping("/data-integrity")
    void dataIntegrity() {
        throw new DataIntegrityViolationException("Unique index violation: CONSTRAINT_SECRET ON PUBLIC.USERS(EMAIL)");
    }

    @GetMapping("/unexpected")
    void unexpected() {
        throw new IllegalStateException("internal-secret");
    }

    @PostMapping("/validation")
    void validation(@Valid @RequestBody SampleRequest request) {
    }

    @GetMapping("/type-mismatch")
    void typeMismatch(@RequestParam Integer id) {
    }
}
