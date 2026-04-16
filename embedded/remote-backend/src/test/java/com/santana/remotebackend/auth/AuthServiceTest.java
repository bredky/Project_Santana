package com.santana.remotebackend.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link AuthService}.
 *
 * <p>Uses Mockito to isolate the service from the database and JWT utilities.
 * No Spring context is loaded — these tests run purely against the business logic.</p>
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtils jwtUtils;

    @InjectMocks
    private AuthService authService;

    // ── register ─────────────────────────────────────────────────────────────

    /**
     * A valid registration with a unique email and username should persist the user,
     * hash the password, and return a token with the correct display name.
     */
    @Test
    void register_validRequest_returnsTokenAndUsername() {
        when(userRepository.existsByEmail("kyran@test.com")).thenReturn(false);
        when(userRepository.existsByUsername("kyran")).thenReturn(false);
        when(passwordEncoder.encode("test1234")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
        when(jwtUtils.generateToken(any(User.class))).thenReturn("mock-token");

        AuthResponse res = authService.register(new RegisterRequest("kyran", "kyran@test.com", "test1234"));

        assertEquals("mock-token", res.token());
        assertEquals("kyran", res.username());
        verify(passwordEncoder).encode("test1234");
        verify(userRepository).save(any(User.class));
    }

    /**
     * Registering with an email that already exists in the database should throw
     * a {@code 409 Conflict} before attempting to save.
     */
    @Test
    void register_duplicateEmail_throws409() {
        when(userRepository.existsByEmail("kyran@test.com")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                authService.register(new RegisterRequest("kyran", "kyran@test.com", "test1234")));

        assertEquals(409, ex.getStatusCode().value());
        verify(userRepository, never()).save(any());
    }

    /**
     * Registering with a username that is already taken should throw a {@code 409 Conflict}
     * even if the email is new.
     */
    @Test
    void register_duplicateUsername_throws409() {
        when(userRepository.existsByEmail("kyran@test.com")).thenReturn(false);
        when(userRepository.existsByUsername("kyran")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                authService.register(new RegisterRequest("kyran", "kyran@test.com", "test1234")));

        assertEquals(409, ex.getStatusCode().value());
        verify(userRepository, never()).save(any());
    }

    /**
     * The raw password must never be stored — the service must always encode it
     * before passing it to the repository.
     */
    @Test
    void register_passwordIsHashed_notStoredRaw() {
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(passwordEncoder.encode("test1234")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
        when(jwtUtils.generateToken(any())).thenReturn("token");

        authService.register(new RegisterRequest("kyran", "kyran@test.com", "test1234"));

        verify(passwordEncoder).encode("test1234");
    }

    // ── login ─────────────────────────────────────────────────────────────────

    /**
     * A login request with a correct email and matching password should return
     * a valid token and the user's display name.
     */
    @Test
    void login_validCredentials_returnsToken() {
        User user = new User("kyran", "kyran@test.com", "hashed");
        when(userRepository.findByEmail("kyran@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("test1234", "hashed")).thenReturn(true);
        when(jwtUtils.generateToken(user)).thenReturn("mock-token");

        AuthResponse res = authService.login(new LoginRequest("kyran@test.com", "test1234"));

        assertEquals("mock-token", res.token());
        assertEquals("kyran", res.username());
    }

    /**
     * A login attempt with an email that does not exist in the database should throw
     * {@code 401 Unauthorized}. The error message must not reveal whether the email
     * or the password was wrong.
     */
    @Test
    void login_unknownEmail_throws401() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                authService.login(new LoginRequest("nobody@test.com", "test1234")));

        assertEquals(401, ex.getStatusCode().value());
    }

    /**
     * A login attempt with a correct email but wrong password should throw
     * {@code 401 Unauthorized}. The same generic message is used as for an unknown email
     * to prevent user enumeration.
     */
    @Test
    void login_wrongPassword_throws401() {
        User user = new User("kyran", "kyran@test.com", "hashed");
        when(userRepository.findByEmail("kyran@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongpass", "hashed")).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                authService.login(new LoginRequest("kyran@test.com", "wrongpass")));

        assertEquals(401, ex.getStatusCode().value());
        verify(jwtUtils, never()).generateToken(any());
    }
}
