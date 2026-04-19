package com.santana.remotebackend.auth;

/**
 * Response body returned by both {@code POST /api/auth/register} and {@code POST /api/auth/login}.
 *
 * <p>The client should store the {@code token} in {@code localStorage} and attach it to
 * all subsequent requests as an {@code Authorization: Bearer <token>} header.</p>
 *
 * @param token    the signed JWT — valid for 7 days, contains {@code userId}, {@code username},
 *                 and {@code email} in its payload
 * @param username the human-readable display name of the authenticated user, for use in the UI
 */
public record AuthResponse(String token, String username) {}
