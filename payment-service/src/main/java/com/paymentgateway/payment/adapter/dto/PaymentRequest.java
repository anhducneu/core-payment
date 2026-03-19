package com.paymentgateway.payment.adapter.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class PaymentRequest {

    private UUID merchantId;
    private String orderId;
    private BigDecimal amount;
    private String currency;
    private String description;
    private String returnUrl;
    private String idempotencyKey;
}
