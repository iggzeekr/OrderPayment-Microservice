package com.example.sagaorchestrator.repository;

import com.example.sagaorchestrator.entity.SagaTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SagaTransactionRepository extends JpaRepository<SagaTransaction, Long> {
    Optional<SagaTransaction> findBySagaId(String sagaId);
    Optional<SagaTransaction> findByOrderId(Long orderId);
}
