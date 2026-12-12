package com.example.sagaorchestrator.service;

import com.example.sagaorchestrator.client.InventoryServiceClient;
import com.example.sagaorchestrator.client.OrderServiceClient;
import com.example.sagaorchestrator.client.PaymentServiceClient;
import com.example.sagaorchestrator.entity.SagaTransaction;
import com.example.sagaorchestrator.entity.SagaTransaction.SagaStatus;
import com.example.sagaorchestrator.repository.SagaTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SagaOrchestratorServiceTest {

    private static final long ORDER_ID = 42L;

    private OrderServiceClient orders;
    private PaymentServiceClient payments;
    private InventoryServiceClient inventory;
    private SagaOrchestratorService saga;
    private final List<SagaStatus> statuses = new ArrayList<>();
    private SagaTransaction last;

    @BeforeEach
    void setUp() {
        orders = mock(OrderServiceClient.class);
        payments = mock(PaymentServiceClient.class);
        inventory = mock(InventoryServiceClient.class);
        SagaTransactionRepository repository = mock(SagaTransactionRepository.class);
        when(repository.save(any())).thenAnswer(invocation -> {
            last = invocation.getArgument(0);
            statuses.add(last.getStatus());
            return last;
        });
        OrderServiceClient.OrderResponse order = new OrderServiceClient.OrderResponse();
        order.id = ORDER_ID;
        when(orders.createOrder(any())).thenReturn(order);
        saga = new SagaOrchestratorService(orders, payments, inventory, repository, 3, 0);
    }

    private SagaOrchestratorService.SagaResult run() {
        return saga.executeSaga(1L, "P1", 2, new BigDecimal("10.00"));
    }

    @Test
    void happyPathRecordsEveryStep() {
        SagaOrchestratorService.SagaResult result = run();

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getOrderId()).isEqualTo(ORDER_ID);
        assertThat(statuses).containsExactly(SagaStatus.STARTED, SagaStatus.ORDER_CREATED, SagaStatus.PAYMENT_PROCESSED,
                SagaStatus.INVENTORY_UPDATED, SagaStatus.COMPLETED);
        verify(payments, never()).refundPayment(anyLong());
        verify(orders, never()).cancelOrder(anyLong());
    }

    @Test
    void ambiguousPaymentFailureIsRefundedAndOrderCancelled() {
        when(payments.processPayment(any())).thenThrow(new RuntimeException("Read timed out"));

        SagaOrchestratorService.SagaResult result = run();

        assertThat(result.isSuccess()).isFalse();
        verify(payments).refundPayment(ORDER_ID);
        verify(orders).cancelOrder(ORDER_ID);
        verify(inventory, never()).updateInventory(any(), any());
        assertThat(statuses).containsExactly(SagaStatus.STARTED, SagaStatus.ORDER_CREATED, SagaStatus.COMPENSATING, SagaStatus.COMPENSATED);
    }

    @Test
    void insufficientInventoryRefundsAndCancelsWithoutTouchingStock() {
        doThrow(new RuntimeException("Insufficient inventory")).when(inventory).updateInventory(eq("P1"), any());

        run();

        verify(inventory, times(1)).updateInventory(any(), any()); // no rollback: the decrement never happened
        verify(payments).refundPayment(ORDER_ID);
        verify(orders).cancelOrder(ORDER_ID);
        assertThat(last.getStatus()).isEqualTo(SagaStatus.COMPENSATED);
        assertThat(last.getFailureReason()).isEqualTo("Insufficient inventory");
    }

    @Test
    void failureAfterInventoryUpdateRestoresStock() {
        when(orders.updateOrderStatus(eq(ORDER_ID), any())).thenThrow(new RuntimeException("order-service unavailable"));

        run();

        ArgumentCaptor<InventoryServiceClient.UpdateInventoryRequest> changes = ArgumentCaptor.forClass(InventoryServiceClient.UpdateInventoryRequest.class);
        verify(inventory, times(2)).updateInventory(eq("P1"), changes.capture());
        assertThat(changes.getAllValues()).extracting(r -> r.quantityChange).containsExactly(-2, 2);
        verify(payments).refundPayment(ORDER_ID);
        verify(orders).cancelOrder(ORDER_ID);
        assertThat(last.getStatus()).isEqualTo(SagaStatus.COMPENSATED);
    }

    @Test
    void refundFailureDoesNotSkipOrderCancellation() {
        when(payments.processPayment(any())).thenThrow(new RuntimeException("payment down"));
        doThrow(new RuntimeException("refund down")).when(payments).refundPayment(ORDER_ID);

        run();

        verify(payments, times(3)).refundPayment(ORDER_ID);
        verify(orders).cancelOrder(ORDER_ID);
        assertThat(last.getStatus()).isEqualTo(SagaStatus.FAILED);
        assertThat(last.getFailureReason()).contains("payment down").contains("compensation failed: payment refund: refund down");
    }

    @Test
    void compensationStepIsRetriedUntilItSucceeds() {
        when(payments.processPayment(any())).thenThrow(new RuntimeException("payment down"));
        doThrow(new RuntimeException("blip")).doNothing().when(payments).refundPayment(ORDER_ID);

        run();

        verify(payments, times(2)).refundPayment(ORDER_ID);
        assertThat(last.getStatus()).isEqualTo(SagaStatus.COMPENSATED);
    }

    @Test
    void failedOrderCreationNeedsNoCompensation() {
        when(orders.createOrder(any())).thenThrow(new RuntimeException("order-service unavailable"));

        SagaOrchestratorService.SagaResult result = run();

        assertThat(result.isSuccess()).isFalse();
        verify(payments, never()).processPayment(any());
        verify(payments, never()).refundPayment(anyLong());
        verify(orders, never()).cancelOrder(anyLong());
        assertThat(last.getStatus()).isEqualTo(SagaStatus.FAILED);
        assertThat(last.getOrderId()).isNull();
    }

    @Test
    void longFailureReasonsAreTruncatedToTheColumnSize() {
        when(payments.processPayment(any())).thenThrow(new RuntimeException("x".repeat(5000)));
        doNothing().when(payments).refundPayment(ORDER_ID);

        run();

        assertThat(last.getFailureReason()).hasSize(SagaOrchestratorService.MAX_REASON_LENGTH).endsWith("...");
    }
}
