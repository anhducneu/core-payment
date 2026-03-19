package com.paymentgateway.aml.service;

import com.paymentgateway.aml.dto.AmlContext;
import com.paymentgateway.aml.dto.AmlEvaluationResult;
import com.paymentgateway.aml.entity.AmlAlert;
import com.paymentgateway.aml.entity.enums.AmlAlertStatus;
import com.paymentgateway.aml.entity.enums.AmlSeverity;
import com.paymentgateway.aml.repository.AmlAlertRepository;
import com.paymentgateway.aml.rules.AmlRule;
import com.paymentgateway.common.event.AmlAlertCreatedEvent;
import com.paymentgateway.common.event.PaymentCreatedEvent;
import com.paymentgateway.common.exception.ResourceNotFoundException;
import com.paymentgateway.common.kafka.KafkaTopics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AmlService {

    private final List<AmlRule> amlRules;
    private final AmlAlertRepository amlAlertRepository;
    private final StreamBridge streamBridge;

    @Transactional
    public AmlEvaluationResult evaluate(AmlContext context) {
        log.info("Evaluating AML rules for context: merchantId={}, walletId={}, amount={}",
                context.getMerchantId(), context.getWalletId(), context.getAmount());

        boolean hasCritical = false;
        String lastAlertId = null;
        String lastSeverity = null;

        for (AmlRule rule : amlRules) {
            try {
                if (rule.evaluate(context)) {
                    AmlAlert alert = AmlAlert.builder()
                            .paymentId(context.getPaymentId())
                            .merchantId(context.getMerchantId())
                            .walletId(context.getWalletId())
                            .ruleCode(rule.ruleCode())
                            .severity(rule.severity())
                            .status(AmlAlertStatus.OPEN)
                            .description(rule.buildDescription(context))
                            .build();

                    alert = amlAlertRepository.save(alert);
                    lastAlertId = alert.getId().toString();
                    lastSeverity = rule.severity().name();

                    if (rule.severity() == AmlSeverity.CRITICAL) {
                        hasCritical = true;
                    }

                    // Publish AML alert event
                    AmlAlertCreatedEvent event = AmlAlertCreatedEvent.builder()
                            .eventId(UUID.randomUUID().toString())
                            .alertId(alert.getId().toString())
                            .ruleCode(rule.ruleCode())
                            .severity(rule.severity().name())
                            .merchantId(context.getMerchantId() != null ? context.getMerchantId().toString() : null)
                            .walletId(context.getWalletId() != null ? context.getWalletId().toString() : null)
                            .paymentId(context.getPaymentId() != null ? context.getPaymentId().toString() : null)
                            .description(alert.getDescription())
                            .eventTime(Instant.now())
                            .build();

                    streamBridge.send(KafkaTopics.AML_ALERT_CREATED,
                            MessageBuilder.withPayload(event)
                                    .setHeader(KafkaHeaders.KEY, alert.getId().toString())
                                    .build());

                    log.warn("AML alert created: ruleCode={}, severity={}, alertId={}",
                            rule.ruleCode(), rule.severity(), alert.getId());
                }
            } catch (Exception e) {
                log.error("Error evaluating AML rule {}: {}", rule.ruleCode(), e.getMessage(), e);
            }
        }

        return AmlEvaluationResult.builder()
                .passed(!hasCritical)
                .alertId(lastAlertId)
                .severity(lastSeverity)
                .build();
    }

    @Async
    public void processEvent(PaymentCreatedEvent event) {
        log.info("Processing payment.created event asynchronously for paymentId={}", event.getPaymentId());
        try {
            AmlContext context = AmlContext.builder()
                    .paymentId(event.getPaymentId() != null ? UUID.fromString(event.getPaymentId()) : null)
                    .merchantId(event.getMerchantId() != null ? UUID.fromString(event.getMerchantId()) : null)
                    .amount(event.getAmount())
                    .method(event.getMethod())
                    .currency(event.getCurrency())
                    .build();
            evaluate(context);
        } catch (Exception e) {
            log.error("Failed to process AML event for paymentId={}: {}", event.getPaymentId(), e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public Page<AmlAlert> getOpenAlerts(Pageable pageable) {
        return amlAlertRepository.findByStatus(AmlAlertStatus.OPEN, pageable);
    }

    @Transactional
    public AmlAlert resolveAlert(UUID alertId, UUID resolvedBy) {
        AmlAlert alert = amlAlertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("AML Alert not found: " + alertId));

        alert.setStatus(AmlAlertStatus.CLEARED);
        alert.setResolvedBy(resolvedBy);
        alert.setResolvedAt(LocalDateTime.now());

        return amlAlertRepository.save(alert);
    }
}
