package com.paymentgateway.settlement.repository;

import com.paymentgateway.settlement.entity.Settlement;
import com.paymentgateway.settlement.entity.enums.SettlementStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SettlementRepository extends JpaRepository<Settlement, UUID> {

    List<Settlement> findByMerchantIdAndStatus(UUID merchantId, SettlementStatus status);

    List<Settlement> findByStatus(SettlementStatus status);
}
