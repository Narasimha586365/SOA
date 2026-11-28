package com.quickbite.auth.service;

import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.quickbite.auth.dto.AuthResponse;
import com.quickbite.auth.dto.LoginRequest;
import com.quickbite.auth.dto.RegisterRequest;
import com.quickbite.auth.dto.RoleUpdateRequest;
import com.quickbite.auth.dto.UserResponse;
import com.quickbite.auth.entity.Role;
import com.quickbite.auth.entity.User;
import com.quickbite.auth.exception.EmailAlreadyRegisteredException;
import com.quickbite.auth.exception.InvalidCredentialsException;
import com.quickbite.auth.exception.InvalidRoleAssignmentException;
import com.quickbite.auth.exception.ResourceNotFoundException;
import com.quickbite.auth.repository.UserRepository;
import com.quickbite.auth.security.AuthenticatedUser;
import com.quickbite.auth.security.IssuedToken;
import com.quickbite.auth.security.JwtService;

/**
 * Registration + login business logic. The service is the single source of truth for
 * authentication - the React frontend never authenticates on its own.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    /**
     * Saves a new user with a BCrypt hashed password.
     *
     * <p>The email is first checked for duplicates and the unique database index is also used as a
     * safety net: if two registrations with the same email are sent at the same moment, the
     * constraint violation is translated into the same 409 response instead of a 500 error.</p>
     */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyRegisteredException(email);
        }

        User user = new User(request.name().trim(), email, passwordEncoder.encode(request.password()), Role.USER);
        try {
            // saveAndFlush forces the INSERT so the unique index is checked inside this block
            User saved = userRepository.saveAndFlush(user);
            return UserResponse.from(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new EmailAlreadyRegisteredException(email);
        }
    }

    /** Verifies the credentials of a registered user and returns a signed JWT. */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }
        if (!user.isEnabled()) {
            throw new InvalidCredentialsException("This account has been disabled");
        }

        IssuedToken issuedToken = jwtService.issueToken(user);
        return AuthResponse.of(issuedToken.token(), issuedToken.issuedAt(), issuedToken.expiresAt(), user);
    }

    /** Profile of the caller identified by the JWT (used by {@code GET /api/auth/me}). */
    @Transactional(readOnly = true)
    public UserResponse currentUser(AuthenticatedUser principal) {
        return userRepository.findByEmailIgnoreCase(principal.email())
                .map(UserResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + principal.email()));
    }

    /**
     * Allows an existing administrator to grant or revoke restaurant-owner access.
     * Public registration remains USER-only, and this endpoint cannot create another ADMIN.
     */
    @Transactional
    public UserResponse updateUserRole(Long userId, RoleUpdateRequest request, AuthenticatedUser caller) {
        if (caller == null || !Role.ADMIN.name().equals(caller.role())) {
            throw new AccessDeniedException("Only an administrator may change user roles.");
        }
        if (request.role() == Role.ADMIN) {
            throw new InvalidRoleAssignmentException("This endpoint cannot create or modify administrator accounts.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + userId));
        if (user.getRole() == Role.ADMIN) {
            throw new InvalidRoleAssignmentException("Administrator accounts cannot be changed through this endpoint.");
        }
        user.setRole(request.role());
        return UserResponse.from(userRepository.save(user));
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
