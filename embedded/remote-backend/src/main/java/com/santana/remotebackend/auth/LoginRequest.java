package com.santana.remotebackend.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Request body for {@code POST /api/auth/login}.
 *
 * <p>Bean Validation constraints are enforced by {@code @Valid} on the controller parameter.
 * Malformed requests are rejected with {@code 400 Bad Request} before reaching
 * {@link AuthService}.</p>
 *
 * @param email    the registered email address — must be a well-formed email
 * @param password the raw password to verify against the stored bcrypt hash
 */
public record LoginRequest(
        @NotBlank @Email String email,
        @NotBlank String password
) {}
