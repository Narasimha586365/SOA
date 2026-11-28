package com.quickbite.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.quickbite.order.dto.PaymentRequest;
import com.quickbite.order.dto.PaymentResponse;

/**
 * Feign client for the payment microservice.
 *
 * <p>The name {@code PAYMENT-SERVICE} is a Eureka service id - Spring Cloud resolves the real
 * host and port from the registry (load balanced through Spring Cloud LoadBalancer), so no IP
 * address or port is hardcoded anywhere.</p>
 */
@FeignClient(name = "PAYMENT-SERVICE")
public interface PaymentClient {

    @PostMapping("/api/payments")
    PaymentResponse processPayment(@RequestBody PaymentRequest request);
}
