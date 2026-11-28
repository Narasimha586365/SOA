package com.quickbite.auth.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.quickbite.auth.entity.Role;
import com.quickbite.auth.entity.User;
import com.quickbite.auth.repository.UserRepository;

/**
 * Creates the ready-to-use customer account on first start. Administrator accounts are never
 * created with a built-in password; use {@link AdminBootstrapRunner} for the guarded bootstrap.
 *
 * <ul>
 *   <li>demo@demandbite.com (USER)</li>
 * </ul>
 *
 * <p>Disable with {@code quickbite.demo-data.enabled=false}.</p>
 */
@Component
public class DemoDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;

    public DemoDataInitializer(UserRepository userRepository,
                               PasswordEncoder passwordEncoder,
                               @Value("${quickbite.demo-data.enabled:true}") boolean enabled) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        createIfMissing("Demo Customer", "demo@demandbite.com", "Demo@123", Role.USER);
    }

    private void createIfMissing(String name, String email, String rawPassword, Role role) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        userRepository.save(new User(name, email, passwordEncoder.encode(rawPassword), role));
        log.info("Seeded demo account: {} ({})", email, role);
    }
}
