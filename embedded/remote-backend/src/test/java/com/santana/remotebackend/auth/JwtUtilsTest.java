package com.santana.remotebackend.auth;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link JwtUtils}.
 *
 * <p>{@code JwtUtils} is annotated with {@code @Component} and pulls {@code jwt.secret}
 * and {@code jwt.expiration-ms} from properties via {@code @Value}. These tests bypass
 * the Spring context and inject the values directly with {@link ReflectionTestUtils} so
 * the JWT generate/extract/validate paths can be exercised without booting Spring Boot.</p>
 *
 * <p>The secret used here is the same base64-encoded key used in
 * {@code application-test.properties} so a token produced in one place can be verified
 * by a {@code JwtUtils} configured the same way elsewhere.</p>
 */
class JwtUtilsTest {

    /** 256-bit base64-encoded HMAC key shared with the test-profile property file. */
    private static final String SECRET =
            "c2FudGFuYS1qd3Qtc2VjcmV0LWtleS1mb3ItcHJvamVjdC1zYW50YW5hLTIwMjYhISE=";

    /** A different, valid 256-bit key used to forge tokens that JwtUtils should reject. */
    private static final String OTHER_SECRET =
            "ZGlmZmVyZW50LXNlY3JldC1mb3ItdGVzdGluZy10YW1wZXJlZC10b2tlbnMtMjAyNiE=";

    private JwtUtils jwtUtils;
    private User user;

    @BeforeEach
    void setUp() {
        jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "secret", SECRET);
        ReflectionTestUtils.setField(jwtUtils, "expirationMs", 3_600_000L);

        user = new User("kyran", "kyran@test.com", "hashed-pw");
        ReflectionTestUtils.setField(user, "id", 42L);
    }

    // ── generateToken ────────────────────────────────────────────────────────

    /**
     * The generated token must round-trip through extractEmail and return the
     * user's email (which JwtUtils stores in the {@code sub} claim).
     */
    @Test
    void generateToken_roundTripsThroughExtractEmail() {
        String token = jwtUtils.generateToken(user);

        assertNotNull(token);
        assertEquals("kyran@test.com", jwtUtils.extractEmail(token));
    }

    /**
     * The token payload must include the username and userId claims set by
     * generateToken so downstream consumers can avoid an extra DB lookup.
     */
    @Test
    void generateToken_includesUsernameAndUserIdClaims() {
        String token = jwtUtils.generateToken(user);

        var claims = Jwts.parser()
                .verifyWith(signingKey(SECRET))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        assertEquals("kyran", claims.get("username", String.class));
        assertEquals(42, claims.get("userId", Integer.class));
    }

    /**
     * The token's expiry timestamp must be roughly {@code expirationMs} ahead of
     * its issued-at timestamp. A generous tolerance accounts for any wall-clock
     * drift between the two {@code new Date()} calls inside generateToken.
     */
    @Test
    void generateToken_setsExpiryFromConfiguredMs() {
        ReflectionTestUtils.setField(jwtUtils, "expirationMs", 60_000L);

        String token = jwtUtils.generateToken(user);

        var claims = Jwts.parser()
                .verifyWith(signingKey(SECRET))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        long delta = claims.getExpiration().getTime() - claims.getIssuedAt().getTime();
        assertTrue(delta >= 59_000L && delta <= 61_000L,
                "Expected expiry ~60s after issue, but delta was " + delta + " ms");
    }

    // ── isValid ──────────────────────────────────────────────────────────────

    /** A freshly issued token signed with our secret must validate as true. */
    @Test
    void isValid_withFreshToken_returnsTrue() {
        String token = jwtUtils.generateToken(user);

        assertTrue(jwtUtils.isValid(token));
    }

    /**
     * A token signed with a different secret must be rejected. This is the
     * primary guarantee JWTs provide — without the right key, you cannot forge
     * an accepted token.
     */
    @Test
    void isValid_withDifferentSecret_returnsFalse() {
        String forged = Jwts.builder()
                .subject("attacker@test.com")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000L))
                .signWith(signingKey(OTHER_SECRET))
                .compact();

        assertFalse(jwtUtils.isValid(forged));
    }

    /**
     * A token whose expiry is in the past must be rejected. We exercise this by
     * temporarily setting expirationMs to a negative value so generateToken
     * produces an already-expired token.
     */
    @Test
    void isValid_withExpiredToken_returnsFalse() {
        ReflectionTestUtils.setField(jwtUtils, "expirationMs", -1_000L);

        String expired = jwtUtils.generateToken(user);

        assertFalse(jwtUtils.isValid(expired));
    }

    /** A garbage string that isn't even a JWT must be rejected, not blow up. */
    @Test
    void isValid_withMalformedToken_returnsFalse() {
        assertFalse(jwtUtils.isValid("not.a.real.token"));
    }

    /** Empty input is a common edge case — it must return false rather than throw. */
    @Test
    void isValid_withEmptyToken_returnsFalse() {
        assertFalse(jwtUtils.isValid(""));
    }

    /**
     * Tampering with the payload (swapping a character in the middle segment)
     * invalidates the signature and must be rejected.
     */
    @Test
    void isValid_withTamperedPayload_returnsFalse() {
        String token = jwtUtils.generateToken(user);
        String[] parts = token.split("\\.");
        assertEquals(3, parts.length, "Expected a 3-part JWT");

        String tamperedPayload = parts[1].substring(0, parts[1].length() - 1)
                + (parts[1].endsWith("A") ? "B" : "A");
        String tampered = parts[0] + "." + tamperedPayload + "." + parts[2];

        assertFalse(jwtUtils.isValid(tampered));
    }

    // ── extractEmail ─────────────────────────────────────────────────────────

    /**
     * extractEmail must return the subject claim verbatim — Spring Security
     * uses this value as the principal identifier on every request.
     */
    @Test
    void extractEmail_returnsSubjectClaim() {
        String token = jwtUtils.generateToken(user);

        assertEquals("kyran@test.com", jwtUtils.extractEmail(token));
    }

    /**
     * extractEmail must throw on a tampered token rather than silently returning
     * something — the filter relies on isValid to gate this call, so a defensive
     * exception here protects us from misuse.
     */
    @Test
    void extractEmail_onForgedToken_throws() {
        String forged = Jwts.builder()
                .subject("attacker@test.com")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000L))
                .signWith(signingKey(OTHER_SECRET))
                .compact();

        assertThrows(Exception.class, () -> jwtUtils.extractEmail(forged));
    }

    private static SecretKey signingKey(String base64) {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64));
    }
}
