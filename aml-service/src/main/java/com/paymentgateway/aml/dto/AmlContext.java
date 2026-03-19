package com.paymentgateway.aml.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AmlContext {

    private UUID paymentId;
    private UUID merchantId;
    private UUID walletId;
    private BigDecimal amount;
    private String method;
    private String currency;
}
