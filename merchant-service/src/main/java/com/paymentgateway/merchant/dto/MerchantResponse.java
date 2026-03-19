package com.paymentgateway.merchant.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
public class MerchantResponse {
    private UUID id;
    private String businessName;
    private String email;
    private String phone;
    private String country;
    private String status;
    private String kybStatus;
    private String tier;
    private String webhookUrl;
    private BigDecimal feePercent;
    private int settlementDays;
    private String bankAccount;
    private Instant createdAt;
}
