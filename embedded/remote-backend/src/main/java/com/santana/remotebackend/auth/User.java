package com.santana.remotebackend.auth;

import jakarta.persistence.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * JPA entity representing a registered user in the Santana system.
 *
 * <p>This class serves two purposes:
 * <ol>
 *   <li><b>Database mapping</b> — maps to the {@code users} table in the remote MySQL database,
 *       storing the user's display name, email, and bcrypt-hashed password.</li>
 *   <li><b>Spring Security identity</b> — implements {@link UserDetails} so Spring Security
 *       can use this object directly as the authenticated principal throughout the request
 *       lifecycle.</li>
 * </ol>
 *
 * <p><b>Important:</b> {@link #getUsername()} returns the user's <em>email</em> (not their
 * display name) because Spring Security uses {@code getUsername()} as the unique login
 * identifier. Use {@link #getDisplayName()} to retrieve the human-readable username.</p>
 *
 * <p>All users are granted {@code ROLE_USER}. No fine-grained roles are implemented yet.</p>
 */
@Entity
@Table(name = "users")
public class User implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Human-readable display name shown in the UI and embedded in JWT claims. */
    @Column(nullable = false, unique = true, length = 64)
    private String username;

    /** Email address — used as the login identifier and the JWT subject claim. */
    @Column(nullable = false, unique = true, length = 128)
    private String email;

    /** BCrypt hash of the user's password. The raw password is never stored. */
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    /** Timestamp set once at creation time. Never updated after insert. */
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    /** Required by JPA — not used directly. */
    public User() {}

    /**
     * Creates a new user with the given display name, email, and pre-hashed password.
     *
     * @param username    the human-readable display name (must be unique)
     * @param email       the email address used for login (must be unique)
     * @param passwordHash the bcrypt hash of the user's raw password
     */
    public User(String username, String email, String passwordHash) {
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    /**
     * Returns the email address, which Spring Security uses as the unique principal identifier.
     *
     * <p>This is intentionally the email, not the display name, because email is what the
     * user provides when logging in. Use {@link #getDisplayName()} for the UI-facing name.</p>
     *
     * @return the user's email address
     */
    @Override
    public String getUsername() {
        return email;
    }

    /**
     * Returns the bcrypt-hashed password. Spring Security uses this to verify login attempts
     * via {@code PasswordEncoder.matches(rawPassword, hash)}.
     *
     * @return the bcrypt password hash
     */
    @Override
    public String getPassword() {
        return passwordHash;
    }

    /**
     * Returns the granted authorities for this user. All users receive {@code ROLE_USER}.
     *
     * @return a singleton list containing {@code ROLE_USER}
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    /** @return the auto-generated database ID */
    public Long getId() { return id; }

    /** @return the human-readable display name (distinct from {@link #getUsername()}) */
    public String getDisplayName() { return username; }

    /** @return the email address used for login */
    public String getEmail() { return email; }

    /** @return the timestamp when this user was created */
    public LocalDateTime getCreatedAt() { return createdAt; }
}
