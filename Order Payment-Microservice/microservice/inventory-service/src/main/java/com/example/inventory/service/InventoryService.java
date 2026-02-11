package com.example.inventory.service;

import com.example.inventory.entity.Inventory;
import com.example.inventory.repository.InventoryRepository;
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
    
    @Transactional
    public void updateInventory(String productId, Integer quantityChange) {
        Inventory inventory = getProduct(productId);
        int newQuantity = inventory.getQuantity() + quantityChange;
        
        if (newQuantity < 0) {
            throw new RuntimeException("Insufficient inventory");
        }
        
        inventory.setQuantity(newQuantity);
        inventoryRepository.save(inventory);
    }
    
    public List<Inventory> getAllProducts() {
        return inventoryRepository.findAll();
    }
}
