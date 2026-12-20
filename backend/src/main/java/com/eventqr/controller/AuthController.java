package com.eventqr.controller;

import com.eventqr.dto.LoginRequest;
import com.eventqr.dto.ProfileUpdateRequest;
import com.eventqr.dto.RegisterRequest;
import com.eventqr.model.Account;
import com.eventqr.security.AuthenticatedUser;
import com.eventqr.security.JwtService;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    @Autowired
    public AuthController(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    public AuthController(AuthService authService) {
        this(authService, null);
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody RegisterRequest request) {
        if (request == null
                || request.getEmail() == null || request.getEmail().isBlank()
                || request.getPassword() == null || request.getPassword().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", "Vui lòng cung cấp đầy đủ email và mật khẩu"));
        }
        if (request.getPassword().length() < 6) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", "Mật khẩu phải có ít nhất 6 ký tự"));
        }

        String displayName = (request.getName() != null && !request.getName().isBlank())
                ? request.getName().trim()
                : request.getEmail().trim();

        Account account = new Account(
                displayName,
                request.getEmail(),
                request.getPassword(),
                request.getPhone(),
                request.getRole()
        );

        boolean success = authService.register(account);
        if (success) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Đăng ký thành công");
            response.put("account", account);
            response.put("role", account.getRole());
            attachJwtIfAvailable(response, account);
            return ResponseEntity.ok(response);
        }
        return ResponseEntity.badRequest()
                .body(Map.of("success", false, "message", "Email đã tồn tại"));
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody LoginRequest request) {
        if (request == null || request.getEmail() == null || request.getPassword() == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", "Vui lòng nhập email và mật khẩu"));
        }

        Optional<Account> found = authService.login(request.getEmail(), request.getPassword());
        if (found.isPresent()) {
            Account userAccount = found.get();
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Đăng nhập thành công");
            response.put("account", userAccount);
            response.put("role", userAccount.getRole());
            attachJwtIfAvailable(response, userAccount);
            return ResponseEntity.ok(response);
        }
        return ResponseEntity.ok(Map.of("success", false, "message", "Sai email hoặc mật khẩu"));
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getCurrentProfile() {
        Optional<AuthenticatedUser> current = SecurityUtils.getCurrentUser();
        if (current.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "Chưa đăng nhập"));
        }
        Account account = authService.getAccountById(current.get().userId());
        return ResponseEntity.ok(Map.of("success", true, "account", account));
    }

    @PutMapping("/profile/{userId}")
    public ResponseEntity<Map<String, Object>> updateProfile(
            @PathVariable Long userId,
            @Valid @RequestBody ProfileUpdateRequest request
    ) {
        Long resolvedId = SecurityUtils.resolveUserId(userId);
        Account updated = authService.updateProfile(resolvedId, request);
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Cập nhật hồ sơ thành công");
        response.put("account", updated);
        attachJwtIfAvailable(response, updated);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/forgot")
    public ResponseEntity<Map<String, Object>> forgotPassword(@RequestBody Map<String, String> payload) {
        Map<String, Object> response = new HashMap<>();
        String email = payload != null ? payload.getOrDefault("email", "").trim() : "";
        if (email.isEmpty() || !email.contains("@")) {
            response.put("success", false);
            response.put("message", "Vui lòng nhập email hợp lệ");
            return ResponseEntity.badRequest().body(response);
        }
        response.put("success", true);
        response.put("message", "Yêu cầu đã được ghi nhận. Vui lòng kiểm tra email.");
        return ResponseEntity.ok(response);
    }

    @GetMapping({"/health", "/test"})
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of("status", "ok", "service", "eventqr-auth"));
    }

    private void attachJwtIfAvailable(Map<String, Object> response, Account account) {
        if (jwtService != null && account.getId() != null) {
            String token = jwtService.generateToken(
                    account.getId(),
                    account.getEmail(),
                    account.getRole(),
                    account.getName()
            );
            response.put("token", token);
            response.put("tokenType", "Bearer");
            response.put("expiresIn", jwtService.getExpirationMs());
        }
    }
}
