package com.example.sagaorchestrator.controller;

import com.example.sagaorchestrator.service.SagaOrchestratorService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/saga")
public class SagaOrchestratorController {
    
    private final SagaOrchestratorService sagaOrchestratorService;
    
    public SagaOrchestratorController(SagaOrchestratorService sagaOrchestratorService) {
        this.sagaOrchestratorService = sagaOrchestratorService;
    }
    
    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> executeSaga(@RequestBody ExecuteSagaRequest request,
                                                          @RequestHeader("X-Username") String username) {
        // In real scenario, get userId from username via auth-service
        Long userId = 1L; // Simplified
        
        SagaOrchestratorService.SagaResult result = sagaOrchestratorService.executeSaga(
            userId,
            request.getProductId(),
            request.getQuantity(),
            request.getTotalAmount()
        );
        
        Map<String, Object> response = new HashMap<>();
        if (result.isSuccess()) {
            response.put("success", true);
            response.put("orderId", result.getOrderId());
            response.put("message", "Saga executed successfully");
            return ResponseEntity.ok(response);
        } else {
            response.put("success", false);
            response.put("error", result.getErrorMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }
    
    public static class ExecuteSagaRequest {
        private String productId;
        private Integer quantity;
        private BigDecimal totalAmount;
        
        public String getProductId() { return productId; }
        public void setProductId(String productId) { this.productId = productId; }
        public Integer getQuantity() { return quantity; }
        public void setQuantity(Integer quantity) { this.quantity = quantity; }
        public BigDecimal getTotalAmount() { return totalAmount; }
        public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    }
}
