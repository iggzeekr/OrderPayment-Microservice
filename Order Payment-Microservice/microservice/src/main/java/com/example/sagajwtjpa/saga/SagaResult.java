package com.example.sagajwtjpa.saga;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class SagaResult {
    private boolean success;
    private String errorMessage;
    
    public static SagaResult success() {
        return new SagaResult(true, null);
    }
    
    public static SagaResult failure(String errorMessage) {
        return new SagaResult(false, errorMessage);
    }
}
