package com.example.sagajwtjpa.repository;

import com.example.sagajwtjpa.entity.SagaTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SagaTransactionRepository extends JpaRepository<SagaTransaction, Long> {
    Optional<SagaTransaction> findBySagaId(String sagaId);
    Optional<SagaTransaction> findByOrderId(Long orderId);
}
