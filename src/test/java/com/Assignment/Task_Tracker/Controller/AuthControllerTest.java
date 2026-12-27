package com.Assignment.Task_Tracker.Controller;

import com.Assignment.Task_Tracker.DTO.AuthResponse;
import com.Assignment.Task_Tracker.DTO.LoginRequest;
import com.Assignment.Task_Tracker.DTO.RegisterRequest;
import com.Assignment.Task_Tracker.DTO.UserResponse;
import com.Assignment.Task_Tracker.Exception.BadRequestException;
import com.Assignment.Task_Tracker.Security.JwtUtil;
import com.Assignment.Task_Tracker.Service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@WithMockUser
class AuthControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private AuthService authService;
    @MockitoBean private JwtUtil jwtUtil;

    private AuthResponse sampleAuthResponse() {
        return new AuthResponse("ok",
                new UserResponse("user-1", "ajay", "ajay@example.com", "Ajay", "Adire", null),
                "jwt-token");
    }

    @Test
    void register_withValidBody_returnsToken() throws Exception {
        when(authService.register(any(RegisterRequest.class))).thenReturn(sampleAuthResponse());

        RegisterRequest request = new RegisterRequest();
        request.setUsername("ajay");
        request.setEmail("ajay@example.com");
        request.setPassword("secret123");

        mockMvc.perform(post("/api/v1/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-token"));
    }

    @Test
    void register_withShortPassword_returnsBadRequest() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("ajay");
        request.setEmail("ajay@example.com");
        request.setPassword("123");

        mockMvc.perform(post("/api/v1/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void login_withInvalidCredentials_returnsBadRequest() throws Exception {
        when(authService.login(any(LoginRequest.class))).thenThrow(new BadRequestException("Invalid email or password"));

        LoginRequest request = new LoginRequest();
        request.setEmail("ajay@example.com");
        request.setPassword("wrong");

        mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}
