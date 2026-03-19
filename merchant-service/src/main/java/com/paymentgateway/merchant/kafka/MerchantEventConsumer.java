package com.paymentgateway.merchant.kafka;

import com.paymentgateway.common.event.MerchantKybApprovedEvent;
import com.paymentgateway.common.event.PaymentCompletedEvent;
import com.paymentgateway.common.event.PaymentRefundedEvent;
import com.paymentgateway.merchant.service.MerchantService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;
import java.util.function.Consumer;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class MerchantEventConsumer {

    private final MerchantService merchantService;

    @Bean
    public Consumer<MerchantKybApprovedEvent> onKybApproved() {
        return event -> {
            log.info("Processing KYB approved event for merchant: {}", event.getMerchantId());
            merchantService.approveKyb(UUID.fromString(event.getMerchantId()));
        };
    }

    @Bean
    public Consumer<PaymentCompletedEvent> onMerchantPaymentCompleted() {
        return event -> {
            log.info("Processing payment completed for merchant credit: paymentId={}", event.getPaymentId());
            try {
                merchantService.creditPayment(
                        UUID.fromString(event.getMerchantId()),
                        event.getAmount(),
                        event.getFeeAmount(),
                        event.getPaymentId());
            } catch (Exception e) {
                log.error("Failed to credit merchant for payment {}: {}", event.getPaymentId(), e.getMessage());
            }
        };
    }

    @Bean
    public Consumer<PaymentRefundedEvent> onMerchantPaymentRefunded() {
        return event -> {
            log.info("Processing payment refunded for merchant deduction: paymentId={}", event.getPaymentId());
            try {
                merchantService.deductRefund(
                        UUID.fromString(event.getMerchantId()),
                        event.getAmount(),
                        event.getPaymentId());
            } catch (Exception e) {
                log.error("Failed to deduct refund for merchant for payment {}: {}", event.getPaymentId(), e.getMessage());
            }
        };
    }
}
