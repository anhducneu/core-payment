package com.paymentgateway.merchant.repository;

import com.paymentgateway.merchant.entity.ApiKey;
import com.paymentgateway.merchant.entity.enums.ApiKeyStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ApiKeyRepository extends JpaRepository<ApiKey, UUID> {
    List<ApiKey> findByMerchantIdAndStatus(UUID merchantId, ApiKeyStatus status);
    List<ApiKey> findByMerchantId(UUID merchantId);

    @Query("SELECT k FROM ApiKey k WHERE k.keyPrefix = :prefix AND k.status = 'ACTIVE'")
    List<ApiKey> findActiveByPrefix(String prefix);
}
