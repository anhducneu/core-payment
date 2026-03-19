package com.paymentgateway.merchant.repository;

import com.paymentgateway.merchant.entity.MerchantBalance;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface MerchantBalanceRepository extends JpaRepository<MerchantBalance, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM MerchantBalance b WHERE b.merchantId = :merchantId")
    Optional<MerchantBalance> findByMerchantIdForUpdate(UUID merchantId);
}
