package com.example.sagajwtjpa.saga;

import com.example.sagajwtjpa.entity.SagaTransaction;
import com.example.sagajwtjpa.repository.SagaTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SagaOrchestratorTest {
    
    @Mock
    private CreateOrderStep createOrderStep;
    
    @Mock
    private ProcessPaymentStep processPaymentStep;
    
    @Mock
    private UpdateInventoryStep updateInventoryStep;
    
    @Mock
    private SagaTransactionRepository sagaTransactionRepository;
    
    @InjectMocks
    private SagaOrchestrator sagaOrchestrator;
    
    private SagaContext context;
    private SagaTransaction sagaTransaction;
    
    @BeforeEach
    void setUp() {
        context = new SagaContext();
        context.setUserId(1L);
        context.setProductId("PROD001");
        context.setQuantity(2);
        context.setTotalAmount(new BigDecimal("100.00"));
        
        sagaTransaction = new SagaTransaction();
        sagaTransaction.setId(1L);
        sagaTransaction.setSagaId("test-saga-id");
        sagaTransaction.setOrderId(1L);
        
        // Set up the orchestrator with mocked steps
        sagaOrchestrator = new SagaOrchestrator(
            Arrays.asList(createOrderStep, processPaymentStep, updateInventoryStep),
            sagaTransactionRepository
        );
    }
    
    @Test
    void testExecuteSaga_Success() {
        when(sagaTransactionRepository.save(any(SagaTransaction.class))).thenReturn(sagaTransaction);
        when(sagaTransactionRepository.findBySagaId(anyString())).thenReturn(Optional.of(sagaTransaction));
        
        when(createOrderStep.execute(any(SagaContext.class))).thenReturn(SagaResult.success());
        when(processPaymentStep.execute(any(SagaContext.class))).thenReturn(SagaResult.success());
        when(updateInventoryStep.execute(any(SagaContext.class))).thenReturn(SagaResult.success());
        
        SagaResult result = sagaOrchestrator.executeSaga(context);
        
        assertTrue(result.isSuccess());
        verify(createOrderStep, times(1)).execute(any(SagaContext.class));
        verify(processPaymentStep, times(1)).execute(any(SagaContext.class));
        verify(updateInventoryStep, times(1)).execute(any(SagaContext.class));
        verify(createOrderStep, never()).compensate(any(SagaContext.class));
    }
    
    @Test
    void testExecuteSaga_Failure_Compensation() {
        when(sagaTransactionRepository.save(any(SagaTransaction.class))).thenReturn(sagaTransaction);
        when(sagaTransactionRepository.findBySagaId(anyString())).thenReturn(Optional.of(sagaTransaction));
        
        when(createOrderStep.execute(any(SagaContext.class))).thenReturn(SagaResult.success());
        when(processPaymentStep.execute(any(SagaContext.class)))
                .thenReturn(SagaResult.failure("Payment failed"));
        
        SagaResult result = sagaOrchestrator.executeSaga(context);
        
        assertFalse(result.isSuccess());
        verify(createOrderStep, times(1)).execute(any(SagaContext.class));
        verify(processPaymentStep, times(1)).execute(any(SagaContext.class));
        verify(createOrderStep, times(1)).compensate(any(SagaContext.class));
        verify(updateInventoryStep, never()).execute(any(SagaContext.class));
    }
}
