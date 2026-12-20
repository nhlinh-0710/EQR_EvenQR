package com.eventqr.controller;

import com.eventqr.dto.LoginRequest;
import com.eventqr.dto.RegisterRequest;
import com.eventqr.model.Account;
import com.eventqr.security.JwtService;
import com.eventqr.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    @Mock
    private JwtService jwtService;

    private AuthController authController;
    private Account testAccount;
    private RegisterRequest registerRequest;
    private LoginRequest loginRequest;

    @BeforeEach
    void setUp() {
        authController = new AuthController(authService, jwtService);

        testAccount = new Account("Nguyen Van A", "test@example.com", "password123", "0123456789", "user");
        testAccount.setId(1L);

        registerRequest = new RegisterRequest("Nguyen Van A", "test@example.com", "password123", "0123456789", "user");
        loginRequest = new LoginRequest("test@example.com", "password123");
    }

    @Test
    void register_whenSuccess_shouldReturnOkWithAccountAndToken() {
        when(authService.register(any(Account.class))).thenAnswer(inv -> {
            Account acc = inv.getArgument(0);
            acc.setId(1L);
            return true;
        });
        when(jwtService.generateToken(1L, "test@example.com", "user", "Nguyen Van A"))
                .thenReturn("mock-jwt-token");
        when(jwtService.getExpirationMs()).thenReturn(86400000L);

        ResponseEntity<Map<String, Object>> response = authController.register(registerRequest);

        assertEquals(200, response.getStatusCode().value());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertTrue((Boolean) body.get("success"));
        assertEquals("Đăng ký thành công", body.get("message"));
        assertEquals("user", body.get("role"));
        assertEquals("mock-jwt-token", body.get("token"));
        assertEquals("Bearer", body.get("tokenType"));

        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(authService).register(captor.capture());
        assertEquals("Nguyen Van A", captor.getValue().getName());
        assertEquals("test@example.com", captor.getValue().getEmail());
    }

    @Test
    void register_whenBlankName_shouldFallbackToEmail() {
        RegisterRequest noName = new RegisterRequest("   ", "noname@example.com", "password123", null, "user");
        when(authService.register(any(Account.class))).thenReturn(true);

        ResponseEntity<Map<String, Object>> response = authController.register(noName);

        assertEquals(200, response.getStatusCode().value());
        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(authService).register(captor.capture());
        assertEquals("noname@example.com", captor.getValue().getName());
    }

    @Test
    void register_whenMissingEmailOrPassword_shouldReturnBadRequest() {
        ResponseEntity<Map<String, Object>> response = authController.register(new RegisterRequest("A", "", "123456", null, "user"));

        assertEquals(400, response.getStatusCode().value());
        assertFalse((Boolean) response.getBody().get("success"));
        verifyNoInteractions(authService);
    }

    @Test
    void register_whenPasswordTooShort_shouldReturnBadRequest() {
        ResponseEntity<Map<String, Object>> response = authController.register(new RegisterRequest("A", "a@test.com", "12345", null, "user"));

        assertEquals(400, response.getStatusCode().value());
        assertFalse((Boolean) response.getBody().get("success"));
        verifyNoInteractions(authService);
    }

    @Test
    void register_whenEmailExists_shouldReturnBadRequest() {
        when(authService.register(any(Account.class))).thenReturn(false);

        ResponseEntity<Map<String, Object>> response = authController.register(registerRequest);

        assertEquals(400, response.getStatusCode().value());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertFalse((Boolean) body.get("success"));
        assertEquals("Email đã tồn tại", body.get("message"));
        verify(authService).register(any(Account.class));
    }

    @Test
    void login_whenCredentialsValid_shouldReturnOkWithAccountAndToken() {
        when(authService.login("test@example.com", "password123")).thenReturn(Optional.of(testAccount));
        when(jwtService.generateToken(1L, "test@example.com", "user", "Nguyen Van A"))
                .thenReturn("login-jwt");
        when(jwtService.getExpirationMs()).thenReturn(86400000L);

        ResponseEntity<Map<String, Object>> response = authController.login(loginRequest);

        assertEquals(200, response.getStatusCode().value());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertTrue((Boolean) body.get("success"));
        assertEquals("Đăng nhập thành công", body.get("message"));
        assertEquals(testAccount, body.get("account"));
        assertEquals("user", body.get("role"));
        assertEquals("login-jwt", body.get("token"));
        verify(authService).login("test@example.com", "password123");
    }

    @Test
    void login_whenCredentialsInvalid_shouldReturnOkWithSuccessFalse() {
        when(authService.login("test@example.com", "password123")).thenReturn(Optional.empty());

        ResponseEntity<Map<String, Object>> response = authController.login(loginRequest);

        assertEquals(200, response.getStatusCode().value());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertFalse((Boolean) body.get("success"));
        assertEquals("Sai email hoặc mật khẩu", body.get("message"));
        verify(authService).login("test@example.com", "password123");
    }

    @Test
    void login_whenRequestNull_shouldReturnBadRequest() {
        ResponseEntity<Map<String, Object>> response = authController.login(null);

        assertEquals(400, response.getStatusCode().value());
        assertFalse((Boolean) response.getBody().get("success"));
        verifyNoInteractions(authService);
    }

    @Test
    void forgotPassword_whenEmailIsEmpty_shouldReturnBadRequest() {
        Map<String, String> payload = new HashMap<>();
        payload.put("email", "");

        ResponseEntity<Map<String, Object>> response = authController.forgotPassword(payload);

        assertEquals(400, response.getStatusCode().value());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertFalse((Boolean) body.get("success"));
        assertEquals("Vui lòng nhập email hợp lệ", body.get("message"));
        verifyNoInteractions(authService);
    }

    @Test
    void forgotPassword_whenEmailIsPresent_shouldReturnOk() {
        Map<String, String> payload = new HashMap<>();
        payload.put("email", "test@example.com");

        ResponseEntity<Map<String, Object>> response = authController.forgotPassword(payload);

        assertEquals(200, response.getStatusCode().value());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertTrue((Boolean) body.get("success"));
        assertEquals("Yêu cầu đã được ghi nhận. Vui lòng kiểm tra email.", body.get("message"));
        verifyNoInteractions(authService);
    }
}
