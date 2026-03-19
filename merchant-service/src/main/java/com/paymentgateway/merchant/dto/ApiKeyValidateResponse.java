package com.paymentgateway.merchant.dto;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class ApiKeyValidateResponse {
    private boolean valid;
    private UUID merchantId;
    private String environment;
    private String keyType;
}
