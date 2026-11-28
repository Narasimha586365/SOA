package com.quickbite.payment.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.quickbite.payment.entity.Payment;

/**
 * Payment response returned to the ORDER-SERVICE / frontend.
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

    public static PaymentResponse from(Payment payment) {
        String message = payment.getStatus() == com.quickbite.payment.entity.PaymentStatus.SUCCESS
                ? "Payment processed successfully (development mock processor)"
                : payment.getFailureReason();
        return new PaymentResponse(
                payment.getPaymentId(),
                payment.getOrderId(),
                payment.getUserId(),
                payment.getAmount(),
                payment.getMethod() == null ? null : payment.getMethod().name(),
                payment.getStatus().name(),
                payment.getTransactionRef(),
                message,
                payment.getCreatedAt());
    }
}
