package com.quickbite.payment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import com.quickbite.payment.dto.PaymentRequest;
import com.quickbite.payment.entity.Payment;
import com.quickbite.payment.entity.PaymentMethod;
import com.quickbite.payment.entity.PaymentStatus;
import com.quickbite.payment.exception.ResourceNotFoundException;
import com.quickbite.payment.repository.PaymentRepository;
import com.quickbite.payment.security.AuthenticatedUser;

class PaymentAuthorizationTest {

    private final Map<Long, Payment> payments = new HashMap<>();
    private final AtomicInteger processorCalls = new AtomicInteger();
    private PaymentService service;

    @BeforeEach
    void setUp() {
        payments.put(1L, payment(1L, "PAY-10001", "ORD-20001", 11L));
        payments.put(2L, payment(2L, "PAY-10002", "ORD-20001", 22L));
        PaymentProcessor processor = (amount, method, simulateFailure) -> {
            processorCalls.incrementAndGet();
            return simulateFailure ? PaymentOutcome.failure("test decline") : PaymentOutcome.success("TXN-TEST");
        };
        service = new PaymentService(paymentRepository(), processor);
    }

    @Test
    void paymentIdLookupHidesOtherUsersPaymentButAdminCanReadIt() {
        assertEquals("PAY-10001", service.getPayment("1", user(11L)).paymentId());
        assertEquals("PAY-10002", service.getPayment("PAY-10002", user(22L)).paymentId());
        assertThrows(ResourceNotFoundException.class, () -> service.getPayment("2", user(11L)));
        assertEquals("PAY-10002", service.getPayment("2", admin()).paymentId());
    }

    @Test
    void paymentListForOrderIsScopedToCaller() {
        assertEquals(List.of("PAY-10001"), service.paymentsOfOrder("ORD-20001", user(11L)).stream()
                .map(response -> response.paymentId()).toList());
        assertEquals(2, service.paymentsOfOrder("ORD-20001", admin()).size());
        assertThrows(ResourceNotFoundException.class, () -> service.paymentsOfOrder("ORD-99999", user(11L)));
    }

    @Test
    void processingUsesAuthenticatedUserAndRejectsUserIdSpoofing() {
        assertThrows(AccessDeniedException.class, () -> service.processPayment(
                new PaymentRequest("ORD-20001", 22L, new BigDecimal("50.00"), PaymentMethod.CARD, false), user(11L)));
        assertEquals(0, processorCalls.get());

        var response = service.processPayment(
                new PaymentRequest("ORD-20002", null, new BigDecimal("50.00"), PaymentMethod.CARD, false), user(11L));
        assertEquals(11L, response.userId());
        assertEquals("SUCCESS", response.status());
        assertEquals(1, processorCalls.get());
    }

    private static Payment payment(Long id, String paymentId, String orderId, Long userId) {
        Payment payment = new Payment();
        payment.setId(id);
        payment.setPaymentId(paymentId);
        payment.setOrderId(orderId);
        payment.setUserId(userId);
        payment.setAmount(new BigDecimal("75.00"));
        payment.setMethod(PaymentMethod.CARD);
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setTransactionRef("TXN-TEST");
        return payment;
    }

    private static AuthenticatedUser user(Long id) {
        return new AuthenticatedUser(id, "customer@example.test", "Customer", "USER");
    }

    private static AuthenticatedUser admin() {
        return new AuthenticatedUser(1L, "admin@example.test", "Admin", "ADMIN");
    }

    private PaymentRepository paymentRepository() {
        AtomicLong ids = new AtomicLong(10);
        return (PaymentRepository) Proxy.newProxyInstance(PaymentRepository.class.getClassLoader(),
                new Class<?>[]{PaymentRepository.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> Optional.ofNullable(payments.get(args[0]));
                    case "findByPaymentIdIgnoreCase" -> payments.values().stream()
                            .filter(payment -> payment.getPaymentId().equalsIgnoreCase((String) args[0])).findFirst();
                    case "findByOrderIdIgnoreCase" -> payments.values().stream()
                            .filter(payment -> payment.getOrderId().equalsIgnoreCase((String) args[0])).toList();
                    case "findByOrderIdIgnoreCaseAndUserId" -> payments.values().stream()
                            .filter(payment -> payment.getOrderId().equalsIgnoreCase((String) args[0])
                                    && args[1].equals(payment.getUserId())).toList();
                    case "save" -> {
                        Payment payment = (Payment) args[0];
                        if (payment.getId() == null) payment.setId(ids.incrementAndGet());
                        payments.put(payment.getId(), payment);
                        yield payment;
                    }
                    case "toString" -> "InMemoryPaymentRepository";
                    default -> throw new UnsupportedOperationException("Unexpected repository call: " + method.getName());
                });
    }
}
