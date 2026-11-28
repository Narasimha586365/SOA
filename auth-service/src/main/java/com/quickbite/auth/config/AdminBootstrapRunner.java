package com.quickbite.auth.config;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.quickbite.auth.entity.Role;
import com.quickbite.auth.entity.User;
import com.quickbite.auth.repository.UserRepository;

/**
 * Optional first-admin bootstrap. Disabled by default and deliberately has no HTTP endpoint.
 * Enable it only for one controlled startup with private environment variables.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;
    private final String email;
    private final String password;

    public AdminBootstrapRunner(UserRepository userRepository,
                                PasswordEncoder passwordEncoder,
                                @Value("${quickbite.bootstrap.admin.enabled:false}") boolean enabled,
                                @Value("${quickbite.bootstrap.admin.email:}") String email,
                                @Value("${quickbite.bootstrap.admin.password:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
        this.email = email;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled || userRepository.countByRole(Role.ADMIN) > 0) {
            return;
        }

        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!normalizedEmail.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
                || password == null || password.length() < 16 || password.length() > 64) {
            throw new IllegalStateException("Initial admin bootstrap requires a valid email and a 16-64 character password.");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new IllegalStateException("Initial admin bootstrap email already belongs to an account; no role was changed.");
        }

        userRepository.saveAndFlush(new User("DemandBite Administrator", normalizedEmail,
                passwordEncoder.encode(password), Role.ADMIN));
    }
}
