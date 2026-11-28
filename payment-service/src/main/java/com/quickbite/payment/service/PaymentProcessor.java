package com.quickbite.payment.service;

import java.math.BigDecimal;

import com.quickbite.payment.entity.PaymentMethod;

/**
 * Payment processor abstraction.
 *
 * <p>The application only depends on this interface, so the development mock
 * ({@link MockPaymentProcessor}) can later be replaced by a real gateway integration
 * (Razorpay / Stripe / PayU ...) without touching the controller, the service or the order
 * service.</p>
 */
public interface PaymentProcessor {

    /**
     * Charges the given amount.
     *
     * @param amount          amount to charge (positive)
     * @param method          payment method chosen by the customer
     * @param simulateFailure development switch that forces a FAILED result
     * @return outcome of the charge attempt
     */
    PaymentOutcome charge(BigDecimal amount, PaymentMethod method, boolean simulateFailure);
}
