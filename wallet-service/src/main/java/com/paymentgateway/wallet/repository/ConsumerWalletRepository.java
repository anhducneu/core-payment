package com.paymentgateway.wallet.repository;

import com.paymentgateway.wallet.entity.ConsumerWallet;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ConsumerWalletRepository extends JpaRepository<ConsumerWallet, UUID> {

    Optional<ConsumerWallet> findByUserId(UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM ConsumerWallet w WHERE w.userId = :userId")
    Optional<ConsumerWallet> findByUserIdForUpdate(@Param("userId") UUID userId);
}
