package com.quickbite.order.dto;

import java.math.BigDecimal;

/**
 * Request sent to PAYMENT-SERVICE ({@code POST /api/payments}).
 */
public record PaymentRequest(
        String orderId,
        Long userId,
        BigDecimal amount,
        String method,
        Boolean simulateFailure) {

    public static PaymentRequest of(String orderId, Long userId, BigDecimal amount, String method) {
        return new PaymentRequest(orderId, userId, amount, method, Boolean.FALSE);
    }
}
