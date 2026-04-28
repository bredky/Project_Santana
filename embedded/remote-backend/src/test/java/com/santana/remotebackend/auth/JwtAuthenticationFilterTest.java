package com.santana.remotebackend.auth;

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
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link JwtAuthenticationFilter}.
 *
 * <p>The filter has two responsibilities and both must be exercised:
 * <ol>
 *   <li>Always pass the request through the filter chain — even when the token is
 *       missing or invalid — so Spring Security's authorization rules get a chance
 *       to apply.</li>
 *   <li>Populate {@link SecurityContextHolder} with a {@code UsernamePasswordAuthenticationToken}
 *       only when the {@code Authorization} header carries a valid {@code Bearer} token whose
 *       {@code sub} claim matches a known {@link User}.</li>
 * </ol>
 *
 * <p>{@link SecurityContextHolder} is thread-local, so each test clears it in
 * {@link #clearSecurityContext()} to avoid leaking the authenticated principal into the
 * next test.</p>
 */
@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtUtils jwtUtils;

    @Mock
    private UserRepository userRepository;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain chain;

    @InjectMocks
    private JwtAuthenticationFilter filter;

    /**
     * SecurityContextHolder uses thread-local storage by default, so an authenticated
     * principal set in one test will leak into the next. Clearing it after each test
     * keeps the suite independent of execution order.
     */
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // ── Pass-through behaviour ───────────────────────────────────────────────

    /**
     * When no Authorization header is present, the filter must not touch the
     * security context and must still hand the request off to the rest of the
     * filter chain so Spring Security can decide whether to allow it.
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
     * Headers that don't begin with the literal {@code "Bearer "} prefix should be
     * ignored — JwtUtils must not even be invoked.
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
     * If the token fails {@link JwtUtils#isValid(String)} (expired, tampered,
     * malformed) the filter must pass the request through unauthenticated rather
     * than 401-ing on the spot. extractEmail must NOT be called because that
     * would attempt to parse a token already known to be invalid.
     */
    @Test
    void invalidToken_passesThroughWithoutAuthentication() throws ServletException, IOException {
        when(request.getHeader("Authorization")).thenReturn("Bearer bad.token.here");
        when(jwtUtils.isValid("bad.token.here")).thenReturn(false);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(jwtUtils).isValid("bad.token.here");
        verify(jwtUtils, never()).extractEmail(any());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    /**
     * If the token is valid but no user with that email exists in the database, the
     * filter must not block the request and must not set authentication. The user
     * may have been deleted between issue and use.
     */
    @Test
    void validToken_unknownUser_passesThroughWithoutAuthentication() throws ServletException, IOException {
        when(request.getHeader("Authorization")).thenReturn("Bearer valid.token");
        when(jwtUtils.isValid("valid.token")).thenReturn(true);
        when(jwtUtils.extractEmail("valid.token")).thenReturn("ghost@test.com");
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    // ── Authentication population ────────────────────────────────────────────

    /**
     * When everything lines up — Bearer header, valid token, user exists — the filter
     * must place the {@link User} into the {@link SecurityContextHolder} as the
     * authenticated principal so downstream controllers see the request as logged in.
     */
    @Test
    void validToken_knownUser_populatesSecurityContext() throws ServletException, IOException {
        User user = new User("kyran", "kyran@test.com", "hashed");

        when(request.getHeader("Authorization")).thenReturn("Bearer good.token");
        when(jwtUtils.isValid("good.token")).thenReturn(true);
        when(jwtUtils.extractEmail("good.token")).thenReturn("kyran@test.com");
        when(userRepository.findByEmail("kyran@test.com")).thenReturn(Optional.of(user));

        filter.doFilter(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals(user, auth.getPrincipal());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_USER")));
        verify(chain).doFilter(request, response);
    }

    /**
     * If the security context already holds an authentication (set upstream by a
     * different filter), the JWT filter must not overwrite it. The chain must
     * still be invoked so request processing continues.
     */
    @Test
    void existingAuthentication_isNotOverwritten() throws ServletException, IOException {
        User existingUser = new User("alice", "alice@test.com", "hashed");
        Authentication existingAuth =
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        existingUser, null, existingUser.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(existingAuth);

        when(request.getHeader("Authorization")).thenReturn("Bearer different.token");
        when(jwtUtils.isValid("different.token")).thenReturn(true);
        when(jwtUtils.extractEmail("different.token")).thenReturn("kyran@test.com");

        filter.doFilter(request, response, chain);

        assertSame(existingAuth, SecurityContextHolder.getContext().getAuthentication(),
                "Filter must not overwrite an authentication set upstream");
        verify(chain).doFilter(request, response);
        verify(userRepository, never()).findByEmail(any());
    }
}
