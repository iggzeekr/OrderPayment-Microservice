package com.example.sagajwtjpa.service;

import com.example.sagajwtjpa.entity.Inventory;
import com.example.sagajwtjpa.repository.InventoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class InventoryService {
    
    private final InventoryRepository inventoryRepository;
    
    public InventoryService(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }
    
    @Transactional
    public Inventory createProduct(String productId, Integer initialQuantity) {
        Inventory inventory = new Inventory();
        inventory.setProductId(productId);
        inventory.setQuantity(initialQuantity);
        return inventoryRepository.save(inventory);
    }
    
    public Inventory getProduct(String productId) {
        return inventoryRepository.findByProductId(productId)
                .orElseThrow(() -> new RuntimeException("Product not found"));
    }
    
    public List<Inventory> getAllProducts() {
        return inventoryRepository.findAll();
    }
}
