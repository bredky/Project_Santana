package com.santana.remotebackend.auth;

import com.example.demo.DemoApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link AuthController}.
 *
 * <p>Loads the full Spring application context via {@code @SpringBootTest} with the {@code test}
 * profile (H2 in-memory database). {@link AuthService} and {@link UserRepository} are replaced
 * with Mockito mocks so no real database or JWT generation is required.</p>
 *
 * <p>Spring Security is applied to MockMvc via {@code springSecurity()} so that permit-all rules,
 * filter chain ordering, and 403 behaviour are all exercised as they would be in production.</p>
 */
@SpringBootTest(classes = DemoApplication.class)
@ActiveProfiles("test")
class AuthControllerTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    /** Mocked service — prevents real password hashing and JWT generation during tests. */
    @MockitoBean
    private AuthService authService;

    /**
     * Mocked repository — required by {@link SecurityConfig} which builds a
     * {@code UserDetailsService} from it. Without this mock the context would
     * try to hit the database on every request that carries a JWT.
     */
    @MockitoBean
    private UserRepository userRepository;

    /**
     * Builds MockMvc with the full Spring Security filter chain applied before each test.
     * This ensures 403 responses and permit-all rules behave identically to production.
     */
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    // ── POST /api/auth/register ───────────────────────────────────────────────

    /**
     * A valid registration request should return {@code 201 Created} with a token
     * and the registered username in the response body.
     */
    @Test
    void register_validRequest_returns201WithToken() throws Exception {
        when(authService.register(any(RegisterRequest.class)))
                .thenReturn(new AuthResponse("mock-token", "kyran"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "kyran",
                                  "email": "kyran@test.com",
                                  "password": "test1234"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("mock-token"))
                .andExpect(jsonPath("$.username").value("kyran"));
    }

    /**
     * A registration request with a blank username should be rejected with
     * {@code 400 Bad Request} before reaching the service layer.
     */
    @Test
    void register_blankUsername_returns400() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "",
                                  "email": "kyran@test.com",
                                  "password": "test1234"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    /**
     * A registration request with a malformed email address should be rejected with
     * {@code 400 Bad Request} and an error message describing the field violation.
     */
    @Test
    void register_invalidEmail_returns400() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "kyran",
                                  "email": "notanemail",
                                  "password": "test1234"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    /**
     * A registration request with a password shorter than 8 characters should be
     * rejected with {@code 400 Bad Request}.
     */
    @Test
    void register_shortPassword_returns400() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "kyran",
                                  "email": "kyran@test.com",
                                  "password": "short"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    /**
     * Attempting to register with an email that is already in use should return
     * {@code 409 Conflict} with an error message.
     */
    @Test
    void register_duplicateEmail_returns409() throws Exception {
        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new ResponseStatusException(CONFLICT, "Email already in use"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "kyran2",
                                  "email": "kyran@test.com",
                                  "password": "test1234"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Email already in use"));
    }

    // ── POST /api/auth/login ──────────────────────────────────────────────────

    /**
     * A login request with a correct email and password should return {@code 200 OK}
     * with a token and the user's display name.
     */
    @Test
    void login_validCredentials_returns200WithToken() throws Exception {
        when(authService.login(any(LoginRequest.class)))
                .thenReturn(new AuthResponse("mock-token", "kyran"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "kyran@test.com",
                                  "password": "test1234"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("mock-token"))
                .andExpect(jsonPath("$.username").value("kyran"));
    }

    /**
     * A login request with an incorrect password should return {@code 401 Unauthorized}
     * with a generic error message that does not reveal which field was wrong.
     */
    @Test
    void login_wrongPassword_returns401() throws Exception {
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new ResponseStatusException(UNAUTHORIZED, "Invalid credentials"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "kyran@test.com",
                                  "password": "wrongpass"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid credentials"));
    }

    /**
     * A login request for an email that does not exist should return {@code 401 Unauthorized}
     * with the same generic message as a wrong password — preventing user enumeration.
     */
    @Test
    void login_unknownEmail_returns401() throws Exception {
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new ResponseStatusException(UNAUTHORIZED, "Invalid credentials"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "nobody@test.com",
                                  "password": "test1234"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid credentials"));
    }

    // ── Security filter chain ─────────────────────────────────────────────────

    /**
     * Any request to a non-permit-all endpoint without a Bearer token should be
     * rejected with {@code 403 Forbidden} by Spring Security before reaching any controller.
     */
    @Test
    void protectedEndpoint_withoutToken_returns403() throws Exception {
        mockMvc.perform(get("/api/anything"))
                .andExpect(status().isForbidden());
    }

    /**
     * The {@code POST /api/logs/sync} endpoint is explicitly permit-all so the Pi
     * can push logs without authentication. A request without a token should not be
     * blocked by Spring Security (it may still fail for other reasons such as missing body).
     */
    @Test
    void logsSync_withoutToken_isNotBlockedBySecurity() throws Exception {
        mockMvc.perform(post("/api/logs/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "deviceId": "pi-001",
                                  "message": "test"
                                }
                                """))
                .andExpect(result ->
                        assertNotEquals(403, result.getResponse().getStatus(),
                                "Expected /api/logs/sync to be permit-all but got 403"));
    }
}
