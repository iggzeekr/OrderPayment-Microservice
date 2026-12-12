package com.example.sagaorchestrator.service;

import com.example.sagaorchestrator.client.InventoryServiceClient;
import com.example.sagaorchestrator.client.OrderServiceClient;
import com.example.sagaorchestrator.client.PaymentServiceClient;
import com.example.sagaorchestrator.entity.SagaTransaction;
import com.example.sagaorchestrator.entity.SagaTransaction.SagaStatus;
import com.example.sagaorchestrator.repository.SagaTransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class SagaOrchestratorService {

    private static final Logger logger = LoggerFactory.getLogger(SagaOrchestratorService.class);
    static final int MAX_REASON_LENGTH = 1000;

    private final OrderServiceClient orderServiceClient;
    private final PaymentServiceClient paymentServiceClient;
    private final InventoryServiceClient inventoryServiceClient;
    private final SagaTransactionRepository sagaTransactionRepository;
    private final int compensationAttempts;
    private final long compensationBackoffMs;

    public SagaOrchestratorService(OrderServiceClient orderServiceClient,
                                   PaymentServiceClient paymentServiceClient,
                                   InventoryServiceClient inventoryServiceClient,
                                   SagaTransactionRepository sagaTransactionRepository,
                                   @Value("${saga.compensation.max-attempts:3}") int compensationAttempts,
                                   @Value("${saga.compensation.backoff-ms:200}") long compensationBackoffMs) {
        this.orderServiceClient = orderServiceClient;
        this.paymentServiceClient = paymentServiceClient;
        this.inventoryServiceClient = inventoryServiceClient;
        this.sagaTransactionRepository = sagaTransactionRepository;
        this.compensationAttempts = Math.max(1, compensationAttempts);
        this.compensationBackoffMs = Math.max(0, compensationBackoffMs);
    }

    /**
     * Deliberately not {@code @Transactional}: every state change is committed on its own (each repository save
     * runs in its own transaction), so the saga log survives a crash mid-way and no database connection is held
     * open while the remote services are called.
     */
    public SagaResult executeSaga(Long userId, String productId, Integer quantity, BigDecimal totalAmount) {
        String sagaId = UUID.randomUUID().toString();

        SagaTransaction sagaTransaction = new SagaTransaction();
        sagaTransaction.setSagaId(sagaId);
        sagaTransaction.setStatus(SagaStatus.STARTED);
        sagaTransaction.setCreatedAt(LocalDateTime.now());
        sagaTransaction = sagaTransactionRepository.save(sagaTransaction);

        logger.info("Starting saga execution with ID: {}", sagaId);

        Long orderId = null;
        boolean paymentAttempted = false;
        boolean inventoryUpdated = false;

        try {
            // Step 1: Create Order
            logger.info("Step 1: Creating order");
            OrderServiceClient.CreateOrderRequest orderRequest = new OrderServiceClient.CreateOrderRequest();
            orderRequest.userId = userId;
            orderRequest.productId = productId;
            orderRequest.quantity = quantity;
            orderRequest.totalAmount = totalAmount;

            OrderServiceClient.OrderResponse orderResponse = orderServiceClient.createOrder(orderRequest);
            orderId = orderResponse.id;
            sagaTransaction.setOrderId(orderId);
            sagaTransaction = advance(sagaTransaction, SagaStatus.ORDER_CREATED);
            logger.info("Order created: {}", orderId);

            // Step 2: Process Payment
            logger.info("Step 2: Processing payment");
            PaymentServiceClient.ProcessPaymentRequest paymentRequest = new PaymentServiceClient.ProcessPaymentRequest();
            paymentRequest.orderId = orderId;
            paymentRequest.amount = totalAmount;

            // Set before the call: a timeout or lost response can hide a payment that did go through,
            // so a failure from here on must always try a refund (the payment service treats it as a no-op
            // when nothing was charged).
            paymentAttempted = true;
            paymentServiceClient.processPayment(paymentRequest);
            sagaTransaction = advance(sagaTransaction, SagaStatus.PAYMENT_PROCESSED);
            logger.info("Payment processed for order: {}", orderId);

            // Step 3: Update Inventory
            logger.info("Step 3: Updating inventory");
            InventoryServiceClient.UpdateInventoryRequest inventoryRequest = new InventoryServiceClient.UpdateInventoryRequest();
            inventoryRequest.quantityChange = -quantity; // Negative to decrease

            inventoryServiceClient.updateInventory(productId, inventoryRequest);
            inventoryUpdated = true;
            sagaTransaction = advance(sagaTransaction, SagaStatus.INVENTORY_UPDATED);
            logger.info("Inventory updated for product: {}", productId);

            // Update order status to completed
            OrderServiceClient.UpdateStatusRequest statusRequest = new OrderServiceClient.UpdateStatusRequest();
            statusRequest.status = "COMPLETED";
            orderServiceClient.updateOrderStatus(orderId, statusRequest);

            sagaTransaction.setCompletedAt(LocalDateTime.now());
            advance(sagaTransaction, SagaStatus.COMPLETED);

            logger.info("Saga execution completed successfully: {}", sagaId);
            return SagaResult.success(orderId);

        } catch (Exception e) {
            logger.error("Saga {} failed: {}", sagaId, e.getMessage(), e);
            String reason = describe(e);

            sagaTransaction.setFailureReason(truncate(reason));
            sagaTransaction = advance(sagaTransaction, SagaStatus.COMPENSATING);

            List<String> compensationFailures = new ArrayList<>();
            boolean compensated = compensate(orderId, paymentAttempted, inventoryUpdated, productId, quantity, compensationFailures);

            if (!compensationFailures.isEmpty()) {
                sagaTransaction.setFailureReason(truncate(reason + "; compensation failed: " + String.join("; ", compensationFailures)));
                sagaTransaction.setStatus(SagaStatus.FAILED);
                logger.error("Saga {} needs manual attention, compensation failed: {}", sagaId, compensationFailures);
            } else {
                // COMPENSATED: every step that ran was undone; FAILED: the saga failed before changing anything.
                sagaTransaction.setStatus(compensated ? SagaStatus.COMPENSATED : SagaStatus.FAILED);
            }
            sagaTransaction.setCompletedAt(LocalDateTime.now());
            sagaTransactionRepository.save(sagaTransaction);

            return SagaResult.failure(reason);
        }
    }

    private SagaTransaction advance(SagaTransaction sagaTransaction, SagaStatus status) {
        sagaTransaction.setStatus(status);
        return sagaTransactionRepository.save(sagaTransaction);
    }

    /**
     * Undoes the completed steps in reverse order. Each step runs even when an earlier one fails, and the
     * idempotent ones (refund, cancel) are retried. Returns true when there was something to undo.
     */
    private boolean compensate(Long orderId, boolean paymentAttempted, boolean inventoryUpdated,
                               String productId, Integer quantity, List<String> failures) {
        logger.info("Starting compensation for order {}", orderId);
        boolean any = false;

        if (inventoryUpdated) {
            any = true;
            // Not idempotent (it adds a delta), so it is attempted once rather than retried.
            runStep("inventory rollback", 1, failures, () -> {
                InventoryServiceClient.UpdateInventoryRequest inventoryRequest = new InventoryServiceClient.UpdateInventoryRequest();
                inventoryRequest.quantityChange = quantity; // Positive to increase back
                inventoryServiceClient.updateInventory(productId, inventoryRequest);
            });
        }

        if (paymentAttempted && orderId != null) {
            any = true;
            runStep("payment refund", compensationAttempts, failures, () -> paymentServiceClient.refundPayment(orderId));
        }

        if (orderId != null) {
            any = true;
            runStep("order cancel", compensationAttempts, failures, () -> orderServiceClient.cancelOrder(orderId));
        }

        logger.info("Compensation finished for order {} with {} failure(s)", orderId, failures.size());
        return any;
    }

    private void runStep(String name, int attempts, List<String> failures, Runnable step) {
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                logger.info("Compensating: {} (attempt {}/{})", name, attempt, attempts);
                step.run();
                return;
            } catch (Exception e) {
                logger.warn("Compensation step '{}' failed on attempt {}/{}: {}", name, attempt, attempts, e.getMessage());
                if (attempt == attempts) {
                    failures.add(name + ": " + describe(e));
                    return;
                }
                sleep(compensationBackoffMs * attempt);
            }
        }
    }

    private static void sleep(long ms) {
        if (ms <= 0) return;
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private static String describe(Exception e) {
        return e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
    }

    static String truncate(String s) {
        return s.length() <= MAX_REASON_LENGTH ? s : s.substring(0, MAX_REASON_LENGTH - 3) + "...";
    }

    public static class SagaResult {
        private boolean success;
        private String errorMessage;
        private Long orderId;

        private SagaResult(boolean success, String errorMessage, Long orderId) {
            this.success = success;
            this.errorMessage = errorMessage;
            this.orderId = orderId;
        }

        public static SagaResult success(Long orderId) {
            return new SagaResult(true, null, orderId);
        }

        public static SagaResult failure(String errorMessage) {
            return new SagaResult(false, errorMessage, null);
        }

        public boolean isSuccess() { return success; }
        public String getErrorMessage() { return errorMessage; }
        public Long getOrderId() { return orderId; }
    }
}
