package com.quickbite.auth.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.quickbite.auth.entity.Role;
import com.quickbite.auth.entity.User;
import com.quickbite.auth.repository.UserRepository;

class AdminBootstrapRunnerTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        userRepository = inMemoryRepository();
        passwordEncoder = new BCryptPasswordEncoder(4);
    }

    @Test
    void disabledBootstrapDoesNotCreateAnAccount() {
        runner(false, "", "").run(new DefaultApplicationArguments(new String[0]));
        assertEquals(0L, userRepository.countByRole(Role.ADMIN));
    }

    @Test
    void createsFirstAdminOnlyWhenExplicitlyEnabledAndNoAdminExists() {
        String password = "test-only-strong-password";
        runner(true, " First.Admin@example.test ", password)
                .run(new DefaultApplicationArguments(new String[0]));

        User admin = userRepository.findByEmailIgnoreCase("first.admin@example.test").orElseThrow();
        assertEquals(Role.ADMIN, admin.getRole());
        assertTrue(passwordEncoder.matches(password, admin.getPassword()));
    }

    @Test
    void existingAdminPreventsBootstrap() {
        userRepository.save(new User("Existing Admin", "existing-admin@example.test", "hash", Role.ADMIN));

        runner(true, "first.admin@example.test", "test-only-strong-password")
                .run(new DefaultApplicationArguments(new String[0]));

        assertEquals(1L, userRepository.countByRole(Role.ADMIN));
    }

    @Test
    void bootstrapWillNotPromoteAnExistingAccount() {
        userRepository.save(new User("Existing User", "existing@example.test", "hash", Role.USER));

        assertThrows(IllegalStateException.class, () -> runner(true, "existing@example.test",
                "test-only-strong-password").run(new DefaultApplicationArguments(new String[0])));
        assertEquals(Role.USER, userRepository.findByEmailIgnoreCase("existing@example.test").orElseThrow().getRole());
    }

    @Test
    void bootstrapRequiresStrongPassword() {
        assertThrows(IllegalStateException.class, () -> runner(true, "first.admin@example.test", "too-short")
                .run(new DefaultApplicationArguments(new String[0])));
        assertEquals(0L, userRepository.countByRole(Role.ADMIN));
    }

    private AdminBootstrapRunner runner(boolean enabled, String email, String password) {
        return new AdminBootstrapRunner(userRepository, passwordEncoder, enabled, email, password);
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
