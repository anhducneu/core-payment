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
public class LedgerEntryCreatedEvent {
    private String eventId;
    private String entryId;
    private String accountId;
    private String entryType;
    private BigDecimal amount;
    private String referenceId;
    private Instant eventTime;
}
