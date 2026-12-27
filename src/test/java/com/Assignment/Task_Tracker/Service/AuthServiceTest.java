package com.Assignment.Task_Tracker.Service;

import com.Assignment.Task_Tracker.DTO.AuthResponse;
import com.Assignment.Task_Tracker.DTO.LoginRequest;
import com.Assignment.Task_Tracker.DTO.RegisterRequest;
import com.Assignment.Task_Tracker.Entity.User;
import com.Assignment.Task_Tracker.Exception.BadRequestException;
import com.Assignment.Task_Tracker.Repository.UserRepository;
import com.Assignment.Task_Tracker.Security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtUtil jwtUtil;
    @InjectMocks private AuthService authService;

    private RegisterRequest registerRequest() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("ajay");
        request.setEmail("ajay@example.com");
        request.setPassword("secret123");
        request.setFirstName("Ajay");
        request.setLastName("Adire");
        return request;
    }

    @Test
    void register_withNewUser_hashesPasswordAndReturnsToken() {
        when(userRepository.existsByEmail("ajay@example.com")).thenReturn(false);
        when(userRepository.existsByUsername("ajay")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User saved = inv.getArgument(0);
            saved.setId("user-1");
            return saved;
        });
        when(jwtUtil.generateToken("user-1")).thenReturn("jwt-token");

        AuthResponse response = authService.register(registerRequest());

        assertEquals("jwt-token", response.getToken());
        verify(passwordEncoder).encode("secret123");
    }

    @Test
    void register_withDuplicateEmail_throwsBadRequest() {
        when(userRepository.existsByEmail("ajay@example.com")).thenReturn(true);

        assertThrows(BadRequestException.class, () -> authService.register(registerRequest()));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void register_withDuplicateUsername_throwsBadRequest() {
        when(userRepository.existsByEmail("ajay@example.com")).thenReturn(false);
        when(userRepository.existsByUsername("ajay")).thenReturn(true);

        assertThrows(BadRequestException.class, () -> authService.register(registerRequest()));
    }

    @Test
    void login_withWrongPassword_throwsBadRequest() {
        User user = User.builder().id("user-1").email("ajay@example.com").password("hashed").build();
        when(userRepository.findByEmail("ajay@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        LoginRequest request = new LoginRequest();
        request.setEmail("ajay@example.com");
        request.setPassword("wrong");

        assertThrows(BadRequestException.class, () -> authService.login(request));
        verify(jwtUtil, never()).generateToken(any());
    }

    @Test
    void login_withUnknownEmail_throwsBadRequest() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        LoginRequest request = new LoginRequest();
        request.setEmail("nobody@example.com");
        request.setPassword("x");

        assertThrows(BadRequestException.class, () -> authService.login(request));
    }

    @Test
    void login_withCorrectPassword_returnsToken() {
        User user = User.builder().id("user-1").username("ajay").email("ajay@example.com").password("hashed").build();
        when(userRepository.findByEmail("ajay@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret123", "hashed")).thenReturn(true);
        when(jwtUtil.generateToken("user-1")).thenReturn("jwt-token");

        LoginRequest request = new LoginRequest();
        request.setEmail("ajay@example.com");
        request.setPassword("secret123");

        assertEquals("jwt-token", authService.login(request).getToken());
    }
}
