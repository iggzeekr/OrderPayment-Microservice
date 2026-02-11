package com.example.sagajwtjpa.saga;

public interface SagaStep {
    SagaResult execute(SagaContext context);
    void compensate(SagaContext context);
}
