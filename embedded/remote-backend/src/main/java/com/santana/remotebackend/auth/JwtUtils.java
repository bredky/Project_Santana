package com.santana.remotebackend.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

/**
 * Utility component for generating and validating JSON Web Tokens (JWTs).
 *
 * <p>JWTs are used as stateless session tokens — the server never stores them. Instead,
 * on each request the token is verified by re-computing its HMAC-SHA384 signature using
 * the secret key. If the signature matches and the token hasn't expired, the request is
 * considered authenticated.</p>
 *
 * <p>A JWT has three base64-encoded parts separated by dots:
 * <ol>
 *   <li><b>Header</b> — algorithm and token type (e.g. {@code {"alg":"HS384","typ":"JWT"}})</li>
 *   <li><b>Payload</b> — claims: subject (email), username, userId, issued-at, expiry. Anyone
 *       can decode this — it is not encrypted, only signed.</li>
 *   <li><b>Signature</b> — HMAC of header + payload using {@code jwt.secret}. This is what
 *       cannot be forged without the secret key.</li>
 * </ol>
 *
 * <p>Configuration is read from {@code application.properties}:
 * <ul>
 *   <li>{@code jwt.secret} — base64-encoded 256-bit key used for HMAC signing</li>
 *   <li>{@code jwt.expiration-ms} — token lifetime in milliseconds (default: 7 days)</li>
 * </ul>
 */
@Component
public class JwtUtils {

    /** Base64-encoded HMAC secret key, injected from {@code application.properties}. */
    @Value("${jwt.secret}")
    private String secret;

    /** Token lifetime in milliseconds, injected from {@code application.properties}. */
    @Value("${jwt.expiration-ms}")
    private long expirationMs;

    /**
     * Generates a signed JWT for the given user.
     *
     * <p>The token payload contains:
     * <ul>
     *   <li>{@code sub} — the user's email (Spring Security principal identifier)</li>
     *   <li>{@code username} — the human-readable display name</li>
     *   <li>{@code userId} — the database ID</li>
     *   <li>{@code iat} — issued-at timestamp</li>
     *   <li>{@code exp} — expiry timestamp (now + {@code jwt.expiration-ms})</li>
     * </ul>
     *
     * @param user the authenticated user whose identity is embedded in the token
     * @return a compact, URL-safe JWT string
     */
    public String generateToken(User user) {
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("username", user.getDisplayName())
                .claim("userId", user.getId())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expirationMs))
                .signWith(signingKey())
                .compact();
    }

    /**
     * Extracts the email address (subject claim) from a JWT.
     *
     * <p>Called by {@link JwtAuthenticationFilter} to identify which user a token belongs to,
     * after the token has already been validated with {@link #isValid(String)}.</p>
     *
     * @param token the compact JWT string
     * @return the email address embedded in the token's subject claim
     */
    public String extractEmail(String token) {
        return parseClaims(token).getSubject();
    }

    /**
     * Returns {@code true} if the token has a valid signature and has not expired.
     *
     * <p>Any tampered payload, wrong secret, or expired token will cause the underlying
     * jjwt library to throw an exception, which is caught here and returned as {@code false}.</p>
     *
     * @param token the compact JWT string to validate
     * @return {@code true} if valid, {@code false} if expired, tampered, or malformed
     */
    public boolean isValid(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Parses the JWT and returns its payload (claims).
     *
     * <p>This step verifies the HMAC signature — if it doesn't match, jjwt throws an exception.
     * It also checks the expiry timestamp automatically.</p>
     *
     * @param token the compact JWT string
     * @return the verified {@link Claims} payload
     */
    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Decodes the base64 secret from properties and builds the {@link SecretKey} used for signing.
     *
     * @return the HMAC signing key derived from {@code jwt.secret}
     */
    private SecretKey signingKey() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }
}
