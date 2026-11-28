package com.quickbite.auth.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import com.quickbite.auth.entity.Role;
import com.quickbite.auth.entity.User;

/** Exercises the new role value against a dedicated in-memory H2 database. */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:auth-role-test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class UserRepositoryRoleTest {

    @Autowired private UserRepository userRepository;

    @Test
    void storesAndCountsRestaurantOwnerRole() {
        userRepository.saveAndFlush(new User("Owner", "owner@example.test", "encoded", Role.RESTAURANT_OWNER));
        userRepository.saveAndFlush(new User("Customer", "customer@example.test", "encoded", Role.USER));

        assertEquals(1L, userRepository.countByRole(Role.RESTAURANT_OWNER));
        assertEquals(1L, userRepository.countByRole(Role.USER));
        assertEquals(0L, userRepository.countByRole(Role.ADMIN));
    }
}
