package com.paymentgateway.settlement.kafka;

import com.paymentgateway.common.event.LedgerEntryCreatedEvent;
import com.paymentgateway.common.event.PaymentCompletedEvent;
import com.paymentgateway.settlement.service.SettlementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.function.Consumer;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class SettlementEventConsumer {

    private final SettlementService settlementService;

    @Bean
    public Consumer<PaymentCompletedEvent> onSettlementPaymentCompleted() {
        return event -> {
            log.info("Received payment.completed event for paymentId={}", event.getPaymentId());
            try {
                settlementService.recordPaymentTransaction(event);
            } catch (Exception e) {
                log.error("Failed to process payment.completed event: {}", e.getMessage(), e);
            }
        };
    }

    @Bean
    public Consumer<LedgerEntryCreatedEvent> onSettlementLedgerEntryCreated() {
        return event -> {
            log.info("Received ledger.entry.created event: entryId={}, accountId={}",
                    event.getEntryId(), event.getAccountId());
        };
    }
}
