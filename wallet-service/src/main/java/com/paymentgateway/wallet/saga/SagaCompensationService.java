package com.paymentgateway.wallet.saga;

import com.paymentgateway.wallet.entity.WalletTransaction;
import com.paymentgateway.wallet.entity.WalletTransferSaga;
import com.paymentgateway.wallet.entity.enums.Direction;
import com.paymentgateway.wallet.entity.enums.SagaStatus;
import com.paymentgateway.wallet.entity.enums.TransactionType;
import com.paymentgateway.wallet.repository.ConsumerWalletRepository;
import com.paymentgateway.wallet.repository.OutboxRepository;
import com.paymentgateway.wallet.repository.WalletTransactionRepository;
import com.paymentgateway.wallet.repository.WalletTransferSagaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class SagaCompensationService {

    private final WalletTransferSagaRepository sagaRepository;
    private final OutboxRepository outboxRepository;
    private final ConsumerWalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;

    @Transactional
    public void processSaga(WalletTransferSaga saga) {
        outboxRepository.findBySagaId(saga.getId().toString()).ifPresentOrElse(outbox -> {
            if ("SENT".equals(outbox.getStatus())) {
                saga.setStatus(SagaStatus.COMPLETED);
                sagaRepository.save(saga);
                log.info("Saga {} COMPLETED - outbox event successfully published", saga.getId());
            } else if ("FAILED".equals(outbox.getStatus())) {
                compensate(saga, "Outbox publish failed after max retries");
            }
            // status=NEW means outbox still retrying — nothing to do yet
        }, () -> compensate(saga, "No outbox record found for saga"));
    }

    private void compensate(WalletTransferSaga saga, String reason) {
        saga.setStatus(SagaStatus.COMPENSATING);
        saga.setCompensationReason(reason);
        sagaRepository.save(saga);

        walletRepository.findByUserIdForUpdate(saga.getUserId()).ifPresentOrElse(wallet -> {
            BigDecimal balanceBefore = wallet.getBalance();
            BigDecimal balanceAfter = balanceBefore.add(saga.getAmount());

            wallet.setBalance(balanceAfter);
            wallet.setDailySpent(wallet.getDailySpent().subtract(saga.getAmount()).max(BigDecimal.ZERO));
            walletRepository.save(wallet);

            WalletTransaction compensationTxn = WalletTransaction.builder()
                    .walletId(wallet.getId())
                    .type(TransactionType.COMPENSATION)
                    .amount(saga.getAmount())
                    .direction(Direction.IN)
                    .balanceBefore(balanceBefore)
                    .balanceAfter(balanceAfter)
                    .referenceId(saga.getOrderId())
                    .description("Compensation: reversal of failed payment to merchant " + saga.getMerchantId())
                    .build();
            transactionRepository.save(compensationTxn);

            saga.setStatus(SagaStatus.COMPENSATED);
            sagaRepository.save(saga);
            log.warn("Saga {} COMPENSATED - re-credited {} to userId={}", saga.getId(), saga.getAmount(), saga.getUserId());
        }, () -> log.error("Saga {} compensation failed: wallet not found for userId={}", saga.getId(), saga.getUserId()));
    }
}
