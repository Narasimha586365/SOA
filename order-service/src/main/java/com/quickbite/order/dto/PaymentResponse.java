package com.quickbite.order.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Response returned by PAYMENT-SERVICE.
 *
 * <pre>
 * {
 *   "paymentId": "PAY-10001",
 *   "orderId": "ORD-10001",
 *   "amount": 350,
 *   "status": "SUCCESS"
 * }
 * </pre>
 */
public record PaymentResponse(
        String paymentId,
        String orderId,
        Long userId,
        BigDecimal amount,
        String method,
        String status,
        String transactionRef,
        String message,
        Instant createdAt) {
}
