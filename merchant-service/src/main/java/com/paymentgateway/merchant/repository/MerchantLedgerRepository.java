package com.paymentgateway.merchant.repository;

import com.paymentgateway.merchant.entity.MerchantLedger;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface MerchantLedgerRepository extends JpaRepository<MerchantLedger, UUID> {
    Page<MerchantLedger> findByMerchantIdOrderByCreatedAtDesc(UUID merchantId, Pageable pageable);
}
