package com.paymentgateway.merchant.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class MerchantInfoResponse {
    private UUID id;
    private String status;
    private BigDecimal feePercent;
    private String webhookUrl;
    private String webhookSecret;
    private String tier;
    private int settlementDays;
}
