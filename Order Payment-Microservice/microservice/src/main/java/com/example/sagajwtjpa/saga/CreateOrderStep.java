package com.example.sagajwtjpa.saga;

import com.example.sagajwtjpa.entity.Order;
import com.example.sagajwtjpa.repository.OrderRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class CreateOrderStep implements SagaStep {
    
    private final OrderRepository orderRepository;
    
    public CreateOrderStep(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }
    
    @Override
    public SagaResult execute(SagaContext context) {
        try {
            Order order = new Order();
            order.setUserId(context.getUserId());
            order.setProductId(context.getProductId());
            order.setQuantity(context.getQuantity());
            order.setTotalAmount(context.getTotalAmount());
            order.setStatus(Order.OrderStatus.PENDING);
            order.setCreatedAt(LocalDateTime.now());
            
            Order savedOrder = orderRepository.save(order);
            context.setOrderId(savedOrder.getId());
            context.setOrderCreated(true);
            
            return SagaResult.success();
        } catch (Exception e) {
            return SagaResult.failure("Failed to create order: " + e.getMessage());
        }
    }
    
    @Override
    public void compensate(SagaContext context) {
        if (context.isOrderCreated() && context.getOrderId() != null) {
            orderRepository.findById(context.getOrderId()).ifPresent(order -> {
                order.setStatus(Order.OrderStatus.CANCELLED);
                orderRepository.save(order);
            });
        }
    }
}
