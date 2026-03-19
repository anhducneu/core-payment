package com.paymentgateway.notification.kafka;

import com.paymentgateway.common.event.*;
import com.paymentgateway.notification.service.WebhookDeliveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;
import java.util.function.Consumer;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class NotificationEventConsumer {

    private static final String WEBHOOK_URL_PLACEHOLDER = "https://merchant-callback.example.com/webhooks";
    private static final String WEBHOOK_SECRET_PLACEHOLDER = "webhook-secret-placeholder";

    private final WebhookDeliveryService webhookDeliveryService;

    @Bean
    public Consumer<PaymentCompletedEvent> onNotifPaymentCompleted() {
        return event -> {
            log.info("Notification: payment.completed for paymentId={}", event.getPaymentId());
            try {
                webhookDeliveryService.createWebhookEvent(
                        UUID.fromString(event.getMerchantId()),
                        WEBHOOK_URL_PLACEHOLDER,
                        WEBHOOK_SECRET_PLACEHOLDER,
                        "payment.completed",
                        event.getPaymentId(),
                        event);
            } catch (Exception e) {
                log.error("Failed to handle payment.completed notification: {}", e.getMessage(), e);
            }
        };
    }

    @Bean
    public Consumer<PaymentFailedEvent> onNotifPaymentFailed() {
        return event -> {
            log.info("Notification: payment.failed for paymentId={}", event.getPaymentId());
            try {
                webhookDeliveryService.createWebhookEvent(
                        UUID.fromString(event.getMerchantId()),
                        WEBHOOK_URL_PLACEHOLDER,
                        WEBHOOK_SECRET_PLACEHOLDER,
                        "payment.failed",
                        event.getPaymentId(),
                        event);
            } catch (Exception e) {
                log.error("Failed to handle payment.failed notification: {}", e.getMessage(), e);
            }
        };
    }

    @Bean
    public Consumer<PaymentRefundedEvent> onNotifPaymentRefunded() {
        return event -> {
            log.info("Notification: payment.refunded for paymentId={}", event.getPaymentId());
            try {
                webhookDeliveryService.createWebhookEvent(
                        UUID.fromString(event.getMerchantId()),
                        WEBHOOK_URL_PLACEHOLDER,
                        WEBHOOK_SECRET_PLACEHOLDER,
                        "payment.refunded",
                        event.getPaymentId(),
                        event);
            } catch (Exception e) {
                log.error("Failed to handle payment.refunded notification: {}", e.getMessage(), e);
            }
        };
    }

    @Bean
    public Consumer<MerchantRegisteredEvent> onNotifMerchantRegistered() {
        return event -> {
            log.info("Notification: merchant.registered for merchantId={}", event.getMerchantId());
            try {
                log.info("Sending welcome notification to merchant: {}", event.getMerchantId());
            } catch (Exception e) {
                log.error("Failed to handle merchant.registered notification: {}", e.getMessage(), e);
            }
        };
    }

    @Bean
    public Consumer<MerchantKybApprovedEvent> onNotifMerchantKybApproved() {
        return event -> {
            log.info("Notification: merchant.kyb.approved for merchantId={}", event.getMerchantId());
            try {
                log.info("Sending KYB approval notification to merchant: {}", event.getMerchantId());
            } catch (Exception e) {
                log.error("Failed to handle merchant.kyb.approved notification: {}", e.getMessage(), e);
            }
        };
    }

    @Bean
    public Consumer<AmlAlertCreatedEvent> onNotifAmlAlertCreated() {
        return event -> {
            log.info("Notification: aml.alert.created for alertId={}, severity={}",
                    event.getAlertId(), event.getSeverity());
            try {
                log.warn("AML Alert notification: alertId={}, ruleCode={}, severity={}",
                        event.getAlertId(), event.getRuleCode(), event.getSeverity());
            } catch (Exception e) {
                log.error("Failed to handle aml.alert.created notification: {}", e.getMessage(), e);
            }
        };
    }

    @Bean
    public Consumer<SettlementCompletedEvent> onNotifSettlementCompleted() {
        return event -> {
            log.info("Notification: settlement.completed for settlementId={}", event.getSettlementId());
            try {
                webhookDeliveryService.createWebhookEvent(
                        UUID.fromString(event.getMerchantId()),
                        WEBHOOK_URL_PLACEHOLDER,
                        WEBHOOK_SECRET_PLACEHOLDER,
                        "settlement.completed",
                        null,
                        event);
            } catch (Exception e) {
                log.error("Failed to handle settlement.completed notification: {}", e.getMessage(), e);
            }
        };
    }
}
