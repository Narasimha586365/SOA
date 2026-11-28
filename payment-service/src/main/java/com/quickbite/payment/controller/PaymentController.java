package com.quickbite.payment.controller;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.quickbite.payment.dto.PaymentRequest;
import com.quickbite.payment.dto.PaymentResponse;
import com.quickbite.payment.security.AuthenticatedUser;
import com.quickbite.payment.service.PaymentService;

/**
 * Payment REST API - reachable through the API gateway at
 * {@code http://localhost:8080/api/payments} and called by the ORDER-SERVICE through Eureka.
 * All endpoints require a valid JWT.
 */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /** POST /api/payments - processes a (mock) payment and stores the result. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse processPayment(@Valid @RequestBody PaymentRequest request,
                                          @AuthenticationPrincipal AuthenticatedUser caller) {
        return paymentService.processPayment(request, caller);
    }

    /** GET /api/payments/{id} - accepts PAY-10001 or the numeric id. */
    @GetMapping("/{id}")
    public PaymentResponse getPayment(@PathVariable("id") String id,
                                      @AuthenticationPrincipal AuthenticatedUser caller) {
        return paymentService.getPayment(id, caller);
    }

    /** GET /api/payments/order/{orderId} - all payment attempts of an order. */
    @GetMapping("/order/{orderId}")
    public List<PaymentResponse> paymentsOfOrder(@PathVariable("orderId") String orderId,
                                                 @AuthenticationPrincipal AuthenticatedUser caller) {
        return paymentService.paymentsOfOrder(orderId, caller);
    }
}
