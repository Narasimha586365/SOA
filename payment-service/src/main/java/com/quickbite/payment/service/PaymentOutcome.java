package com.quickbite.payment.service;

/**
 * Result of a charge attempt.
 *
 * @param success         true when the payment was authorised
 * @param transactionRef  fake bank reference (development only)
 * @param failureReason   reason for a failed payment, {@code null} on success
 */
public record PaymentOutcome(boolean success, String transactionRef, String failureReason) {

    public static PaymentOutcome success(String transactionRef) {
        return new PaymentOutcome(true, transactionRef, null);
    }

    public static PaymentOutcome failure(String failureReason) {
        return new PaymentOutcome(false, null, failureReason);
    }
}
