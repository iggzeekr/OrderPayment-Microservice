package com.example.sagaorchestrator.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "order-service")
public interface OrderServiceClient {
    
    @PostMapping("/api/orders")
    OrderResponse createOrder(@RequestBody CreateOrderRequest request);
    
    @PutMapping("/api/orders/{id}/status")
    OrderResponse updateOrderStatus(@PathVariable Long id, @RequestBody UpdateStatusRequest request);
    
    @PostMapping("/api/orders/{id}/cancel")
    void cancelOrder(@PathVariable Long id);
    
    class CreateOrderRequest {
        public Long userId;
        public String productId;
        public Integer quantity;
        public java.math.BigDecimal totalAmount;
    }
    
    class UpdateStatusRequest {
        public String status;
    }
    
    class OrderResponse {
        public Long id;
        public Long userId;
        public String productId;
        public Integer quantity;
        public java.math.BigDecimal totalAmount;
        public String status;
    }
}
