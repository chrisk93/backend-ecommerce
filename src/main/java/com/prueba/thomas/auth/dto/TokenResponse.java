package com.prueba.thomas.auth.dto;

/**
 * Token de acceso emitido tras un login correcto.
 *
 * @param accessToken JWT firmado que se envía en la cabecera {@code Authorization: Bearer <token>}
 * @param tokenType   siempre {@code Bearer}
 * @param expiresIn   segundos de validez del token desde su emisión
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}
