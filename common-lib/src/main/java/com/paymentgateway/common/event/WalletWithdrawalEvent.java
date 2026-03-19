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
public class WalletWithdrawalEvent {
    private String eventId;
    private String walletId;
    private String userId;
    private BigDecimal amount;
    private String currency;
    private String bankAccount;
    private Instant eventTime;
}
