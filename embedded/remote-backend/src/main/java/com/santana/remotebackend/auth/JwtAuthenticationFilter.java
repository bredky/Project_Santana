package com.santana.remotebackend.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Spring Security filter that validates a JWT on every incoming HTTP request.
 *
 * <p>This filter runs exactly once per request (guaranteed by {@link OncePerRequestFilter})
 * and is inserted into the filter chain <em>before</em> Spring's built-in
 * {@code UsernamePasswordAuthenticationFilter} via {@link SecurityConfig}.</p>
 *
 * <p><b>How it works:</b>
 * <ol>
 *   <li>Reads the {@code Authorization} header from the request.</li>
 *   <li>If the header is absent or doesn't start with {@code "Bearer "}, the filter
 *       passes the request through without setting any authentication. Spring Security's
 *       authorization rules then decide whether to allow or reject it.</li>
 *   <li>If a token is present, {@link JwtUtils#isValid(String)} verifies the HMAC signature
 *       and checks that the token hasn't expired.</li>
 *   <li>If the token is valid, the email is extracted from the payload and the corresponding
 *       {@link User} is loaded from the database.</li>
 *   <li>A {@link UsernamePasswordAuthenticationToken} is built from the user and placed in
 *       the {@link SecurityContextHolder} — a thread-local store that marks this request
 *       as authenticated for the rest of its lifecycle.</li>
 * </ol>
 *
 * <p>Once the authentication is set in the context, any controller can retrieve the current
 * user via {@code SecurityContextHolder.getContext().getAuthentication().getPrincipal()}.</p>
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final UserRepository userRepository;

    /**
     * Constructs the filter with its required dependencies.
     *
     * @param jwtUtils       used to validate the token signature and extract the email claim
     * @param userRepository used to load the full {@link User} object from the email
     */
    public JwtAuthenticationFilter(JwtUtils jwtUtils, UserRepository userRepository) {
        this.jwtUtils = jwtUtils;
        this.userRepository = userRepository;
    }

    /**
     * Validates the JWT from the {@code Authorization} header and sets the authenticated
     * principal in the {@link SecurityContextHolder} if the token is valid.
     *
     * @param request  the incoming HTTP request
     * @param response the outgoing HTTP response
     * @param chain    the remaining filter chain to pass the request through
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        // No token present — pass through and let Spring Security's authorization rules decide
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        // Invalid or expired token — pass through unauthenticated
        if (!jwtUtils.isValid(token)) {
            chain.doFilter(request, response);
            return;
        }

        String email = jwtUtils.extractEmail(token);

        // Only set authentication if not already set (prevents double-processing)
        if (email != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            userRepository.findByEmail(email).ifPresent(user -> {
                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(auth);
            });
        }

        chain.doFilter(request, response);
    }
}
