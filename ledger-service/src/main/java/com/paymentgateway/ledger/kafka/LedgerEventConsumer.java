package com.paymentgateway.ledger.kafka;

import com.paymentgateway.common.event.*;
import com.paymentgateway.ledger.entity.LedgerEntry;
import com.paymentgateway.ledger.entity.ProcessedEvent;
import com.paymentgateway.ledger.entity.enums.AccountType;
import com.paymentgateway.ledger.entity.enums.LedgerEntryType;
import com.paymentgateway.ledger.repository.AccountRepository;
import com.paymentgateway.ledger.repository.LedgerEntryRepository;
import com.paymentgateway.ledger.repository.ProcessedEventRepository;
import com.paymentgateway.ledger.service.AccountService;
import com.paymentgateway.ledger.service.LedgerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.function.Consumer;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class LedgerEventConsumer {

    private final LedgerService ledgerService;
    private final AccountService accountService;
    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final ProcessedEventRepository processedEventRepository;

    /**
     * Handle off-us payment completion (card/bank provider).
     */
    @Bean
    @Transactional
    public Consumer<PaymentCompletedEvent> onLedgerPaymentCompleted() {
        return event -> {
            String idempotencyKey = "payment.completed:" + event.getPaymentId();
            if (isAlreadyProcessed(idempotencyKey)) {
                log.info("Skipping already processed event: {}", idempotencyKey);
                return;
            }
            log.info("Processing payment.completed for ledger: paymentId={}", event.getPaymentId());
            BigDecimal feePercent = event.getAmount().compareTo(BigDecimal.ZERO) > 0
                    ? event.getFeeAmount().divide(event.getAmount(), 10, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            ledgerService.processOffUsPayment(
                    event.getAmount(), feePercent, event.getMerchantId(), event.getPaymentId());
            markProcessed(idempotencyKey);
        };
    }

    /**
     * Handle on-us wallet-to-merchant transfer.
     */
    @Bean
    @Transactional
    public Consumer<WalletTransferEvent> onLedgerWalletTransfer() {
        return event -> {
            String idempotencyKey = "wallet.transfer:" + event.getPaymentId();
            if (isAlreadyProcessed(idempotencyKey)) {
                log.info("Skipping already processed event: {}", idempotencyKey);
                return;
            }
            log.info("Processing wallet.transfer for ledger: paymentId={}", event.getPaymentId());
            BigDecimal feePercent = event.getAmount().compareTo(BigDecimal.ZERO) > 0
                    ? event.getFeeAmount().divide(event.getAmount(), 10, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            ledgerService.processOnUsPayment(
                    event.getFromWalletId(), event.getToMerchantId(),
                    event.getAmount(), feePercent, event.getPaymentId());
            markProcessed(idempotencyKey);
        };
    }

    /**
     * Handle wallet top-up.
     */
    @Bean
    @Transactional
    public Consumer<WalletTopupEvent> onLedgerWalletTopup() {
        return event -> {
            String idempotencyKey = "wallet.topup:" + event.getEventId();
            if (isAlreadyProcessed(idempotencyKey)) {
                log.info("Skipping already processed event: {}", idempotencyKey);
                return;
            }
            log.info("Processing wallet.topup for ledger: walletId={}, amount={}", event.getWalletId(), event.getAmount());
            String walletAccountId = "wallet_" + event.getUserId();
            accountService.getOrCreate(walletAccountId, AccountType.CONSUMER_WALLET, null);

            var walletAccount = accountService.getForUpdate(walletAccountId);
            BigDecimal balanceBefore = walletAccount.getBalance();
            BigDecimal balanceAfter = balanceBefore.add(event.getAmount());
            walletAccount.setBalance(balanceAfter);
            accountRepository.save(walletAccount);

            var entry = LedgerEntry.builder()
                    .accountId(walletAccountId)
                    .entryType(LedgerEntryType.ACQUIRING_CREDIT)
                    .amount(event.getAmount())
                    .balanceBefore(balanceBefore)
                    .balanceAfter(balanceAfter)
                    .referenceId(event.getEventId())
                    .description("Wallet top-up from source: " + event.getSource())
                    .build();
            ledgerEntryRepository.save(entry);
            markProcessed(idempotencyKey);
        };
    }

    /**
     * Handle settlement completion.
     */
    @Bean
    @Transactional
    public Consumer<SettlementCompletedEvent> onLedgerSettlementCompleted() {
        return event -> {
            String idempotencyKey = "settlement.completed:" + event.getSettlementId();
            if (isAlreadyProcessed(idempotencyKey)) {
                log.info("Skipping already processed event: {}", idempotencyKey);
                return;
            }
            log.info("Processing settlement.completed for ledger: settlementId={}", event.getSettlementId());
            ledgerService.processSettlement(
                    event.getMerchantId(), event.getNetAmount(), event.getSettlementId());
            markProcessed(idempotencyKey);
        };
    }

    /**
     * Handle payment refund.
     */
    @Bean
    @Transactional
    public Consumer<PaymentRefundedEvent> onLedgerPaymentRefunded() {
        return event -> {
            String idempotencyKey = "payment.refunded:" + event.getRefundId();
            if (isAlreadyProcessed(idempotencyKey)) {
                log.info("Skipping already processed event: {}", idempotencyKey);
                return;
            }
            log.info("Processing payment.refunded for ledger: refundId={}", event.getRefundId());
            ledgerService.processRefund(
                    event.getMerchantId(), event.getWalletId(),
                    event.getAmount(), event.getRefundId());
            markProcessed(idempotencyKey);
        };
    }

    private boolean isAlreadyProcessed(String idempotencyKey) {
        return processedEventRepository.existsById(idempotencyKey);
    }

    private void markProcessed(String idempotencyKey) {
        processedEventRepository.save(ProcessedEvent.builder()
                .idempotencyKey(idempotencyKey)
                .build());
    }
}
