package com.paymentgateway.payment.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class MerchantInfoDto {

    private UUID id;
    private String status;
    private BigDecimal feePercent;
    private String webhookUrl;
    private String webhookSecret;
    private String tier;
    private int settlementDays;
}
