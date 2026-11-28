package com.quickbite.payment.service;

import java.math.BigDecimal;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.quickbite.payment.entity.PaymentMethod;

/**
 * Development / mock payment processor.
 *
 * <p>No real payment provider is contacted and no money is moved. The processor</p>
 * <ul>
 *   <li>returns SUCCESS for every valid amount,</li>
 *   <li>returns FAILED when the amount is not positive,</li>
 *   <li>returns FAILED when the caller sets {@code simulateFailure = true} (used to show the
 *       PAYMENT_PENDING order status during the review).</li>
 * </ul>
 */
@Component
public class MockPaymentProcessor implements PaymentProcessor {

    private static final Logger log = LoggerFactory.getLogger(MockPaymentProcessor.class);

    @Override
    public PaymentOutcome charge(BigDecimal amount, PaymentMethod method, boolean simulateFailure) {
        if (amount == null || amount.signum() <= 0) {
            return PaymentOutcome.failure("Invalid amount: the payable amount must be greater than zero");
        }
        if (simulateFailure) {
            log.warn("Mock payment DECLINED on purpose (simulateFailure=true) for method {}", method);
            return PaymentOutcome.failure("Payment declined by the mock processor (simulateFailure=true)");
        }
        String transactionRef = "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.info("Mock payment APPROVED - amount {} INR, method {}, ref {}", amount, method, transactionRef);
        return PaymentOutcome.success(transactionRef);
    }
}
