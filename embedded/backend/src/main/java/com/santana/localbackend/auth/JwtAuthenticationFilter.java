package com.santana.localbackend.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * JWT authentication filter for the local backend.
 *
 * Unlike the remote backend's filter, this one does NOT look up the user in a
 * local database — there is no user table on the Pi. Instead it trusts the
 * claims inside the token (which was already signed by the remote backend's
 * shared secret) and sets the email as the principal.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;

    /**
     * @param jwtUtils utility that verifies token signatures and extracts the email claim
     */
    public JwtAuthenticationFilter(JwtUtils jwtUtils) {
        this.jwtUtils = jwtUtils;
    }

    /**
     * Validate the {@code Authorization: Bearer} token and, when valid, mark
     * the request as authenticated by placing a {@link UsernamePasswordAuthenticationToken}
     * in the {@link SecurityContextHolder}.
     *
     * <p>Requests without a token, with a malformed token, or with an
     * expired/invalid token are passed through unauthenticated — Spring
     * Security's authorization rules then decide whether to allow them.</p>
     *
     * @param request  incoming HTTP request
     * @param response outgoing HTTP response
     * @param chain    remaining filter chain
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        if (!jwtUtils.isValid(token)) {
            chain.doFilter(request, response);
            return;
        }

        String email = jwtUtils.extractEmail(token);

        if (email != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(
                            email, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
            auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(auth);
        }

        chain.doFilter(request, response);
    }
}
