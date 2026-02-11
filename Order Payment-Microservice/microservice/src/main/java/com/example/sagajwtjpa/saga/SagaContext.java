package com.example.sagajwtjpa.saga;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class SagaContext {
    private String sagaId;
    private Long orderId;
    private Long userId;
    private String productId;
    private Integer quantity;
    private BigDecimal totalAmount;
    private Long paymentId;
    private boolean orderCreated = false;
    private boolean paymentProcessed = false;
    private boolean inventoryUpdated = false;
}
