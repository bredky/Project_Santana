package com.santana.localbackend.auth;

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
 * Unit tests for the local backend's {@link JwtUtils}, which is a validate-only
 * utility — tokens are issued by the remote backend and verified here using the
 * same shared secret.
 *
 * <p>Tests build tokens directly with {@link Jwts#builder()} (mimicking what the
 * remote backend would do) so we can exercise both happy and adversarial paths
 * without spinning up the remote service.</p>
 */
class JwtUtilsTest {

    /** Same base64 key used in {@code application-test.properties} on both backends. */
    private static final String SECRET =
            "c2FudGFuYS1qd3Qtc2VjcmV0LWtleS1mb3ItcHJvamVjdC1zYW50YW5hLTIwMjYhISE=";

    /** A different valid 256-bit key used for forged-token negative tests. */
    private static final String OTHER_SECRET =
            "ZGlmZmVyZW50LXNlY3JldC1mb3ItdGVzdGluZy10YW1wZXJlZC10b2tlbnMtMjAyNiE=";

    private JwtUtils jwtUtils;

    @BeforeEach
    void setUp() {
        jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "secret", SECRET);
    }

    // ── isValid ──────────────────────────────────────────────────────────────

    /** A token signed with the shared secret and not yet expired must validate. */
    @Test
    void isValid_withFreshToken_returnsTrue() {
        String token = signedToken("kyran@test.com", SECRET, 60_000L);

        assertTrue(jwtUtils.isValid(token));
    }

    /**
     * A token signed with a different key must be rejected — this is the core
     * security property the JWT filter relies on.
     */
    @Test
    void isValid_withDifferentSecret_returnsFalse() {
        String forged = signedToken("attacker@test.com", OTHER_SECRET, 60_000L);

        assertFalse(jwtUtils.isValid(forged));
    }

    /** Expired tokens must be rejected even if they were originally signed correctly. */
    @Test
    void isValid_withExpiredToken_returnsFalse() {
        String expired = signedToken("kyran@test.com", SECRET, -1_000L);

        assertFalse(jwtUtils.isValid(expired));
    }

    /** Garbage input must return false rather than propagate a parsing exception. */
    @Test
    void isValid_withMalformedToken_returnsFalse() {
        assertFalse(jwtUtils.isValid("not.a.real.token"));
    }

    /** Empty input must be handled defensively. */
    @Test
    void isValid_withEmptyToken_returnsFalse() {
        assertFalse(jwtUtils.isValid(""));
    }

    /**
     * Tampering with the middle (payload) segment invalidates the HMAC, so the
     * filter must reject the resulting token.
     */
    @Test
    void isValid_withTamperedPayload_returnsFalse() {
        String token = signedToken("kyran@test.com", SECRET, 60_000L);
        String[] parts = token.split("\\.");
        assertEquals(3, parts.length, "Expected a 3-part JWT");

        String tamperedPayload = parts[1].substring(0, parts[1].length() - 1)
                + (parts[1].endsWith("A") ? "B" : "A");
        String tampered = parts[0] + "." + tamperedPayload + "." + parts[2];

        assertFalse(jwtUtils.isValid(tampered));
    }

    // ── extractEmail ─────────────────────────────────────────────────────────

    /** extractEmail must return the {@code sub} claim verbatim. */
    @Test
    void extractEmail_returnsSubjectClaim() {
        String token = signedToken("kyran@test.com", SECRET, 60_000L);

        assertEquals("kyran@test.com", jwtUtils.extractEmail(token));
    }

    /**
     * extractEmail must throw when the signature does not match — protects callers
     * from accidentally trusting unverified claims.
     */
    @Test
    void extractEmail_onForgedToken_throws() {
        String forged = signedToken("attacker@test.com", OTHER_SECRET, 60_000L);

        assertThrows(Exception.class, () -> jwtUtils.extractEmail(forged));
    }

    private static String signedToken(String subject, String base64Secret, long lifetimeMs) {
        return Jwts.builder()
                .subject(subject)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + lifetimeMs))
                .signWith(signingKey(base64Secret))
                .compact();
    }

    private static SecretKey signingKey(String base64) {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64));
    }
}
