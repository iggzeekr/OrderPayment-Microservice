package com.example.sagaorchestrator.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "inventory-service")
public interface InventoryServiceClient {
    
    @PutMapping("/api/inventory/{productId}/update")
    void updateInventory(@PathVariable String productId, @RequestBody UpdateInventoryRequest request);
    
    class UpdateInventoryRequest {
        public Integer quantityChange;
    }
}
