package com.paymentgateway.wallet.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymentgateway.common.event.WalletTopupEvent;
import com.paymentgateway.common.event.WalletTransferEvent;
import com.paymentgateway.common.event.WalletWithdrawalEvent;
import com.paymentgateway.common.exception.BusinessException;
import com.paymentgateway.common.exception.InsufficientFundsException;
import com.paymentgateway.common.exception.ResourceNotFoundException;
import com.paymentgateway.common.kafka.KafkaTopics;
import com.paymentgateway.wallet.client.AmlClient;
import com.paymentgateway.wallet.dto.WalletBalanceResponse;
import com.paymentgateway.wallet.dto.WalletTransactionResponse;
import com.paymentgateway.wallet.entity.ConsumerWallet;
import com.paymentgateway.wallet.entity.Outbox;
import com.paymentgateway.wallet.entity.WalletTransaction;
import com.paymentgateway.wallet.entity.WalletTransferSaga;
import com.paymentgateway.wallet.entity.enums.Direction;
import com.paymentgateway.wallet.entity.enums.SagaStatus;
import com.paymentgateway.wallet.entity.enums.TransactionType;
import com.paymentgateway.wallet.entity.enums.WalletStatus;
import com.paymentgateway.wallet.repository.ConsumerWalletRepository;
import com.paymentgateway.wallet.repository.OutboxRepository;
import com.paymentgateway.wallet.repository.WalletTransactionRepository;
import com.paymentgateway.wallet.repository.WalletTransferSagaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class WalletService {

    private static final BigDecimal DEFAULT_FEE_RATE = new BigDecimal("0.02");

    private final ConsumerWalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final OutboxRepository outboxRepository;
    private final WalletTransferSagaRepository sagaRepository;
    private final AmlClient amlClient;
    private final ObjectMapper objectMapper;

    @Transactional
    public WalletTransaction topUp(UUID userId, BigDecimal amount, String source) {
        ConsumerWallet wallet = walletRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for user: " + userId));

        BigDecimal balanceBefore = wallet.getBalance();
        BigDecimal balanceAfter = balanceBefore.add(amount);

        wallet.setBalance(balanceAfter);
        walletRepository.save(wallet);

        WalletTransaction txn = WalletTransaction.builder()
                .walletId(wallet.getId())
                .type(TransactionType.TOPUP)
                .amount(amount)
                .direction(Direction.IN)
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .referenceId(source)
                .description("Top-up from " + source)
                .build();
        transactionRepository.save(txn);

        String eventId = UUID.randomUUID().toString();
        WalletTopupEvent event = WalletTopupEvent.builder()
                .eventId(eventId)
                .walletId(wallet.getId().toString())
                .userId(userId.toString())
                .amount(amount)
                .currency(wallet.getCurrency())
                .eventTime(Instant.now())
                .build();
        saveToOutbox(eventId, KafkaTopics.WALLET_TOPUP, event);

        log.info("Top-up successful for userId={}, amount={}", userId, amount);
        return txn;
    }

    @Transactional
    public WalletTransaction pay(UUID userId, UUID merchantId, BigDecimal amount, String orderId) {
        WalletTransferSaga saga = WalletTransferSaga.builder()
                .userId(userId)
                .merchantId(merchantId)
                .orderId(orderId)
                .amount(amount)
                .status(SagaStatus.STARTED)
                .build();
        saga = sagaRepository.save(saga);

        ConsumerWallet wallet = walletRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for user: " + userId));

        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new BusinessException("Wallet is not active");
        }

        BigDecimal newDailySpent = wallet.getDailySpent().add(amount);
        if (newDailySpent.compareTo(wallet.getDailyLimit()) > 0) {
            throw new BusinessException("Daily transaction limit exceeded");
        }

        // AML sync check
        try {
            AmlClient.AmlContext amlContext = AmlClient.AmlContext.builder()
                    .walletId(wallet.getId())
                    .merchantId(merchantId)
                    .amount(amount)
                    .method("WALLET")
                    .currency(wallet.getCurrency())
                    .build();
            AmlClient.AmlEvaluationResult result = amlClient.evaluate(amlContext);
            if (!result.isPassed()) {
                throw new BusinessException("Transaction blocked by AML check. Alert: " + result.getAlertId());
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("AML check failed (proceeding): {}", e.getMessage());
        }

        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient wallet balance");
        }

        BigDecimal fee = amount.multiply(DEFAULT_FEE_RATE);
        BigDecimal netAmount = amount.subtract(fee);

        BigDecimal balanceBefore = wallet.getBalance();
        BigDecimal balanceAfter = balanceBefore.subtract(amount);

        wallet.setBalance(balanceAfter);
        wallet.setDailySpent(newDailySpent);
        walletRepository.save(wallet);

        WalletTransaction txn = WalletTransaction.builder()
                .walletId(wallet.getId())
                .type(TransactionType.PAYMENT)
                .amount(amount)
                .direction(Direction.OUT)
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .referenceId(orderId)
                .description("Payment to merchant: " + merchantId)
                .build();
        transactionRepository.save(txn);

        WalletTransferEvent event = WalletTransferEvent.builder()
                .eventId(saga.getId().toString())
                .fromWalletId(wallet.getId().toString())
                .toMerchantId(merchantId.toString())
                .amount(amount)
                .feeAmount(fee)
                .netAmount(netAmount)
                .currency(wallet.getCurrency())
                .paymentId(orderId)
                .eventTime(Instant.now())
                .build();
        saveToOutbox(saga.getId().toString(), KafkaTopics.WALLET_TRANSFER, event);

        saga.setWalletId(wallet.getId());
        saga.setFeeAmount(fee);
        saga.setNetAmount(netAmount);
        saga.setStatus(SagaStatus.WALLET_DEBITED);
        sagaRepository.save(saga);

        log.info("Payment debited for userId={}, merchantId={}, amount={}, sagaId={}",
                userId, merchantId, amount, saga.getId());
        return txn;
    }

    @Transactional
    public WalletTransaction transfer(UUID fromUserId, UUID toUserId, BigDecimal amount) {
        ConsumerWallet fromWallet = walletRepository.findByUserIdForUpdate(fromUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for user: " + fromUserId));

        if (fromWallet.getStatus() != WalletStatus.ACTIVE) {
            throw new BusinessException("Sender wallet is not active");
        }

        BigDecimal newDailySpent = fromWallet.getDailySpent().add(amount);
        if (newDailySpent.compareTo(fromWallet.getDailyLimit()) > 0) {
            throw new BusinessException("Daily transaction limit exceeded");
        }

        if (fromWallet.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient wallet balance");
        }

        ConsumerWallet toWallet = walletRepository.findByUserId(toUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Recipient wallet not found for user: " + toUserId));

        BigDecimal fromBalanceBefore = fromWallet.getBalance();
        BigDecimal fromBalanceAfter = fromBalanceBefore.subtract(amount);
        fromWallet.setBalance(fromBalanceAfter);
        fromWallet.setDailySpent(newDailySpent);
        walletRepository.save(fromWallet);

        BigDecimal toBalanceBefore = toWallet.getBalance();
        BigDecimal toBalanceAfter = toBalanceBefore.add(amount);
        toWallet.setBalance(toBalanceAfter);
        walletRepository.save(toWallet);

        WalletTransaction debitTxn = WalletTransaction.builder()
                .walletId(fromWallet.getId())
                .type(TransactionType.TRANSFER)
                .amount(amount)
                .direction(Direction.OUT)
                .balanceBefore(fromBalanceBefore)
                .balanceAfter(fromBalanceAfter)
                .referenceId(toUserId.toString())
                .description("Transfer to user: " + toUserId)
                .build();
        transactionRepository.save(debitTxn);

        WalletTransaction creditTxn = WalletTransaction.builder()
                .walletId(toWallet.getId())
                .type(TransactionType.TRANSFER)
                .amount(amount)
                .direction(Direction.IN)
                .balanceBefore(toBalanceBefore)
                .balanceAfter(toBalanceAfter)
                .referenceId(fromUserId.toString())
                .description("Transfer from user: " + fromUserId)
                .build();
        transactionRepository.save(creditTxn);

        log.info("Transfer successful from userId={} to userId={}, amount={}", fromUserId, toUserId, amount);
        return debitTxn;
    }

    @Transactional
    public WalletTransaction withdraw(UUID userId, BigDecimal amount, String bankAccount) {
        ConsumerWallet wallet = walletRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for user: " + userId));

        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new BusinessException("Wallet is not active");
        }

        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient wallet balance");
        }

        BigDecimal balanceBefore = wallet.getBalance();
        BigDecimal balanceAfter = balanceBefore.subtract(amount);

        wallet.setBalance(balanceAfter);
        walletRepository.save(wallet);

        WalletTransaction txn = WalletTransaction.builder()
                .walletId(wallet.getId())
                .type(TransactionType.WITHDRAWAL)
                .amount(amount)
                .direction(Direction.OUT)
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .referenceId(bankAccount)
                .description("Withdrawal to bank account: " + bankAccount)
                .build();
        transactionRepository.save(txn);

        String eventId = UUID.randomUUID().toString();
        WalletWithdrawalEvent event = WalletWithdrawalEvent.builder()
                .eventId(eventId)
                .walletId(wallet.getId().toString())
                .userId(userId.toString())
                .amount(amount)
                .currency(wallet.getCurrency())
                .bankAccount(bankAccount)
                .eventTime(Instant.now())
                .build();
        saveToOutbox(eventId, KafkaTopics.WALLET_WITHDRAWAL, event);

        log.info("Withdrawal successful for userId={}, amount={}", userId, amount);
        return txn;
    }

    @Transactional(readOnly = true)
    public WalletBalanceResponse getBalance(UUID userId) {
        ConsumerWallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for user: " + userId));
        return WalletBalanceResponse.builder()
                .balance(wallet.getBalance())
                .currency(wallet.getCurrency())
                .dailyLimit(wallet.getDailyLimit())
                .dailySpent(wallet.getDailySpent())
                .build();
    }

    @Transactional(readOnly = true)
    public List<WalletTransactionResponse> getTransactions(UUID userId) {
        ConsumerWallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for user: " + userId));
        return transactionRepository.findByWalletIdOrderByCreatedAtDesc(wallet.getId())
                .stream()
                .map(t -> WalletTransactionResponse.builder()
                        .id(t.getId())
                        .type(t.getType().name())
                        .amount(t.getAmount())
                        .direction(t.getDirection().name())
                        .balanceBefore(t.getBalanceBefore())
                        .balanceAfter(t.getBalanceAfter())
                        .referenceId(t.getReferenceId())
                        .createdAt(t.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    public void resetDailyLimits() {
        log.info("Resetting daily limits for all wallets");
        List<ConsumerWallet> wallets = walletRepository.findAll();
        LocalDateTime now = LocalDateTime.now();
        for (ConsumerWallet wallet : wallets) {
            wallet.setDailySpent(BigDecimal.ZERO);
            wallet.setLimitResetAt(now);
        }
        walletRepository.saveAll(wallets);
        log.info("Daily limits reset for {} wallets", wallets.size());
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
