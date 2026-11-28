package com.quickbite.order.entity;

/**
 * Life cycle of an order.
 *
 * <pre>
 * PENDING -> PAID -> ACCEPTED -> CONFIRMED
 *    |         ^
 *    v         |
 * PAYMENT_PENDING (payment failed or payment service unreachable - can be retried)
 *    |
 *    v
 * REJECTED
 * </pre>
 */
public enum OrderStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    PAYMENT_PENDING,
    PAID,
    CONFIRMED
}
