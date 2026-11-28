package com.quickbite.auth.controller;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.quickbite.auth.dto.AuthResponse;
import com.quickbite.auth.dto.LoginRequest;
import com.quickbite.auth.dto.RegisterRequest;
import com.quickbite.auth.dto.RoleUpdateRequest;
import com.quickbite.auth.dto.UserResponse;
import com.quickbite.auth.security.AuthenticatedUser;
import com.quickbite.auth.service.AuthService;

/**
 * Authentication endpoints, reached through the API gateway as
 * {@code http://localhost:8080/api/auth/...}.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** Public - creates a new account and returns the stored user (201 Created). */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    /** Public - verifies the credentials and returns the JWT (200 OK). */
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** Protected - returns the profile of the caller identified by the JWT. */
    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser principal) {
        return authService.currentUser(principal);
    }

    /** Protected by the ADMIN role; public registration cannot assign roles. */
    @PutMapping("/admin/users/{userId}/role")
    public UserResponse updateUserRole(@PathVariable Long userId,
                                       @Valid @RequestBody RoleUpdateRequest request,
                                       @AuthenticationPrincipal AuthenticatedUser caller) {
        return authService.updateUserRole(userId, request, caller);
    }

    /** Public - simple liveness probe used by the Postman collection and the frontend. */
    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("service", "AUTH-SERVICE");
        status.put("status", "UP");
        status.put("timestamp", OffsetDateTime.now().toString());
        return status;
    }
}
