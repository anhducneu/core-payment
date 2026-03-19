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
public class PaymentFailedEvent {
    private String eventId;
    private String paymentId;
    private String merchantId;
    private String orderId;
    private BigDecimal amount;
    private String currency;
    private String failureReason;
    private Instant eventTime;
}
