package com.example.sagajwtjpa.service;

import com.example.sagajwtjpa.entity.Order;
import com.example.sagajwtjpa.repository.OrderRepository;
import com.example.sagajwtjpa.saga.SagaContext;
import com.example.sagajwtjpa.saga.SagaOrchestrator;
import com.example.sagajwtjpa.saga.SagaResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    
    @Mock
    private OrderRepository orderRepository;
    
    @Mock
    private SagaOrchestrator sagaOrchestrator;
    
    @InjectMocks
    private OrderService orderService;
    
    private Order testOrder;
    
    @BeforeEach
    void setUp() {
        testOrder = new Order();
        testOrder.setId(1L);
        testOrder.setUserId(1L);
        testOrder.setProductId("PROD001");
        testOrder.setQuantity(2);
        testOrder.setTotalAmount(new BigDecimal("100.00"));
        testOrder.setStatus(Order.OrderStatus.COMPLETED);
    }
    
    @Test
    void testCreateOrder_Success() {
        SagaContext context = new SagaContext();
        context.setOrderId(1L);
        
        when(sagaOrchestrator.executeSaga(any(SagaContext.class))).thenReturn(SagaResult.success());
        when(orderRepository.findById(1L)).thenReturn(Optional.of(testOrder));
        
        Order result = orderService.createOrder(1L, "PROD001", 2, new BigDecimal("100.00"));
        
        assertNotNull(result);
        assertEquals(1L, result.getId());
        verify(sagaOrchestrator, times(1)).executeSaga(any(SagaContext.class));
    }
    
    @Test
    void testCreateOrder_SagaFailure() {
        when(sagaOrchestrator.executeSaga(any(SagaContext.class)))
                .thenReturn(SagaResult.failure("Saga execution failed"));
        
        assertThrows(RuntimeException.class, () -> {
            orderService.createOrder(1L, "PROD001", 2, new BigDecimal("100.00"));
        });
    }
    
    @Test
    void testGetUserOrders() {
        when(orderRepository.findByUserId(1L)).thenReturn(java.util.List.of(testOrder));
        
        var result = orderService.getUserOrders(1L);
        
        assertNotNull(result);
        assertEquals(1, result.size());
    }
    
    @Test
    void testGetOrderById_Success() {
        when(orderRepository.findById(1L)).thenReturn(Optional.of(testOrder));
        
        Order result = orderService.getOrderById(1L);
        
        assertNotNull(result);
        assertEquals(1L, result.getId());
    }
    
    @Test
    void testGetOrderById_NotFound() {
        when(orderRepository.findById(1L)).thenReturn(Optional.empty());
        
        assertThrows(RuntimeException.class, () -> {
            orderService.getOrderById(1L);
        });
    }
}
