package com.quickbite.order.entity;

/**
 * Supported payment methods. COD (cash on delivery) skips the payment service call.
 */
public enum PaymentMethod {
    COD,
    CARD,
    UPI,
    NETBANKING,
    WALLET
}
