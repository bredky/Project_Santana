package com.santana.remotebackend.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Business logic for user registration and login.
 *
 * <p>This service is the only place in the codebase that handles raw passwords.
 * It immediately encodes them with BCrypt before persistence — the raw password
 * is never written to the database or logged anywhere.</p>
 *
 * <p>Both register and login return an {@link AuthResponse} containing a signed JWT.
 * The server does not store the token — authentication is stateless. Every subsequent
 * request must carry the token in the {@code Authorization: Bearer} header.</p>
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;

    /**
     * Constructs the service with its required dependencies.
     *
     * @param userRepository  repository for persisting and querying users
     * @param passwordEncoder BCrypt encoder used to hash passwords before saving
     * @param jwtUtils        utility for generating signed JWTs after successful auth
     */
    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtUtils jwtUtils) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
    }

    /**
     * Registers a new user and returns a JWT so they are immediately authenticated.
     *
     * <p>Steps:
     * <ol>
     *   <li>Check if the email is already in use — throws {@code 409 Conflict} if so.</li>
     *   <li>Check if the username is already taken — throws {@code 409 Conflict} if so.</li>
     *   <li>BCrypt-hash the raw password.</li>
     *   <li>Save the new {@link User} to the database.</li>
     *   <li>Generate and return a signed JWT for the new user.</li>
     * </ol>
     *
     * @param req the registration request containing username, email, and raw password
     * @return an {@link AuthResponse} with a signed JWT and the user's display name
     * @throws ResponseStatusException {@code 409 Conflict} if email or username is already taken
     */
    public AuthResponse register(RegisterRequest req) {
        if (userRepository.existsByEmail(req.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already in use");
        }
        if (userRepository.existsByUsername(req.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already taken");
        }

        User user = new User(req.username(), req.email(), passwordEncoder.encode(req.password()));
        userRepository.save(user);

        return new AuthResponse(jwtUtils.generateToken(user), user.getDisplayName());
    }

    /**
     * Authenticates an existing user and returns a fresh JWT.
     *
     * <p>Steps:
     * <ol>
     *   <li>Load the user by email — throws {@code 401 Unauthorized} if not found.
     *       The same error is used whether the email doesn't exist or the password is wrong,
     *       to prevent user enumeration attacks.</li>
     *   <li>Verify the raw password against the stored BCrypt hash.</li>
     *   <li>Generate and return a signed JWT for the authenticated user.</li>
     * </ol>
     *
     * @param req the login request containing email and raw password
     * @return an {@link AuthResponse} with a signed JWT and the user's display name
     * @throws ResponseStatusException {@code 401 Unauthorized} if credentials are invalid
     */
    public AuthResponse login(LoginRequest req) {
        User user = userRepository.findByEmail(req.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));

        if (!passwordEncoder.matches(req.password(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }

        return new AuthResponse(jwtUtils.generateToken(user), user.getDisplayName());
    }
}
