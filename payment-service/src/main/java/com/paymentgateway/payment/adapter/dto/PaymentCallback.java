package com.paymentgateway.payment.adapter.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class PaymentCallback {

    private String providerRef;
    private String status;
    private BigDecimal amount;
    private String currency;
    private String rawPayload;
}
