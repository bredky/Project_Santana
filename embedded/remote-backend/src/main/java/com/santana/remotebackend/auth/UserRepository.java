package com.santana.remotebackend.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * JPA repository for {@link User} entities.
 *
 * <p>Spring Data JPA generates all SQL at startup from the method names below.
 * No manual queries are required.</p>
 *
 * <p>Used by:
 * <ul>
 *   <li>{@link AuthService} — to check for duplicate emails/usernames and load users on login</li>
 *   <li>{@link SecurityConfig} — to build the {@code UserDetailsService} bean that loads a user
 *       by email when validating a JWT on each incoming request</li>
 *   <li>{@link JwtAuthenticationFilter} — to load the full {@link User} object from the email
 *       extracted from a valid JWT</li>
 * </ul>
 * </p>
 */
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Finds a user by their email address.
     *
     * <p>Used during login to load the user before verifying their password,
     * and during JWT filter processing to resolve the authenticated principal.</p>
     *
     * @param email the email address to look up
     * @return an {@link Optional} containing the user if found, or empty if not
     */
    Optional<User> findByEmail(String email);

    /**
     * Checks whether a user with the given email already exists.
     *
     * <p>Used during registration to return a {@code 409 Conflict} before
     * attempting to insert a duplicate row.</p>
     *
     * @param email the email address to check
     * @return {@code true} if a user with this email exists, {@code false} otherwise
     */
    boolean existsByEmail(String email);

    /**
     * Checks whether a user with the given display name already exists.
     *
     * <p>Used during registration to prevent duplicate usernames in the system.</p>
     *
     * @param username the display name to check
     * @return {@code true} if a user with this username exists, {@code false} otherwise
     */
    boolean existsByUsername(String username);
}
