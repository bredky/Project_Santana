package com.santana.remotebackend.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for {@code POST /api/auth/register}.
 *
 * <p>Bean Validation constraints are enforced by {@code @Valid} on the controller parameter.
 * If any constraint fails, Spring returns a {@code 400 Bad Request} with a JSON error body
 * before the request reaches {@link AuthService}.</p>
 *
 * <ul>
 *   <li>{@code username} — must not be blank, max 64 characters</li>
 *   <li>{@code email} — must not be blank, must be a well-formed email address, max 128 characters</li>
 *   <li>{@code password} — must not be blank, minimum 8 characters (enforced before hashing)</li>
 * </ul>
 *
 * @param username the human-readable display name for the new account
 * @param email    the email address used as the login identifier
 * @param password the raw password — bcrypt hashed in {@link AuthService} before persistence
 */
public record RegisterRequest(
        @NotBlank @Size(max = 64) String username,
        @NotBlank @Email @Size(max = 128) String email,
        @NotBlank @Size(min = 8) String password
) {}
