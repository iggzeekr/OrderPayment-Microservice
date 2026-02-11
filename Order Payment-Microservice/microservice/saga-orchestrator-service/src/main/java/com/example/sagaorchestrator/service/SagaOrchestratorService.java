package com.example.sagaorchestrator.service;

import com.example.sagaorchestrator.client.InventoryServiceClient;
import com.example.sagaorchestrator.client.OrderServiceClient;
import com.example.sagaorchestrator.client.PaymentServiceClient;
import com.example.sagaorchestrator.entity.SagaTransaction;
import com.example.sagaorchestrator.repository.SagaTransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class SagaOrchestratorService {
    
    private static final Logger logger = LoggerFactory.getLogger(SagaOrchestratorService.class);
    
    private final OrderServiceClient orderServiceClient;
    private final PaymentServiceClient paymentServiceClient;
    private final InventoryServiceClient inventoryServiceClient;
    private final SagaTransactionRepository sagaTransactionRepository;
    
    public SagaOrchestratorService(OrderServiceClient orderServiceClient,
                                   PaymentServiceClient paymentServiceClient,
                                   InventoryServiceClient inventoryServiceClient,
                                   SagaTransactionRepository sagaTransactionRepository) {
        this.orderServiceClient = orderServiceClient;
        this.paymentServiceClient = paymentServiceClient;
        this.inventoryServiceClient = inventoryServiceClient;
        this.sagaTransactionRepository = sagaTransactionRepository;
    }
    
    @Transactional
    public SagaResult executeSaga(Long userId, String productId, Integer quantity, java.math.BigDecimal totalAmount) {
        String sagaId = UUID.randomUUID().toString();
        
        SagaTransaction sagaTransaction = new SagaTransaction();
        sagaTransaction.setSagaId(sagaId);
        sagaTransaction.setStatus(SagaTransaction.SagaStatus.STARTED);
        sagaTransaction.setCreatedAt(LocalDateTime.now());
        sagaTransactionRepository.save(sagaTransaction);
        
        logger.info("Starting saga execution with ID: {}", sagaId);
        
        Long orderId = null;
        boolean orderCreated = false;
        boolean paymentProcessed = false;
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
            orderCreated = true;
            sagaTransaction.setOrderId(orderId);
            sagaTransaction.setStatus(SagaTransaction.SagaStatus.ORDER_CREATED);
            sagaTransactionRepository.save(sagaTransaction);
            logger.info("Order created: {}", orderId);
            
            // Step 2: Process Payment
            logger.info("Step 2: Processing payment");
            PaymentServiceClient.ProcessPaymentRequest paymentRequest = new PaymentServiceClient.ProcessPaymentRequest();
            paymentRequest.orderId = orderId;
            paymentRequest.amount = totalAmount;
            
            paymentServiceClient.processPayment(paymentRequest);
            paymentProcessed = true;
            sagaTransaction.setStatus(SagaTransaction.SagaStatus.PAYMENT_PROCESSED);
            sagaTransactionRepository.save(sagaTransaction);
            logger.info("Payment processed for order: {}", orderId);
            
            // Step 3: Update Inventory
            logger.info("Step 3: Updating inventory");
            InventoryServiceClient.UpdateInventoryRequest inventoryRequest = new InventoryServiceClient.UpdateInventoryRequest();
            inventoryRequest.quantityChange = -quantity; // Negative to decrease
            
            inventoryServiceClient.updateInventory(productId, inventoryRequest);
            inventoryUpdated = true;
            sagaTransaction.setStatus(SagaTransaction.SagaStatus.INVENTORY_UPDATED);
            sagaTransactionRepository.save(sagaTransaction);
            logger.info("Inventory updated for product: {}", productId);
            
            // Update order status to completed
            OrderServiceClient.UpdateStatusRequest statusRequest = new OrderServiceClient.UpdateStatusRequest();
            statusRequest.status = "COMPLETED";
            orderServiceClient.updateOrderStatus(orderId, statusRequest);
            
            sagaTransaction.setStatus(SagaTransaction.SagaStatus.COMPLETED);
            sagaTransaction.setCompletedAt(LocalDateTime.now());
            sagaTransactionRepository.save(sagaTransaction);
            
            logger.info("Saga execution completed successfully: {}", sagaId);
            return SagaResult.success(orderId);
            
        } catch (Exception e) {
            logger.error("Saga execution failed: {}", e.getMessage(), e);
            
            // Compensation
            compensate(orderId, orderCreated, paymentProcessed, inventoryUpdated, productId, quantity);
            
            sagaTransaction.setStatus(SagaTransaction.SagaStatus.FAILED);
            sagaTransaction.setFailureReason(e.getMessage());
            sagaTransactionRepository.save(sagaTransaction);
            
            return SagaResult.failure(e.getMessage());
        }
    }
    
    private void compensate(Long orderId, boolean orderCreated, boolean paymentProcessed, 
                           boolean inventoryUpdated, String productId, Integer quantity) {
        logger.info("Starting compensation for saga");
        
        try {
            // Step 3: Rollback Inventory
            if (inventoryUpdated) {
                logger.info("Compensating: Rolling back inventory");
                InventoryServiceClient.UpdateInventoryRequest inventoryRequest = new InventoryServiceClient.UpdateInventoryRequest();
                inventoryRequest.quantityChange = quantity; // Positive to increase back
                inventoryServiceClient.updateInventory(productId, inventoryRequest);
            }
            
            // Step 2: Refund Payment
            if (paymentProcessed && orderId != null) {
                logger.info("Compensating: Refunding payment");
                paymentServiceClient.refundPayment(orderId);
            }
            
            // Step 1: Cancel Order
            if (orderCreated && orderId != null) {
                logger.info("Compensating: Cancelling order");
                orderServiceClient.cancelOrder(orderId);
            }
            
            logger.info("Compensation completed");
        } catch (Exception e) {
            logger.error("Compensation failed: {}", e.getMessage(), e);
        }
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
