package com.santana.localbackend.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security configuration for the local (Pi) backend.
 *
 * <p>The local backend does not have its own user database or login endpoint.
 * Authentication is handled by JWT tokens issued by the remote cloud backend.
 * This config validates those tokens on every API request using the shared secret.
 *
 * <p><b>Filter chain rules:</b>
 * <ul>
 *   <li>Static pages (login.html, index.html, CSS/JS) — permit all so the browser can load them.</li>
 *   <li>All {@code /api/**} routes — require a valid Bearer token.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;

    /**
     * @param jwtFilter the JWT validator inserted in front of Spring's
     *                  username/password authentication filter
     */
    public SecurityConfig(JwtAuthenticationFilter jwtFilter) {
        this.jwtFilter = jwtFilter;
    }

    /**
     * Configure the HTTP security filter chain.
     *
     * <p>Static resources (login page, dashboard, JS/CSS) are publicly
     * served so the browser can load the SPA before the user authenticates.
     * Everything under {@code /api/**} requires a valid Bearer token; the
     * rest defaults to {@code permitAll} so unrelated endpoints (e.g.
     * actuator) can be added without touching this method.</p>
     *
     * @param http {@link HttpSecurity} builder provided by Spring Security
     * @return the configured filter chain
     * @throws Exception if the filter chain fails to build
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/index.html", "/login.html",
                                         "/custom_tuning.html",
                                         "/*.css", "/*.js", "/*.ico").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll()
                )
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
