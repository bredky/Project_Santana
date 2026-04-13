package com.santana.remotebackend.auth;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller exposing the user authentication endpoints.
 *
 * <p>Both endpoints are permit-all in {@link SecurityConfig} — no token is required to
 * register or log in. All business logic is delegated to {@link AuthService}.</p>
 *
 * <p>Validation is triggered by {@code @Valid} on each request body parameter. If any
 * constraint defined in {@link RegisterRequest} or {@link LoginRequest} is violated,
 * {@link GlobalExceptionHandler} catches the resulting exception and returns a
 * {@code 400 Bad Request} with a JSON error body before this controller is reached.</p>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    /**
     * Constructs the controller with its required service dependency.
     *
     * @param authService the service that handles registration and login logic
     */
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Registers a new user account and returns a signed JWT.
     *
     * <p>The client can immediately use the returned token to access protected endpoints
     * without a separate login step.</p>
     *
     * @param req the validated registration request body ({@code username}, {@code email}, {@code password})
     * @return {@code 201 Created} with an {@link AuthResponse} containing the token and username,
     *         or {@code 400 Bad Request} if validation fails,
     *         or {@code 409 Conflict} if the email or username is already taken
     */
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(req));
    }

    /**
     * Authenticates an existing user and returns a fresh signed JWT.
     *
     * @param req the validated login request body ({@code email}, {@code password})
     * @return {@code 200 OK} with an {@link AuthResponse} containing the token and username,
     *         or {@code 400 Bad Request} if validation fails,
     *         or {@code 401 Unauthorized} if the credentials are incorrect
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        return ResponseEntity.ok(authService.login(req));
    }
}
