package com.paymentgateway.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRefundedEvent {
    private String eventId;
    private String paymentId;
    private String merchantId;
    private String walletId;
    private BigDecimal amount;
    private BigDecimal feeAmount;
    private String currency;
    private String refundId;
    private Instant eventTime;
}
