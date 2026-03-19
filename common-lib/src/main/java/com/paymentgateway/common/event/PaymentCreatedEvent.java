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
public class PaymentCreatedEvent {
    private String eventId;
    private String paymentId;
    private String merchantId;
    private String orderId;
    private String method;
    private BigDecimal amount;
    private String currency;
    private Instant eventTime;
}
