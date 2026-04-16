package com.santana.remotebackend.auth;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Global exception handler that converts exceptions into structured JSON error responses.
 *
 * <p>Without this handler, Spring returns empty response bodies for errors like
 * {@code 400 Bad Request} and {@code 409 Conflict}, making it impossible for clients
 * to understand what went wrong. This class intercepts those exceptions and returns
 * a consistent {@code {"error": "..."}} JSON body.</p>
 *
 * <p>Handles two exception types:
 * <ul>
 *   <li>{@link ResponseStatusException} — thrown explicitly by {@link AuthService} for
 *       business rule violations (duplicate email → 409, wrong password → 401, etc.)</li>
 *   <li>{@link MethodArgumentNotValidException} — thrown automatically by Spring when
 *       a {@code @Valid} annotated request body fails Bean Validation constraints
 *       (blank username, bad email format, short password → 400)</li>
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Handles {@link ResponseStatusException} thrown by service layer code.
     *
     * <p>Returns the HTTP status from the exception and the reason string as the
     * error message. For example, {@code 409 Conflict} with reason
     * {@code "Email already in use"} becomes:
     * <pre>{@code {"error": "Email already in use"}}</pre>
     *
     * @param ex the exception thrown by service layer business logic
     * @return a {@link ResponseEntity} with the exception's status code and a JSON error body
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleResponseStatus(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode())
                .body(Map.of("error", ex.getReason() != null ? ex.getReason() : ex.getMessage()));
    }

    /**
     * Handles Bean Validation failures triggered by {@code @Valid} on controller parameters.
     *
     * <p>Collects all field-level constraint violations into a single comma-separated string.
     * For example, submitting a blank username and an invalid email produces:
     * <pre>{@code {"error": "username: must not be blank, email: must be a well-formed email address"}}</pre>
     *
     * @param ex the validation exception containing one or more field errors
     * @return {@code 400 Bad Request} with a JSON body describing all violated constraints
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return ResponseEntity.badRequest().body(Map.of("error", message));
    }
}
