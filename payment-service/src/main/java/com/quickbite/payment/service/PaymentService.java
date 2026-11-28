package com.quickbite.payment.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.quickbite.payment.dto.PaymentRequest;
import com.quickbite.payment.dto.PaymentResponse;
import com.quickbite.payment.entity.Payment;
import com.quickbite.payment.entity.PaymentStatus;
import com.quickbite.payment.exception.ResourceNotFoundException;
import com.quickbite.payment.repository.PaymentRepository;
import com.quickbite.payment.security.AuthenticatedUser;

/**
 * Records the payment and delegates the actual charge to a {@link PaymentProcessor}.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final PaymentProcessor paymentProcessor;

    public PaymentService(PaymentRepository paymentRepository, PaymentProcessor paymentProcessor) {
        this.paymentRepository = paymentRepository;
        this.paymentProcessor = paymentProcessor;
    }

    /** Processes a payment request coming from the order service. */
    @Transactional
    public PaymentResponse processPayment(PaymentRequest request, AuthenticatedUser caller) {
        Long paymentUserId = paymentUserId(request, caller);
        Payment payment = new Payment();
        payment.setOrderId(request.orderId().trim());
        payment.setUserId(paymentUserId);
        payment.setAmount(request.amount());
        payment.setMethod(request.method());

        PaymentOutcome outcome = paymentProcessor.charge(request.amount(), request.method(),
                request.isFailureSimulated());

        payment.setStatus(outcome.success() ? PaymentStatus.SUCCESS : PaymentStatus.FAILED);
        payment.setTransactionRef(outcome.transactionRef());
        payment.setFailureReason(outcome.failureReason());

        Payment saved = paymentRepository.save(payment);
        saved.setPaymentId(paymentId(saved.getId()));
        saved = paymentRepository.save(saved);

        log.info("Payment {} for order {} -> {} ({} INR)", saved.getPaymentId(), saved.getOrderId(),
                saved.getStatus(), saved.getAmount());
        return PaymentResponse.from(saved);
    }

    /** Accepts the payment reference (PAY-10001) or the database id (1). */
    @Transactional(readOnly = true)
    public PaymentResponse getPayment(String idOrCode, AuthenticatedUser caller) {
        if (idOrCode == null || idOrCode.isBlank()) {
            throw new ResourceNotFoundException("Payment id is required");
        }
        String value = idOrCode.trim();
        Payment payment = value.matches("\\d+")
                ? paymentRepository.findById(Long.valueOf(value))
                        .orElseThrow(() -> new ResourceNotFoundException("Payment not found with id " + value))
                : paymentRepository.findByPaymentIdIgnoreCase(value)
                        .orElseThrow(() -> new ResourceNotFoundException("Payment not found with id " + value));
        requirePaymentAccess(payment, caller, value);
        return PaymentResponse.from(payment);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> paymentsOfOrder(String orderId, AuthenticatedUser caller) {
        if (orderId == null || orderId.isBlank()) {
            throw new ResourceNotFoundException("Order id is required");
        }
        List<Payment> payments = isAdmin(caller)
                ? paymentRepository.findByOrderIdIgnoreCase(orderId.trim())
                : caller == null || caller.userId() == null ? List.of()
                : paymentRepository.findByOrderIdIgnoreCaseAndUserId(orderId.trim(), caller.userId());
        if (payments.isEmpty()) {
            throw new ResourceNotFoundException("No payment found for order " + orderId);
        }
        return payments.stream().map(PaymentResponse::from).toList();
    }

    private Long paymentUserId(PaymentRequest request, AuthenticatedUser caller) {
        if (isAdmin(caller)) {
            return request.userId();
        }
        if (caller == null || caller.userId() == null) {
            throw new AccessDeniedException("A valid user identity is required to process payment");
        }
        if (request.userId() != null && !caller.userId().equals(request.userId())) {
            throw new AccessDeniedException("You can only process payments for your own account");
        }
        return caller.userId();
    }

    private void requirePaymentAccess(Payment payment, AuthenticatedUser caller, String requestedId) {
        if (isAdmin(caller) || (caller != null && caller.userId() != null
                && caller.userId().equals(payment.getUserId()))) {
            return;
        }
        // Same response as a missing payment so guessed ids do not disclose existence.
        throw new ResourceNotFoundException("Payment not found with id " + requestedId);
    }

    private boolean isAdmin(AuthenticatedUser caller) {
        return caller != null && "ADMIN".equalsIgnoreCase(caller.role());
    }

    /** PAY-10001, PAY-10002 ... derived from the database id. */
    private String paymentId(Long id) {
        return String.format("PAY-%05d", 10_000L + (id == null ? 0L : id));
    }
}
