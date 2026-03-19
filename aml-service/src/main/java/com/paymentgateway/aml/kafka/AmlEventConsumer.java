package com.paymentgateway.aml.kafka;

import com.paymentgateway.aml.dto.AmlContext;
import com.paymentgateway.aml.service.AmlService;
import com.paymentgateway.common.event.PaymentCreatedEvent;
import com.paymentgateway.common.event.WalletTopupEvent;
import com.paymentgateway.common.event.WalletTransferEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;
import java.util.function.Consumer;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class AmlEventConsumer {

    private final AmlService amlService;

    @Bean
    public Consumer<PaymentCreatedEvent> onAmlPaymentCreated() {
        return event -> {
            log.info("AML: received payment.created for paymentId={}", event.getPaymentId());
            try {
                amlService.processEvent(event);
            } catch (Exception e) {
                log.error("AML: failed to process payment.created: {}", e.getMessage(), e);
            }
        };
    }

    @Bean
    public Consumer<WalletTopupEvent> onAmlWalletTopup() {
        return event -> {
            log.info("AML: received wallet.topup for walletId={}", event.getWalletId());
            try {
                AmlContext context = AmlContext.builder()
                        .walletId(event.getWalletId() != null ? UUID.fromString(event.getWalletId()) : null)
                        .amount(event.getAmount())
                        .method("WALLET_TOPUP")
                        .currency(event.getCurrency())
                        .build();
                amlService.evaluate(context);
            } catch (Exception e) {
                log.error("AML: failed to process wallet.topup: {}", e.getMessage(), e);
            }
        };
    }

    @Bean
    public Consumer<WalletTransferEvent> onAmlWalletTransfer() {
        return event -> {
            log.info("AML: received wallet.transfer for paymentId={}", event.getPaymentId());
            try {
                AmlContext context = AmlContext.builder()
                        .merchantId(event.getToMerchantId() != null ? UUID.fromString(event.getToMerchantId()) : null)
                        .amount(event.getAmount())
                        .method("WALLET_TRANSFER")
                        .currency(event.getCurrency())
                        .build();
                amlService.evaluate(context);
            } catch (Exception e) {
                log.error("AML: failed to process wallet.transfer: {}", e.getMessage(), e);
            }
        };
    }
}
