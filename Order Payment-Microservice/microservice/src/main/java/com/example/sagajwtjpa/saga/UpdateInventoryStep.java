package com.example.sagajwtjpa.saga;

import com.example.sagajwtjpa.entity.Inventory;
import com.example.sagajwtjpa.repository.InventoryRepository;
import org.springframework.stereotype.Component;

@Component
public class UpdateInventoryStep implements SagaStep {
    
    private final InventoryRepository inventoryRepository;
    
    public UpdateInventoryStep(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }
    
    @Override
    public SagaResult execute(SagaContext context) {
        try {
            Inventory inventory = inventoryRepository.findByProductId(context.getProductId())
                    .orElseThrow(() -> new RuntimeException("Product not found in inventory"));
            
            if (inventory.getQuantity() < context.getQuantity()) {
                return SagaResult.failure("Insufficient inventory");
            }
            
            inventory.setQuantity(inventory.getQuantity() - context.getQuantity());
            inventoryRepository.save(inventory);
            context.setInventoryUpdated(true);
            
            return SagaResult.success();
        } catch (Exception e) {
            return SagaResult.failure("Failed to update inventory: " + e.getMessage());
        }
    }
    
    @Override
    public void compensate(SagaContext context) {
        if (context.isInventoryUpdated()) {
            inventoryRepository.findByProductId(context.getProductId()).ifPresent(inventory -> {
                inventory.setQuantity(inventory.getQuantity() + context.getQuantity());
                inventoryRepository.save(inventory);
            });
        }
    }
}
