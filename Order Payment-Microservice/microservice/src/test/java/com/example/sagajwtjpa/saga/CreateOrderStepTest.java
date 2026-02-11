package com.example.sagajwtjpa.saga;

import com.example.sagajwtjpa.entity.Order;
import com.example.sagajwtjpa.repository.OrderRepository;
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
class CreateOrderStepTest {
    
    @Mock
    private OrderRepository orderRepository;
    
    @InjectMocks
    private CreateOrderStep createOrderStep;
    
    private SagaContext context;
    private Order order;
    
    @BeforeEach
    void setUp() {
        context = new SagaContext();
        context.setUserId(1L);
        context.setProductId("PROD001");
        context.setQuantity(2);
        context.setTotalAmount(new BigDecimal("100.00"));
        
        order = new Order();
        order.setId(1L);
        order.setUserId(1L);
        order.setProductId("PROD001");
        order.setQuantity(2);
        order.setTotalAmount(new BigDecimal("100.00"));
    }
    
    @Test
    void testExecute_Success() {
        when(orderRepository.save(any(Order.class))).thenReturn(order);
        
        SagaResult result = createOrderStep.execute(context);
        
        assertTrue(result.isSuccess());
        assertTrue(context.isOrderCreated());
        assertEquals(1L, context.getOrderId());
        verify(orderRepository, times(1)).save(any(Order.class));
    }
    
    @Test
    void testExecute_Failure() {
        when(orderRepository.save(any(Order.class))).thenThrow(new RuntimeException("Database error"));
        
        SagaResult result = createOrderStep.execute(context);
        
        assertFalse(result.isSuccess());
        assertNotNull(result.getErrorMessage());
    }
    
    @Test
    void testCompensate_OrderCreated() {
        context.setOrderCreated(true);
        context.setOrderId(1L);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenReturn(order);
        
        createOrderStep.compensate(context);
        
        verify(orderRepository, times(1)).findById(1L);
        verify(orderRepository, times(1)).save(any(Order.class));
        assertEquals(Order.OrderStatus.CANCELLED, order.getStatus());
    }
    
    @Test
    void testCompensate_OrderNotCreated() {
        context.setOrderCreated(false);
        
        createOrderStep.compensate(context);
        
        verify(orderRepository, never()).findById(any());
        verify(orderRepository, never()).save(any(Order.class));
    }
}
