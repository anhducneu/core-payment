package com.paymentgateway.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AmlAlertCreatedEvent {
    private String eventId;
    private String alertId;
    private String ruleCode;
    private String severity;
    private String merchantId;
    private String walletId;
    private String paymentId;
    private String description;
    private Instant eventTime;
}
