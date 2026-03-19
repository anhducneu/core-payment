package com.paymentgateway.payment.adapter.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class RefundRequest {

    private String providerRef;
    private BigDecimal amount;
    private String currency;
    private String reason;
}
