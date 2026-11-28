package com.quickbite.payment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * DemandBite Payment Service.
 *
 * <p>This is a development / mock payment processor - no real payment gateway is contacted.
 * It is called by the ORDER-SERVICE through Eureka and returns a realistic response such as</p>
 *
 * <pre>
 * {
 *   "paymentId": "PAY-10001",
 *   "orderId": "ORD-10001",
 *   "amount": 350,
 *   "status": "SUCCESS"
 * }
 * </pre>
 *
 * <p>Registers itself in Eureka as {@code PAYMENT-SERVICE}. The {@code PaymentProcessor}
 * interface keeps the design clean so that a real provider can be plugged in later.</p>
 */
@EnableDiscoveryClient
@SpringBootApplication
public class PaymentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaymentServiceApplication.class, args);
    }
}
