package com.paymentgateway.ledger.service;

import com.paymentgateway.common.exception.InsufficientFundsException;
import com.paymentgateway.common.exception.LedgerImbalanceException;
import com.paymentgateway.ledger.entity.Account;
import com.paymentgateway.ledger.entity.LedgerEntry;
import com.paymentgateway.ledger.entity.enums.AccountType;
import com.paymentgateway.ledger.entity.enums.LedgerEntryType;
import com.paymentgateway.ledger.repository.AccountRepository;
import com.paymentgateway.ledger.repository.LedgerEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerService {

    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final AccountService accountService;

    /**
     * Process an on-us payment (wallet-to-merchant within the platform).
     * DEBIT wallet, CREDIT merchant pending (net), CREDIT system_fee (fee).
     */
    @Transactional
    public void processOnUsPayment(String fromWalletId, String toMerchantId,
                                   BigDecimal amount, BigDecimal feePercent, String paymentId) {
        log.info("Processing on-us payment: paymentId={}, from={}, to={}, amount={}",
                paymentId, fromWalletId, toMerchantId, amount);

        BigDecimal fee = amount.multiply(feePercent);
        BigDecimal net = amount.subtract(fee);

        // Ensure accounts exist
        accountService.getOrCreate("wallet_" + fromWalletId, AccountType.CONSUMER_WALLET, null);
        accountService.getOrCreate("merchant_" + toMerchantId + "_pending", AccountType.MERCHANT_PENDING, null);
        accountService.getOrCreate("system_fee", AccountType.SYSTEM_FEE, null);

        // DEBIT wallet by full amount
        Account walletAccount = accountService.getForUpdate("wallet_" + fromWalletId);
        if (walletAccount.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(
                    "Insufficient wallet balance for paymentId=" + paymentId +
                    ". Required: " + amount + ", Available: " + walletAccount.getBalance());
        }
        BigDecimal walletBefore = walletAccount.getBalance();
        BigDecimal walletAfter = walletBefore.subtract(amount);
        walletAccount.setBalance(walletAfter);
        accountRepository.save(walletAccount);
        createEntry("wallet_" + fromWalletId, LedgerEntryType.WALLET_DEBIT,
                amount.negate(), walletBefore, walletAfter, paymentId,
                "Debit wallet for payment " + paymentId);

        // CREDIT merchant pending by net amount
        Account merchantPendingAccount = accountService.getForUpdate("merchant_" + toMerchantId + "_pending");
        BigDecimal merchantPendingBefore = merchantPendingAccount.getBalance();
        BigDecimal merchantPendingAfter = merchantPendingBefore.add(net);
        merchantPendingAccount.setBalance(merchantPendingAfter);
        accountRepository.save(merchantPendingAccount);
        createEntry("merchant_" + toMerchantId + "_pending", LedgerEntryType.MERCHANT_CREDIT,
                net, merchantPendingBefore, merchantPendingAfter, paymentId,
                "Credit merchant pending for payment " + paymentId);

        // CREDIT system_fee by fee
        Account feeAccount = accountService.getForUpdate("system_fee");
        BigDecimal feeBefore = feeAccount.getBalance();
        BigDecimal feeAfter = feeBefore.add(fee);
        feeAccount.setBalance(feeAfter);
        accountRepository.save(feeAccount);
        createEntry("system_fee", LedgerEntryType.FEE_CREDIT,
                fee, feeBefore, feeAfter, paymentId,
                "Fee credit for payment " + paymentId);

        validateDoubleEntry(paymentId);
    }

    /**
     * Process an off-us payment (external card/bank via acquiring provider).
     * CREDIT system_acquiring (incoming from provider), DEBIT system_acquiring,
     * CREDIT merchant pending (net), CREDIT system_fee (fee).
     */
    @Transactional
    public void processOffUsPayment(BigDecimal amount, BigDecimal feePercent,
                                    String merchantId, String paymentId) {
        log.info("Processing off-us payment: paymentId={}, merchantId={}, amount={}",
                paymentId, merchantId, amount);

        BigDecimal fee = amount.multiply(feePercent);
        BigDecimal net = amount.subtract(fee);

        // Ensure accounts exist
        accountService.getOrCreate("system_acquiring", AccountType.SYSTEM_ACQUIRING, null);
        accountService.getOrCreate("merchant_" + merchantId + "_pending", AccountType.MERCHANT_PENDING, null);
        accountService.getOrCreate("system_fee", AccountType.SYSTEM_FEE, null);

        // CREDIT system_acquiring (incoming from provider)
        Account acquiringAccount = accountService.getForUpdate("system_acquiring");
        BigDecimal acquiringBefore = acquiringAccount.getBalance();
        BigDecimal acquiringAfterCredit = acquiringBefore.add(amount);
        acquiringAccount.setBalance(acquiringAfterCredit);
        accountRepository.save(acquiringAccount);
        createEntry("system_acquiring", LedgerEntryType.ACQUIRING_CREDIT,
                amount, acquiringBefore, acquiringAfterCredit, paymentId,
                "Acquiring credit for payment " + paymentId);

        // DEBIT system_acquiring (disbursed to merchant and fee)
        acquiringAccount = accountService.getForUpdate("system_acquiring");
        BigDecimal acquiringBeforeDebit = acquiringAccount.getBalance();
        BigDecimal acquiringAfterDebit = acquiringBeforeDebit.subtract(amount);
        acquiringAccount.setBalance(acquiringAfterDebit);
        accountRepository.save(acquiringAccount);
        createEntry("system_acquiring", LedgerEntryType.ACQUIRING_DEBIT,
                amount.negate(), acquiringBeforeDebit, acquiringAfterDebit, paymentId,
                "Acquiring debit for payment " + paymentId);

        // CREDIT merchant pending by net amount
        Account merchantPendingAccount = accountService.getForUpdate("merchant_" + merchantId + "_pending");
        BigDecimal merchantPendingBefore = merchantPendingAccount.getBalance();
        BigDecimal merchantPendingAfter = merchantPendingBefore.add(net);
        merchantPendingAccount.setBalance(merchantPendingAfter);
        accountRepository.save(merchantPendingAccount);
        createEntry("merchant_" + merchantId + "_pending", LedgerEntryType.MERCHANT_CREDIT,
                net, merchantPendingBefore, merchantPendingAfter, paymentId,
                "Merchant pending credit for payment " + paymentId);

        // CREDIT system_fee by fee
        Account feeAccount = accountService.getForUpdate("system_fee");
        BigDecimal feeBefore = feeAccount.getBalance();
        BigDecimal feeAfter = feeBefore.add(fee);
        feeAccount.setBalance(feeAfter);
        accountRepository.save(feeAccount);
        createEntry("system_fee", LedgerEntryType.FEE_CREDIT,
                fee, feeBefore, feeAfter, paymentId,
                "Fee credit for payment " + paymentId);

        validateDoubleEntry(paymentId);
    }

    /**
     * Release pending funds: move from merchant pending to merchant available.
     */
    @Transactional
    public void releasePendingFunds(String merchantId, String paymentId) {
        log.info("Releasing pending funds: merchantId={}, paymentId={}", merchantId, paymentId);

        accountService.getOrCreate("merchant_" + merchantId + "_available", AccountType.MERCHANT_AVAILABLE, null);

        Account pendingAccount = accountService.getForUpdate("merchant_" + merchantId + "_pending");
        BigDecimal pendingBalance = pendingAccount.getBalance();

        if (pendingBalance.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("No pending balance to release for merchantId={}, paymentId={}", merchantId, paymentId);
            return;
        }

        // DEBIT merchant pending
        BigDecimal pendingBefore = pendingBalance;
        BigDecimal pendingAfter = BigDecimal.ZERO;
        pendingAccount.setBalance(pendingAfter);
        accountRepository.save(pendingAccount);
        createEntry("merchant_" + merchantId + "_pending", LedgerEntryType.PENDING_RELEASE,
                pendingBalance.negate(), pendingBefore, pendingAfter, paymentId,
                "Release pending funds for payment " + paymentId);

        // CREDIT merchant available
        Account availableAccount = accountService.getForUpdate("merchant_" + merchantId + "_available");
        BigDecimal availableBefore = availableAccount.getBalance();
        BigDecimal availableAfter = availableBefore.add(pendingBalance);
        availableAccount.setBalance(availableAfter);
        accountRepository.save(availableAccount);
        createEntry("merchant_" + merchantId + "_available", LedgerEntryType.MERCHANT_CREDIT,
                pendingBalance, availableBefore, availableAfter, paymentId,
                "Credit available from pending release for payment " + paymentId);

        validateDoubleEntry(paymentId);
    }

    /**
     * Process settlement: move funds from merchant available to system settlement float.
     */
    @Transactional
    public void processSettlement(String merchantId, BigDecimal amount, String settlementId) {
        log.info("Processing settlement: merchantId={}, settlementId={}, amount={}",
                merchantId, settlementId, amount);

        accountService.getOrCreate("system_settlement_float", AccountType.SYSTEM_SETTLEMENT_FLOAT, null);

        // DEBIT merchant available
        Account availableAccount = accountService.getForUpdate("merchant_" + merchantId + "_available");
        if (availableAccount.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(
                    "Insufficient merchant available balance for settlement=" + settlementId +
                    ". Required: " + amount + ", Available: " + availableAccount.getBalance());
        }
        BigDecimal availableBefore = availableAccount.getBalance();
        BigDecimal availableAfter = availableBefore.subtract(amount);
        availableAccount.setBalance(availableAfter);
        accountRepository.save(availableAccount);
        createEntry("merchant_" + merchantId + "_available", LedgerEntryType.SETTLEMENT_DEBIT,
                amount.negate(), availableBefore, availableAfter, settlementId,
                "Settlement debit for settlementId " + settlementId);

        // CREDIT system_settlement_float (represents bank transfer)
        Account settlementFloatAccount = accountService.getForUpdate("system_settlement_float");
        BigDecimal floatBefore = settlementFloatAccount.getBalance();
        BigDecimal floatAfter = floatBefore.add(amount);
        settlementFloatAccount.setBalance(floatAfter);
        accountRepository.save(settlementFloatAccount);
        createEntry("system_settlement_float", LedgerEntryType.MERCHANT_CREDIT,
                amount, floatBefore, floatAfter, settlementId,
                "Settlement float credit for settlementId " + settlementId);

        validateDoubleEntry(settlementId);
    }

    /**
     * Process refund: DEBIT merchant available, CREDIT wallet (on-us) or system_acquiring (off-us).
     */
    @Transactional
    public void processRefund(String merchantId, String walletId, BigDecimal amount, String refundId) {
        log.info("Processing refund: merchantId={}, walletId={}, refundId={}, amount={}",
                merchantId, walletId, refundId, amount);

        // DEBIT merchant available
        Account availableAccount = accountService.getForUpdate("merchant_" + merchantId + "_available");
        if (availableAccount.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(
                    "Insufficient merchant available balance for refund=" + refundId +
                    ". Required: " + amount + ", Available: " + availableAccount.getBalance());
        }
        BigDecimal availableBefore = availableAccount.getBalance();
        BigDecimal availableAfter = availableBefore.subtract(amount);
        availableAccount.setBalance(availableAfter);
        accountRepository.save(availableAccount);
        createEntry("merchant_" + merchantId + "_available", LedgerEntryType.REFUND_DEBIT,
                amount.negate(), availableBefore, availableAfter, refundId,
                "Refund debit from merchant for refundId " + refundId);

        if (walletId != null) {
            // On-us: credit consumer wallet
            accountService.getOrCreate("wallet_" + walletId, AccountType.CONSUMER_WALLET, null);
            Account walletAccount = accountService.getForUpdate("wallet_" + walletId);
            BigDecimal walletBefore = walletAccount.getBalance();
            BigDecimal walletAfter = walletBefore.add(amount);
            walletAccount.setBalance(walletAfter);
            accountRepository.save(walletAccount);
            createEntry("wallet_" + walletId, LedgerEntryType.WALLET_REFUND_CREDIT,
                    amount, walletBefore, walletAfter, refundId,
                    "On-us refund credit to wallet for refundId " + refundId);
        } else {
            // Off-us: credit system_acquiring (provider handles the actual refund)
            accountService.getOrCreate("system_acquiring", AccountType.SYSTEM_ACQUIRING, null);
            Account acquiringAccount = accountService.getForUpdate("system_acquiring");
            BigDecimal acquiringBefore = acquiringAccount.getBalance();
            BigDecimal acquiringAfter = acquiringBefore.add(amount);
            acquiringAccount.setBalance(acquiringAfter);
            accountRepository.save(acquiringAccount);
            createEntry("system_acquiring", LedgerEntryType.ACQUIRING_CREDIT,
                    amount, acquiringBefore, acquiringAfter, refundId,
                    "Off-us refund credit to acquiring for refundId " + refundId);
        }

        validateDoubleEntry(refundId);
    }

    /**
     * Validate double-entry bookkeeping: sum of all amounts for a referenceId must equal zero.
     * Debits are stored as negative, credits as positive.
     */
    public void validateDoubleEntry(String referenceId) {
        BigDecimal sum = ledgerEntryRepository.sumAmountByReferenceId(referenceId);
        if (sum == null || sum.compareTo(BigDecimal.ZERO) != 0) {
            log.error("CRITICAL: Double-entry validation failed for referenceId={}. Sum={}", referenceId, sum);
            throw new LedgerImbalanceException(referenceId);
        }
        log.debug("Double-entry validation passed for referenceId={}", referenceId);
    }

    /**
     * Helper to create and persist a ledger entry.
     */
    private LedgerEntry createEntry(String accountId, LedgerEntryType type, BigDecimal amount,
                                    BigDecimal balanceBefore, BigDecimal balanceAfter,
                                    String refId, String description) {
        LedgerEntry entry = LedgerEntry.builder()
                .accountId(accountId)
                .entryType(type)
                .amount(amount)
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .referenceId(refId)
                .description(description)
                .build();
        return ledgerEntryRepository.save(entry);
    }
}
