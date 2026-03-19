package com.paymentgateway.wallet.saga;

import com.paymentgateway.wallet.entity.WalletTransferSaga;
import com.paymentgateway.wallet.entity.enums.SagaStatus;
import com.paymentgateway.wallet.repository.WalletTransferSagaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class SagaMonitor {

    // Must be longer than OutboxPoller MAX_RETRIES total backoff: 2+4+8+16+32 = 62s, plus buffer
    private static final long MIN_SAGA_AGE_SECONDS = 180;

    private final WalletTransferSagaRepository sagaRepository;
    private final SagaCompensationService compensationService;

    @Scheduled(fixedDelay = 30_000)
    public void checkPendingSagas() {
        List<WalletTransferSaga> pendingSagas = sagaRepository.findByStatus(SagaStatus.WALLET_DEBITED);

        if (pendingSagas.isEmpty()) {
            return;
        }

        log.debug("SagaMonitor: checking {} pending sagas", pendingSagas.size());

        Instant ageThreshold = Instant.now().minusSeconds(MIN_SAGA_AGE_SECONDS);

        for (WalletTransferSaga saga : pendingSagas) {
            if (saga.getUpdatedAt().isAfter(ageThreshold)) {
                log.debug("Saga {} is too recent, skipping", saga.getId());
                continue;
            }
            try {
                compensationService.processSaga(saga);
            } catch (Exception e) {
                log.error("Error processing saga {}: {}", saga.getId(), e.getMessage(), e);
            }
        }
    }
}
