package com.example.payment.service;

import com.example.payment.entity.Payment;
import com.example.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentServiceTest {

    private PaymentRepository repository;
    private PaymentService service;

    @BeforeEach
    void setUp() {
        repository = mock(PaymentRepository.class);
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        service = new PaymentService(repository);
    }

    private static Payment payment(Payment.PaymentStatus status) {
        return new Payment(7L, 42L, new BigDecimal("10.00"), status, LocalDateTime.now());
    }

    @Test
    void firstPaymentForAnOrderIsCharged() {
        when(repository.findByOrderId(42L)).thenReturn(Optional.empty());

        Payment p = service.processPayment(42L, new BigDecimal("10.00"));

        assertThat(p.getStatus()).isEqualTo(Payment.PaymentStatus.COMPLETED);
        verify(repository).save(any());
    }

    @Test
    void retriedPaymentReturnsTheExistingOneWithoutChargingAgain() {
        Payment existing = payment(Payment.PaymentStatus.COMPLETED);
        when(repository.findByOrderId(42L)).thenReturn(Optional.of(existing));

        assertThat(service.processPayment(42L, new BigDecimal("10.00"))).isSameAs(existing);
        verify(repository, never()).save(any());
    }

    @Test
    void refundOfAnUnchargedOrderIsANoOp() {
        when(repository.findByOrderId(42L)).thenReturn(Optional.empty());

        assertThatNoException().isThrownBy(() -> service.refundPayment(42L));
        verify(repository, never()).save(any());
    }

    @Test
    void refundMarksPaymentRefundedOnce() {
        Payment existing = payment(Payment.PaymentStatus.COMPLETED);
        when(repository.findByOrderId(42L)).thenReturn(Optional.of(existing));

        service.refundPayment(42L);
        service.refundPayment(42L);

        assertThat(existing.getStatus()).isEqualTo(Payment.PaymentStatus.REFUNDED);
        verify(repository).save(existing);
    }
}
