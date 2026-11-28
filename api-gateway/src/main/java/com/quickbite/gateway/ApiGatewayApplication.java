package com.quickbite.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * DemandBite API Gateway - the single entry point used by the React frontend.
 *
 * <p>Routes requests to the downstream microservices by looking their names up in
 * Eureka (lb://SERVICE-NAME). A global filter validates the JWT for every protected
 * {@code /api/**} request and answers 401 Unauthorized when the token is missing,
 * malformed or expired.</p>
 */
@EnableDiscoveryClient
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
