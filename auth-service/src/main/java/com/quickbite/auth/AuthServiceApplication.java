package com.quickbite.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * DemandBite Auth Service.
 *
 * <p>Owns user registration, password hashing (BCrypt) and issuing of JWTs.
 * Registers itself in Eureka as {@code AUTH-SERVICE}.</p>
 */
@EnableDiscoveryClient
@SpringBootApplication
public class AuthServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
