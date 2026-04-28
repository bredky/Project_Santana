package com.santana.remotebackend.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link GlobalExceptionHandler}.
 *
 * <p>The handler is a {@code @RestControllerAdvice} but it has no Spring-level
 * collaborators, so each handler method can be invoked directly with a hand-built
 * exception. This exercises the response-shaping logic without booting the
 * application context.</p>
 */
class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
    }

    // ── handleResponseStatus ─────────────────────────────────────────────────

    /**
     * A {@link ResponseStatusException} with a reason must produce a response
     * carrying the same status code and a body of {@code {"error": "<reason>"}}.
     */
    @Test
    void responseStatus_withReason_returnsStatusAndError() {
        var ex = new ResponseStatusException(HttpStatus.CONFLICT, "Email already in use");

        ResponseEntity<Map<String, String>> result = handler.handleResponseStatus(ex);

        assertEquals(HttpStatus.CONFLICT, result.getStatusCode());
        assertNotNull(result.getBody());
        assertEquals("Email already in use", result.getBody().get("error"));
    }

    /**
     * The handler must propagate every possible status code, not just 400-class
     * ones — verified here with a 401 to mirror the wrong-password path.
     */
    @Test
    void responseStatus_unauthorized_propagates401() {
        var ex = new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");

        ResponseEntity<Map<String, String>> result = handler.handleResponseStatus(ex);

        assertEquals(HttpStatus.UNAUTHORIZED, result.getStatusCode());
        assertEquals("Invalid credentials", result.getBody().get("error"));
    }

    /**
     * When the exception has no reason (the constructor that takes only a status),
     * the handler must fall back to {@code ex.getMessage()} so the body is never
     * a null value masquerading as a JSON object.
     */
    @Test
    void responseStatus_withoutReason_fallsBackToMessage() {
        var ex = new ResponseStatusException(HttpStatus.BAD_REQUEST);

        ResponseEntity<Map<String, String>> result = handler.handleResponseStatus(ex);

        assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
        assertNotNull(result.getBody());
        String error = result.getBody().get("error");
        assertNotNull(error, "Body should never carry a null error value");
        assertFalse(error.isBlank(), "Falling back to message should produce a non-blank string");
    }

    // ── handleValidation ─────────────────────────────────────────────────────

    /**
     * A single field error must be flattened into a {@code "field: message"}
     * string and returned with a 400 status.
     */
    @Test
    void validation_singleFieldError_returns400WithFieldAndMessage() {
        var binding = new BeanPropertyBindingResult(new Object(), "registerRequest");
        binding.addError(new FieldError("registerRequest", "username", "must not be blank"));
        var ex = mock(MethodArgumentNotValidException.class);
        when(ex.getBindingResult()).thenReturn(binding);

        ResponseEntity<Map<String, String>> result = handler.handleValidation(ex);

        assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
        assertEquals("username: must not be blank", result.getBody().get("error"));
    }

    /**
     * Multiple field errors must be joined with {@code ", "} in stable order so
     * clients can show every constraint violation in one response.
     */
    @Test
    void validation_multipleFieldErrors_areCommaJoined() {
        BindingResult binding = new BeanPropertyBindingResult(new Object(), "registerRequest");
        binding.addError(new FieldError("registerRequest", "username", "must not be blank"));
        binding.addError(new FieldError("registerRequest", "email", "must be a well-formed email address"));
        var ex = mock(MethodArgumentNotValidException.class);
        when(ex.getBindingResult()).thenReturn(binding);

        ResponseEntity<Map<String, String>> result = handler.handleValidation(ex);

        assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
        String error = result.getBody().get("error");
        assertTrue(error.contains("username: must not be blank"));
        assertTrue(error.contains("email: must be a well-formed email address"));
        assertTrue(error.contains(", "), "Field errors must be comma-separated");
    }

    /**
     * If {@code @Valid} fires but somehow yields no field errors (e.g. only
     * object-level errors), the handler must still respond with a non-null body
     * — never expose a raw null map to the client.
     */
    @Test
    void validation_noFieldErrors_returnsEmptyErrorString() {
        BindingResult binding = new BeanPropertyBindingResult(new Object(), "registerRequest");
        var ex = mock(MethodArgumentNotValidException.class);
        when(ex.getBindingResult()).thenReturn(binding);

        ResponseEntity<Map<String, String>> result = handler.handleValidation(ex);

        assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
        assertNotNull(result.getBody());
        assertTrue(result.getBody().containsKey("error"));
        assertEquals("", result.getBody().get("error"));
    }
}
