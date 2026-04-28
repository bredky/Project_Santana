package com.santana.remotebackend.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Spring Security configuration for the remote backend.
 *
 * <p>This class defines the security filter chain, the password encoder, and the
 * {@code UserDetailsService} bean that Spring Security uses to load users by email
 * when validating JWTs on incoming requests.</p>
 *
 * <p><b>Filter chain rules:</b>
 * <ul>
 *   <li>{@code /api/auth/**} — permit all (register and login must be publicly accessible)</li>
 *   <li>{@code /api/logs/sync} — permit all (the Raspberry Pi pushes logs without a user account)</li>
 *   <li>Everything else — requires a valid Bearer token in the {@code Authorization} header</li>
 * </ul>
 *
 * <p><b>Design decisions:</b>
 * <ul>
 *   <li>CSRF is disabled — the API is stateless and consumed by non-browser clients and JS fetch calls.</li>
 *   <li>HTTP Basic and form login are explicitly disabled — this API uses JWT only.</li>
 *   <li>Sessions are stateless — Spring never creates or reads an HTTP session.
 *       Every request must carry its own JWT.</li>
 *   <li>{@link JwtAuthenticationFilter} is inserted before
 *       {@code UsernamePasswordAuthenticationFilter} so JWT auth runs first.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;
    private final UserRepository userRepository;

    /**
     * Constructs the security configuration with its required dependencies.
     *
     * @param jwtFilter      the custom JWT filter inserted into the security chain
     * @param userRepository used to build the {@link UserDetailsService} bean
     */
    public SecurityConfig(JwtAuthenticationFilter jwtFilter, UserRepository userRepository) {
        this.jwtFilter = jwtFilter;
        this.userRepository = userRepository;
    }

    /**
     * Defines the HTTP security filter chain applied to all incoming requests.
     *
     * @param http the {@link HttpSecurity} builder provided by Spring Security
     * @return the configured {@link SecurityFilterChain}
     * @throws Exception if the security configuration fails to build
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/api/logs/sync").permitAll()
                        .requestMatchers("/api/device/**").permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    /**
     * Exposes a {@link UserDetailsService} bean that loads a {@link User} by email.
     *
     * <p>This bean replaces Spring Boot's auto-configured {@code inMemoryUserDetailsManager},
     * which would otherwise create a random password on startup and interfere with JWT auth.
     * It is also used internally by Spring Security when it needs to resolve a principal
     * from a username (email) during authentication processing.</p>
     *
     * @return a {@link UserDetailsService} backed by {@link UserRepository}
     */
    @Bean
    public UserDetailsService userDetailsService() {
        return email -> userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));
    }

    /**
     * Provides the {@link PasswordEncoder} bean used throughout the application.
     *
     * <p>BCrypt is used because it is intentionally slow (adjustable cost factor),
     * uses a random salt per hash, and is resistant to rainbow table attacks.
     * The same encoder instance is used in {@link AuthService} to hash passwords
     * on registration and verify them on login.</p>
     *
     * @return a {@link BCryptPasswordEncoder} with the default cost factor (10)
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Permissive CORS policy required for browser-based dashboards.
     *
     * <p>Allows any origin pattern so the dashboard can be served from the
     * Pi while talking to the remote API, allows credentials so the
     * Authorization header survives the cross-origin request, and exposes
     * the standard REST verbs. Tighten this if the remote API is ever
     * fronted by a known set of origins.</p>
     *
     * @return a {@link CorsConfigurationSource} applied to all paths
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
