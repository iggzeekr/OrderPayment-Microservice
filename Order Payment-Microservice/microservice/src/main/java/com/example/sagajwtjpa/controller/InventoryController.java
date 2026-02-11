package com.example.sagajwtjpa.controller;

import com.example.sagajwtjpa.entity.Inventory;
import com.example.sagajwtjpa.service.InventoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {
    
    private final InventoryService inventoryService;
    
    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }
    
    @PostMapping
    public ResponseEntity<Inventory> createProduct(@RequestBody CreateProductRequest request) {
        Inventory inventory = inventoryService.createProduct(
            request.getProductId(),
            request.getInitialQuantity()
        );
        return ResponseEntity.ok(inventory);
    }
    
    @GetMapping("/{productId}")
    public ResponseEntity<Inventory> getProduct(@PathVariable String productId) {
        Inventory inventory = inventoryService.getProduct(productId);
        return ResponseEntity.ok(inventory);
    }
    
    @GetMapping
    public ResponseEntity<List<Inventory>> getAllProducts() {
        List<Inventory> products = inventoryService.getAllProducts();
        return ResponseEntity.ok(products);
    }
    
    public static class CreateProductRequest {
        private String productId;
        private Integer initialQuantity;
        
        public String getProductId() { return productId; }
        public void setProductId(String productId) { this.productId = productId; }
        public Integer getInitialQuantity() { return initialQuantity; }
        public void setInitialQuantity(Integer initialQuantity) { this.initialQuantity = initialQuantity; }
    }
}
