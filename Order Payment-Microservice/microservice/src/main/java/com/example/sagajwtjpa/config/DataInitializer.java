package com.example.sagajwtjpa.config;

import com.example.sagajwtjpa.entity.Inventory;
import com.example.sagajwtjpa.entity.User;
import com.example.sagajwtjpa.repository.InventoryRepository;
import com.example.sagajwtjpa.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class DataInitializer implements CommandLineRunner {
    
    private final UserRepository userRepository;
    private final InventoryRepository inventoryRepository;
    private final PasswordEncoder passwordEncoder;
    
    public DataInitializer(UserRepository userRepository,
                          InventoryRepository inventoryRepository,
                          PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.inventoryRepository = inventoryRepository;
        this.passwordEncoder = passwordEncoder;
    }
    
    @Override
    public void run(String... args) throws Exception {
        // Create test user if not exists
        if (!userRepository.existsByUsername("testuser")) {
            User user = new User();
            user.setUsername("testuser");
            user.setPassword(passwordEncoder.encode("password"));
            user.setEmail("test@example.com");
            user.setRoles(Set.of(User.Role.ROLE_USER));
            userRepository.save(user);
            System.out.println("Test user created: testuser / password");
        }
        
        // Create test inventory if not exists
        if (inventoryRepository.findByProductId("PROD001").isEmpty()) {
            Inventory inventory = new Inventory();
            inventory.setProductId("PROD001");
            inventory.setQuantity(100);
            inventoryRepository.save(inventory);
            System.out.println("Test product created: PROD001 (quantity: 100)");
        }
    }
}
