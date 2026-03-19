package com.paymentgateway.merchant.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class MerchantBalanceResponse {
    private BigDecimal available;
    private BigDecimal pending;
    private BigDecimal reserved;
    private String currency;
}
