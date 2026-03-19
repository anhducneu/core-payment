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
public class SettlementCompletedEvent {
    private String eventId;
    private String settlementId;
    private String merchantId;
    private BigDecimal netAmount;
    private String currency;
    private String bankAccount;
    private Instant settledAt;
    private Instant eventTime;
}
