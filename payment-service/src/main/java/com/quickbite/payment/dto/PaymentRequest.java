package com.quickbite.payment.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.quickbite.payment.entity.PaymentMethod;

/**
 * Request body of {@code POST /api/payments} - sent by the ORDER-SERVICE.
 *
 * <pre>
 * {
 *   "orderId": "ORD-10001",
 *   "userId": 3,
 *   "amount": 350,
 *   "method": "CARD"
 * }
 * </pre>
 *
 * <p>{@code simulateFailure} is a development helper: set it to {@code true} to make the mock
 * processor return FAILED (used to demonstrate the PAYMENT_PENDING order status).</p>
 */
public record PaymentRequest(

        @NotBlank(message = "Order id is required")
        String orderId,

        Long userId,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "1.0", message = "Amount must be greater than zero")
        BigDecimal amount,

        @NotNull(message = "Payment method is required (COD, CARD, UPI, NETBANKING, WALLET)")
        PaymentMethod method,

        Boolean simulateFailure) {

    public boolean isFailureSimulated() {
        return Boolean.TRUE.equals(simulateFailure);
    }
}
