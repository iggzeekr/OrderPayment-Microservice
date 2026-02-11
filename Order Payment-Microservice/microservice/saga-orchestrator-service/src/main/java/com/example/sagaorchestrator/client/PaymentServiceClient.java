package com.example.sagaorchestrator.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "payment-service")
public interface PaymentServiceClient {
    
    @PostMapping("/api/payments/process")
    PaymentResponse processPayment(@RequestBody ProcessPaymentRequest request);
    
    @PostMapping("/api/payments/refund/{orderId}")
    void refundPayment(@PathVariable Long orderId);
    
    class ProcessPaymentRequest {
        public Long orderId;
        public java.math.BigDecimal amount;
    }
    
    class PaymentResponse {
        public Long id;
        public Long orderId;
        public java.math.BigDecimal amount;
        public String status;
    }
}
