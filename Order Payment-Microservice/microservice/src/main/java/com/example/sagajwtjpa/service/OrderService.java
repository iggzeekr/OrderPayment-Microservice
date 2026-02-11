package com.example.sagajwtjpa.service;

import com.example.sagajwtjpa.entity.Order;
import com.example.sagajwtjpa.repository.OrderRepository;
import com.example.sagajwtjpa.saga.SagaContext;
import com.example.sagajwtjpa.saga.SagaOrchestrator;
import com.example.sagajwtjpa.saga.SagaResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class OrderService {
    
    private final OrderRepository orderRepository;
    private final SagaOrchestrator sagaOrchestrator;
    
    public OrderService(OrderRepository orderRepository, SagaOrchestrator sagaOrchestrator) {
        this.orderRepository = orderRepository;
        this.sagaOrchestrator = sagaOrchestrator;
    }
    
    @Transactional
    public Order createOrder(Long userId, String productId, Integer quantity, BigDecimal totalAmount) {
        SagaContext context = new SagaContext();
        context.setUserId(userId);
        context.setProductId(productId);
        context.setQuantity(quantity);
        context.setTotalAmount(totalAmount);
        
        SagaResult result = sagaOrchestrator.executeSaga(context);
        
        if (!result.isSuccess()) {
            throw new RuntimeException("Order creation failed: " + result.getErrorMessage());
        }
        
        return orderRepository.findById(context.getOrderId())
                .orElseThrow(() -> new RuntimeException("Order not found after saga execution"));
    }
    
    public List<Order> getUserOrders(Long userId) {
        return orderRepository.findByUserId(userId);
    }
    
    public Order getOrderById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));
    }
}
