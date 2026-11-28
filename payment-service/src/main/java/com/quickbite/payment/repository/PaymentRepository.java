package com.quickbite.payment.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.quickbite.payment.entity.Payment;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByPaymentIdIgnoreCase(String paymentId);

    List<Payment> findByOrderIdIgnoreCase(String orderId);

    List<Payment> findByOrderIdIgnoreCaseAndUserId(String orderId, Long userId);
}
