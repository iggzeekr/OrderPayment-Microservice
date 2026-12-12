package com.example.sagaorchestrator.service;

import com.example.sagaorchestrator.client.InventoryServiceClient;
import com.example.sagaorchestrator.client.OrderServiceClient;
import com.example.sagaorchestrator.client.PaymentServiceClient;
import com.example.sagaorchestrator.entity.SagaTransaction;
import com.example.sagaorchestrator.entity.SagaTransaction.SagaStatus;
import com.example.sagaorchestrator.repository.SagaTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Runs the saga against a real (H2) database with the remote services mocked. */
@SpringBootTest
class SagaStatePersistenceTest {

    @MockBean
    OrderServiceClient orders;
    @MockBean
    PaymentServiceClient payments;
    @MockBean
    InventoryServiceClient inventory;

    @Autowired
    SagaOrchestratorService saga;
    @Autowired
    SagaTransactionRepository repository;
    @Autowired
    PlatformTransactionManager transactionManager;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        OrderServiceClient.OrderResponse order = new OrderServiceClient.OrderResponse();
        order.id = 42L;
        when(orders.createOrder(any())).thenReturn(order);
    }

    @Test
    void sagaRunsEndToEndAndStartsWithoutAnOrderId() {
        SagaOrchestratorService.SagaResult result = saga.executeSaga(1L, "P1", 2, new BigDecimal("10.00"));

        assertThat(result.isSuccess()).as("saga result: %s", result.getErrorMessage()).isTrue();
        assertThat(repository.findAll()).singleElement().satisfies(t -> {
            assertThat(t.getStatus()).isEqualTo(SagaStatus.COMPLETED);
            assertThat(t.getOrderId()).isEqualTo(42L);
            assertThat(t.getCompletedAt()).isNotNull();
        });
    }

    @Test
    void eachStepIsCommittedBeforeTheNextRemoteCall() {
        List<SagaStatus> visibleToOtherTransactions = new ArrayList<>();
        doAnswer(invocation -> {
            TransactionTemplate other = new TransactionTemplate(transactionManager);
            other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            other.executeWithoutResult(s -> repository.findAll().forEach(t -> visibleToOtherTransactions.add(t.getStatus())));
            return null;
        }).when(inventory).updateInventory(eq("P1"), any());

        saga.executeSaga(1L, "P1", 2, new BigDecimal("10.00"));

        assertThat(visibleToOtherTransactions).containsExactly(SagaStatus.PAYMENT_PROCESSED);
    }

    @Test
    void paymentTimeoutIsRefundedAndOrderCancelled() {
        when(payments.processPayment(any())).thenThrow(new RuntimeException("Read timed out executing POST http://payment-service/api/payments/process"));

        SagaOrchestratorService.SagaResult result = saga.executeSaga(1L, "P1", 2, new BigDecimal("10.00"));

        assertThat(result.isSuccess()).isFalse();
        verify(payments).refundPayment(42L);
        verify(orders).cancelOrder(42L);
        assertThat(repository.findAll()).singleElement().satisfies(t -> {
            assertThat(t.getStatus()).isEqualTo(SagaStatus.COMPENSATED);
            assertThat(t.getFailureReason()).contains("Read timed out");
        });
    }
}
