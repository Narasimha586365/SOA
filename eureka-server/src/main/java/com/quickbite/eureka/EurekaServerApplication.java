package com.quickbite.eureka;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/**
 * DemandBite service registry.
 *
 * <p>Every DemandBite microservice (AUTH-SERVICE, RESTAURANT-SERVICE, ORDER-SERVICE,
 * PAYMENT-SERVICE, API-GATEWAY) registers itself here at start-up. The dashboard is
 * available at <a href="http://localhost:8761">http://localhost:8761</a>.</p>
 */
@EnableEurekaServer
@SpringBootApplication
public class EurekaServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(EurekaServerApplication.class, args);
    }
}
