package com.example.sagaorchestrator.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "saga_transactions")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SagaTransaction {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private String sagaId;
    
    // Null until the order service has created the order; the saga is recorded before that call.
    private Long orderId;
    
    @Enumerated(EnumType.STRING)
    private SagaStatus status;
    
    @Column(nullable = false)
    private LocalDateTime createdAt;
    
    private LocalDateTime completedAt;
    
    @Column(length = 1000)
    private String failureReason;
    
    public enum SagaStatus {
        STARTED, ORDER_CREATED, PAYMENT_PROCESSED, INVENTORY_UPDATED, 
        COMPLETED, COMPENSATING, COMPENSATED, FAILED
    }
}
