package com.santana.localbackend.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the local backend's {@link JwtAuthenticationFilter}.
 *
 * <p>The local filter differs from the remote one in two ways:
 * <ul>
 *   <li>It does not consult a database — there is no user table on the Pi. The
 *       email from the token is used directly as the principal.</li>
 *   <li>The granted authority is hard-coded to {@code ROLE_USER}.</li>
 * </ul>
 * Otherwise the behaviour is identical: pass-through on missing/invalid tokens,
 * populate {@link SecurityContextHolder} on a valid one.</p>
 */
@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtUtils jwtUtils;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain chain;

    @InjectMocks
    private JwtAuthenticationFilter filter;

    /**
     * Clears the thread-local security context so authentication set in one test
     * does not leak into the next one.
     */
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // ── Pass-through behaviour ───────────────────────────────────────────────

    /**
     * No Authorization header → request is passed through without authentication
     * and {@link JwtUtils} must not even be invoked.
     */
    @Test
    void noAuthHeader_passesThroughWithoutAuthentication() throws ServletException, IOException {
        when(request.getHeader("Authorization")).thenReturn(null);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(jwtUtils);
    }

    /**
     * Non-Bearer schemes (e.g. Basic auth) must be ignored — only the Bearer
     * branch of the filter does anything.
     */
    @Test
    void nonBearerHeader_passesThroughWithoutAuthentication() throws ServletException, IOException {
        when(request.getHeader("Authorization")).thenReturn("Basic dXNlcjpwYXNz");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(jwtUtils);
    }

    /**
     * An invalid token (expired, tampered, signed with a different key) must
     * not authenticate the request. extractEmail must not be called for a token
     * already proven invalid.
     */
    @Test
    void invalidToken_passesThroughWithoutAuthentication() throws ServletException, IOException {
        when(request.getHeader("Authorization")).thenReturn("Bearer expired.token");
        when(jwtUtils.isValid("expired.token")).thenReturn(false);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(jwtUtils).isValid("expired.token");
        verify(jwtUtils, never()).extractEmail(any());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    // ── Authentication population ────────────────────────────────────────────

    /**
     * A valid Bearer token must populate the security context with an authentication
     * whose principal is the email string and whose authority is {@code ROLE_USER}.
     */
    @Test
    void validToken_setsEmailAsPrincipalWithRoleUser() throws ServletException, IOException {
        when(request.getHeader("Authorization")).thenReturn("Bearer good.token");
        when(jwtUtils.isValid("good.token")).thenReturn(true);
        when(jwtUtils.extractEmail("good.token")).thenReturn("kyran@test.com");

        filter.doFilter(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("kyran@test.com", auth.getPrincipal());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_USER")));
        verify(chain).doFilter(request, response);
    }

    /**
     * If the token validates but extractEmail returns null (an edge case the
     * production code defends against), authentication must not be set.
     */
    @Test
    void validTokenWithNullEmail_doesNotAuthenticate() throws ServletException, IOException {
        when(request.getHeader("Authorization")).thenReturn("Bearer odd.token");
        when(jwtUtils.isValid("odd.token")).thenReturn(true);
        when(jwtUtils.extractEmail("odd.token")).thenReturn(null);

        filter.doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(request, response);
    }

    /**
     * If an authentication is already in the security context (set by a filter
     * higher up the chain), the JWT filter must not overwrite it.
     */
    @Test
    void existingAuthentication_isNotOverwritten() throws ServletException, IOException {
        Authentication existing =
                new UsernamePasswordAuthenticationToken(
                        "alice@test.com", null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER")));
        SecurityContextHolder.getContext().setAuthentication(existing);

        when(request.getHeader("Authorization")).thenReturn("Bearer other.token");
        when(jwtUtils.isValid("other.token")).thenReturn(true);
        when(jwtUtils.extractEmail("other.token")).thenReturn("kyran@test.com");

        filter.doFilter(request, response, chain);

        assertSame(existing, SecurityContextHolder.getContext().getAuthentication(),
                "Filter must not overwrite an authentication set upstream");
        verify(chain).doFilter(request, response);
    }
}
