package com.quickbite.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * DemandBite Order Service - the orchestrator.
 *
 * <p>When a customer places an order this service</p>
 * <ol>
 *   <li>stores the order with status PENDING,</li>
 *   <li>looks up the restaurant name in RESTAURANT-SERVICE (through Eureka),</li>
 *   <li>calls PAYMENT-SERVICE to charge the amount,</li>
 *   <li>updates the order status to PAID (or PAYMENT_PENDING when the payment fails).</li>
 * </ol>
 *
 * <p>Registers itself in Eureka as {@code ORDER-SERVICE}.</p>
 */
@EnableFeignClients
@EnableDiscoveryClient
@SpringBootApplication
public class OrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
