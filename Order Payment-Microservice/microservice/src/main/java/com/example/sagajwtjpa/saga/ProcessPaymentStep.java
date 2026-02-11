package com.example.sagajwtjpa.saga;

import com.example.sagajwtjpa.entity.Payment;
import com.example.sagajwtjpa.repository.PaymentRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class ProcessPaymentStep implements SagaStep {
    
    private final PaymentRepository paymentRepository;
    
    public ProcessPaymentStep(PaymentRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }
    
    @Override
    public SagaResult execute(SagaContext context) {
        try {
            // Simulate payment processing
            // In real scenario, this would call a payment gateway
            
            Payment payment = new Payment();
            payment.setOrderId(context.getOrderId());
            payment.setAmount(context.getTotalAmount());
            payment.setStatus(Payment.PaymentStatus.COMPLETED);
            payment.setCreatedAt(LocalDateTime.now());
            
            Payment savedPayment = paymentRepository.save(payment);
            context.setPaymentId(savedPayment.getId());
            context.setPaymentProcessed(true);
            
            return SagaResult.success();
        } catch (Exception e) {
            return SagaResult.failure("Failed to process payment: " + e.getMessage());
        }
    }
    
    @Override
    public void compensate(SagaContext context) {
        if (context.isPaymentProcessed() && context.getPaymentId() != null) {
            paymentRepository.findById(context.getPaymentId()).ifPresent(payment -> {
                payment.setStatus(Payment.PaymentStatus.REFUNDED);
                paymentRepository.save(payment);
            });
        }
    }
}
