package com.paymentgateway.merchant.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
public class ApiKeyResponse {
    private UUID id;
    private String displayHint;
    private String environment;
    private String keyType;
    private String status;
    private Instant lastUsedAt;
    private Instant createdAt;
}
