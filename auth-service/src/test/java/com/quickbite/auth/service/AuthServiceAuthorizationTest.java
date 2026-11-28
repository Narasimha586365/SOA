package com.quickbite.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.quickbite.auth.config.JwtProperties;
import com.quickbite.auth.dto.AuthResponse;
import com.quickbite.auth.dto.LoginRequest;
import com.quickbite.auth.dto.RegisterRequest;
import com.quickbite.auth.dto.RoleUpdateRequest;
import com.quickbite.auth.entity.Role;
import com.quickbite.auth.entity.User;
import com.quickbite.auth.exception.InvalidRoleAssignmentException;
import com.quickbite.auth.repository.UserRepository;
import com.quickbite.auth.security.AuthenticatedUser;
import com.quickbite.auth.security.JwtService;

class AuthServiceAuthorizationTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = inMemoryRepository();
        passwordEncoder = new BCryptPasswordEncoder(4);
        JwtProperties properties = new JwtProperties();
        properties.setSecret("unit-test-jwt-secret-with-more-than-32-bytes");
        jwtService = new JwtService(properties);
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    @Test
    void publicRegistrationAlwaysCreatesUserRole() {
        var created = authService.register(new RegisterRequest(
                "Customer", "customer@example.test", "customer-password"));

        assertEquals("USER", created.role());
        assertEquals(Role.USER, userRepository.findById(created.id()).orElseThrow().getRole());
    }

    @Test
    void customerCanLogInAndReceivesUserRole() {
        authService.register(new RegisterRequest("Customer", "customer@example.test", "customer-password"));

        AuthResponse response = authService.login(new LoginRequest("customer@example.test", "customer-password"));

        assertEquals("USER", response.role());
        assertEquals("USER", jwtService.parseToken(response.token()).role());
    }

    @Test
    void restaurantOwnerCanLogInAndReceivesOwnerRoleInJwt() {
        User owner = new User("Owner", "owner@example.test", passwordEncoder.encode("owner-password"),
                Role.RESTAURANT_OWNER);
        userRepository.save(owner);

        AuthResponse response = authService.login(new LoginRequest("owner@example.test", "owner-password"));

        assertEquals("RESTAURANT_OWNER", response.role());
        assertEquals("RESTAURANT_OWNER", jwtService.parseToken(response.token()).role());
    }

    @Test
    void administratorCanPromoteExistingUserToRestaurantOwner() {
        var created = authService.register(new RegisterRequest(
                "Customer", "customer@example.test", "customer-password"));

        assertEquals("RESTAURANT_OWNER", authService.updateUserRole(created.id(),
                new RoleUpdateRequest(Role.RESTAURANT_OWNER),
                new AuthenticatedUser(99L, "admin@example.test", "Admin", "ADMIN")).role());
    }

    @Test
    void regularUserCannotPromoteAccounts() {
        var created = authService.register(new RegisterRequest(
                "Customer", "customer@example.test", "customer-password"));

        assertThrows(AccessDeniedException.class, () -> authService.updateUserRole(created.id(),
                new RoleUpdateRequest(Role.RESTAURANT_OWNER),
                new AuthenticatedUser(created.id(), "customer@example.test", "Customer", "USER")));
        assertEquals(Role.USER, userRepository.findById(created.id()).orElseThrow().getRole());
    }

    @Test
    void roleAssignmentCannotCreateOrModifyAnAdmin() {
        var created = authService.register(new RegisterRequest(
                "Customer", "customer@example.test", "customer-password"));
        AuthenticatedUser admin = new AuthenticatedUser(99L, "admin@example.test", "Admin", "ADMIN");

        assertThrows(InvalidRoleAssignmentException.class, () -> authService.updateUserRole(created.id(),
                new RoleUpdateRequest(Role.ADMIN), admin));
        assertEquals(Role.USER, userRepository.findById(created.id()).orElseThrow().getRole());
    }

    private static UserRepository inMemoryRepository() {
        Map<Long, User> users = new HashMap<>();
        AtomicLong sequence = new AtomicLong(1);
        return (UserRepository) Proxy.newProxyInstance(UserRepository.class.getClassLoader(),
                new Class<?>[]{UserRepository.class}, (proxy, method, args) -> {
                    String email = args != null && args.length > 0 && args[0] instanceof String value
                            ? value.trim().toLowerCase(Locale.ROOT) : null;
                    return switch (method.getName()) {
                        case "existsByEmailIgnoreCase" -> users.values().stream()
                                .anyMatch(user -> user.getEmail().equalsIgnoreCase(email));
                        case "findByEmailIgnoreCase" -> users.values().stream()
                                .filter(user -> user.getEmail().equalsIgnoreCase(email)).findFirst();
                        case "findById" -> Optional.ofNullable(users.get(args[0]));
                        case "countByRole" -> users.values().stream()
                                .filter(user -> user.getRole() == args[0]).count();
                        case "save", "saveAndFlush" -> {
                            User user = (User) args[0];
                            if (user.getId() == null) user.setId(sequence.getAndIncrement());
                            users.put(user.getId(), user);
                            yield user;
                        }
                        case "toString" -> "InMemoryUserRepository";
                        default -> throw new UnsupportedOperationException("Unexpected repository call: " + method.getName());
                    };
                });
    }
}
