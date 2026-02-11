package com.example.sagajwtjpa.saga;

import com.example.sagajwtjpa.entity.SagaTransaction;
import com.example.sagajwtjpa.repository.SagaTransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Component
public class SagaOrchestrator {
    
    private static final Logger logger = LoggerFactory.getLogger(SagaOrchestrator.class);
    
    private final List<SagaStep> sagaSteps;
    private final SagaTransactionRepository sagaTransactionRepository;
    
    public SagaOrchestrator(List<SagaStep> sagaSteps, 
                           SagaTransactionRepository sagaTransactionRepository) {
        this.sagaSteps = sagaSteps;
        this.sagaTransactionRepository = sagaTransactionRepository;
    }
    
    @Transactional
    public SagaResult executeSaga(SagaContext context) {
        String sagaId = UUID.randomUUID().toString();
        context.setSagaId(sagaId);
        
        SagaTransaction sagaTransaction = new SagaTransaction();
        sagaTransaction.setSagaId(sagaId);
        sagaTransaction.setOrderId(context.getOrderId());
        sagaTransaction.setStatus(SagaTransaction.SagaStatus.STARTED);
        sagaTransaction.setCreatedAt(LocalDateTime.now());
        sagaTransactionRepository.save(sagaTransaction);
        
        logger.info("Starting saga execution with ID: {}", sagaId);
        
        try {
            for (SagaStep step : sagaSteps) {
                logger.info("Executing step: {}", step.getClass().getSimpleName());
                
                SagaResult result = step.execute(context);
                
                if (!result.isSuccess()) {
                    logger.error("Step {} failed: {}", step.getClass().getSimpleName(), result.getErrorMessage());
                    compensate(context, step);
                    updateSagaStatus(sagaId, SagaTransaction.SagaStatus.FAILED, result.getErrorMessage());
                    return result;
                }
                
                updateSagaStatus(sagaId, getStatusForStep(step), null);
            }
            
            updateSagaStatus(sagaId, SagaTransaction.SagaStatus.COMPLETED, null);
            logger.info("Saga execution completed successfully: {}", sagaId);
            
            return SagaResult.success();
            
        } catch (Exception e) {
            logger.error("Saga execution failed: {}", e.getMessage(), e);
            compensate(context, null);
            updateSagaStatus(sagaId, SagaTransaction.SagaStatus.FAILED, e.getMessage());
            return SagaResult.failure(e.getMessage());
        }
    }
    
    private void compensate(SagaContext context, SagaStep failedStep) {
        logger.info("Starting compensation for saga: {}", context.getSagaId());
        
        updateSagaStatus(context.getSagaId(), SagaTransaction.SagaStatus.COMPENSATING, null);
        
        int failedStepIndex = failedStep != null ? sagaSteps.indexOf(failedStep) : sagaSteps.size();
        
        for (int i = failedStepIndex - 1; i >= 0; i--) {
            SagaStep step = sagaSteps.get(i);
            try {
                logger.info("Compensating step: {}", step.getClass().getSimpleName());
                step.compensate(context);
            } catch (Exception e) {
                logger.error("Compensation failed for step {}: {}", step.getClass().getSimpleName(), e.getMessage());
            }
        }
        
        updateSagaStatus(context.getSagaId(), SagaTransaction.SagaStatus.COMPENSATED, null);
    }
    
    private void updateSagaStatus(String sagaId, SagaTransaction.SagaStatus status, String failureReason) {
        sagaTransactionRepository.findBySagaId(sagaId).ifPresent(saga -> {
            saga.setStatus(status);
            if (failureReason != null) {
                saga.setFailureReason(failureReason);
            }
            if (status == SagaTransaction.SagaStatus.COMPLETED || 
                status == SagaTransaction.SagaStatus.COMPENSATED) {
                saga.setCompletedAt(LocalDateTime.now());
            }
            sagaTransactionRepository.save(saga);
        });
    }
    
    private SagaTransaction.SagaStatus getStatusForStep(SagaStep step) {
        if (step instanceof CreateOrderStep) {
            return SagaTransaction.SagaStatus.ORDER_CREATED;
        } else if (step instanceof ProcessPaymentStep) {
            return SagaTransaction.SagaStatus.PAYMENT_PROCESSED;
        } else if (step instanceof UpdateInventoryStep) {
            return SagaTransaction.SagaStatus.INVENTORY_UPDATED;
        }
        return SagaTransaction.SagaStatus.STARTED;
    }
}
