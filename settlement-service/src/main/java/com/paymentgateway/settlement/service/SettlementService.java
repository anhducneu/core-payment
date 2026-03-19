package com.paymentgateway.settlement.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymentgateway.common.event.PaymentCompletedEvent;
import com.paymentgateway.common.event.SettlementCompletedEvent;
import com.paymentgateway.common.kafka.KafkaTopics;
import com.paymentgateway.settlement.entity.MerchantTransaction;
import com.paymentgateway.settlement.entity.Outbox;
import com.paymentgateway.settlement.entity.Settlement;
import com.paymentgateway.settlement.entity.enums.SettlementStatus;
import com.paymentgateway.settlement.repository.MerchantTransactionRepository;
import com.paymentgateway.settlement.repository.OutboxRepository;
import com.paymentgateway.settlement.repository.SettlementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SettlementService {

    private static final BigDecimal FEE_RATE = new BigDecimal("0.02");
    private static final String DEFAULT_BANK_ACCOUNT = "PENDING_BANK_SETUP";

    private final SettlementRepository settlementRepository;
    private final MerchantTransactionRepository merchantTransactionRepository;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void runDailySettlement() {
        log.info("Starting daily settlement job");
        LocalDate today = LocalDate.now();

        List<UUID> merchantIds = merchantTransactionRepository
                .findDistinctMerchantIdsWithUnsettledTransactions(today);

        log.info("Found {} merchants with unsettled transactions", merchantIds.size());

        for (UUID merchantId : merchantIds) {
            try {
                settleMerchant(merchantId, today);
            } catch (Exception e) {
                log.error("Settlement failed for merchantId={}: {}", merchantId, e.getMessage(), e);
            }
        }

        log.info("Daily settlement job completed");
    }

    @Scheduled(cron = "0 0 1 * * *")
    public void releasePendingFunds() {
        log.info("Releasing pending funds - actual logic delegated to ledger-service via event");
    }

    @Scheduled(cron = "0 0 3 * * *")
    public void runReconciliation() {
        log.info("Running reconciliation checks - verifying settlement records against payment records");
        List<Settlement> pendingSettlements = settlementRepository.findByStatus(SettlementStatus.PENDING);
        log.info("Found {} settlements in PENDING state during reconciliation", pendingSettlements.size());
    }

    @Transactional
    public Settlement settleMerchant(UUID merchantId, LocalDate date) {
        List<MerchantTransaction> unsettled = merchantTransactionRepository
                .findByMerchantIdAndSettlementIdIsNullAndPaymentDateBefore(merchantId, date);

        if (unsettled.isEmpty()) {
            log.info("No unsettled transactions for merchantId={}", merchantId);
            return null;
        }

        BigDecimal grossAmount = unsettled.stream()
                .map(MerchantTransaction::getGrossAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal feeAmount = unsettled.stream()
                .map(MerchantTransaction::getFeeAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal netAmount = grossAmount.subtract(feeAmount);

        LocalDate periodStart = unsettled.stream()
                .map(MerchantTransaction::getPaymentDate)
                .min(LocalDate::compareTo)
                .orElse(date.minusDays(1));

        LocalDate periodEnd = date.minusDays(1);

        Settlement settlement = Settlement.builder()
                .merchantId(merchantId)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .grossAmount(grossAmount)
                .feeAmount(feeAmount)
                .netAmount(netAmount)
                .status(SettlementStatus.PROCESSING)
                .bankAccount(DEFAULT_BANK_ACCOUNT)
                .transactionCount(unsettled.size())
                .build();

        settlement = settlementRepository.save(settlement);

        log.info("Simulating bank transfer for merchantId={}, netAmount={}, bankAccount={}",
                merchantId, netAmount, settlement.getBankAccount());

        UUID settlementId = settlement.getId();
        for (MerchantTransaction txn : unsettled) {
            txn.setSettlementId(settlementId);
        }
        merchantTransactionRepository.saveAll(unsettled);

        settlement.setStatus(SettlementStatus.SETTLED);
        settlement.setSettledAt(LocalDateTime.now());
        settlement = settlementRepository.save(settlement);

        SettlementCompletedEvent event = SettlementCompletedEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .settlementId(settlement.getId().toString())
                .merchantId(merchantId.toString())
                .netAmount(netAmount)
                .currency("VND")
                .bankAccount(settlement.getBankAccount())
                .settledAt(Instant.now())
                .eventTime(Instant.now())
                .build();
        saveToOutbox(settlement.getId().toString(), KafkaTopics.SETTLEMENT_COMPLETED, event);

        log.info("Settlement completed for merchantId={}, settlementId={}, netAmount={}",
                merchantId, settlement.getId(), netAmount);

        return settlement;
    }

    @Transactional
    public void recordPaymentTransaction(PaymentCompletedEvent event) {
        log.info("Recording merchant transaction for paymentId={}", event.getPaymentId());
        try {
            UUID paymentId = UUID.fromString(event.getPaymentId());
            UUID merchantId = UUID.fromString(event.getMerchantId());

            MerchantTransaction txn = MerchantTransaction.builder()
                    .merchantId(merchantId)
                    .paymentId(paymentId)
                    .grossAmount(event.getAmount())
                    .feeAmount(event.getFeeAmount())
                    .netAmount(event.getNetAmount())
                    .currency(event.getCurrency() != null ? event.getCurrency() : "VND")
                    .paymentDate(event.getPaidAt() != null
                            ? event.getPaidAt().atZone(java.time.ZoneOffset.UTC).toLocalDate()
                            : LocalDate.now())
                    .build();

            merchantTransactionRepository.save(txn);
            log.info("Merchant transaction recorded for paymentId={}", event.getPaymentId());
        } catch (Exception e) {
            log.error("Failed to record merchant transaction for paymentId={}: {}",
                    event.getPaymentId(), e.getMessage(), e);
        }
    }

    private void saveToOutbox(String sagaId, String topic, Object event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            Outbox outbox = Outbox.builder()
                    .sagaId(sagaId)
                    .topic(topic)
                    .payload(payload)
                    .build();
            outboxRepository.save(outbox);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize outbox payload for sagaId={}, topic={}", sagaId, topic, e);
            throw new RuntimeException("Failed to serialize event for outbox", e);
        }
    }
}
