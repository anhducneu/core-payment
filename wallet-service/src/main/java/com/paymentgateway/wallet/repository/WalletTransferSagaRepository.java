package com.paymentgateway.wallet.repository;

import com.paymentgateway.wallet.entity.WalletTransferSaga;
import com.paymentgateway.wallet.entity.enums.SagaStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface WalletTransferSagaRepository extends JpaRepository<WalletTransferSaga, UUID> {

    List<WalletTransferSaga> findByStatus(SagaStatus status);
}
