package com.example.inventory.config;

import com.example.inventory.entity.Inventory;
import com.example.inventory.repository.InventoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {
    
    private final InventoryRepository inventoryRepository;
    
    public DataInitializer(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }
    
    @Override
    public void run(String... args) throws Exception {
        if (inventoryRepository.findByProductId("PROD001").isEmpty()) {
            Inventory inventory = new Inventory();
            inventory.setProductId("PROD001");
            inventory.setQuantity(100);
            inventoryRepository.save(inventory);
            System.out.println("Test product created: PROD001 (quantity: 100)");
        }
    }
}
