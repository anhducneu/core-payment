package com.paymentgateway.settlement.repository;

import com.paymentgateway.settlement.entity.MerchantTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface MerchantTransactionRepository extends JpaRepository<MerchantTransaction, UUID> {

    List<MerchantTransaction> findByMerchantIdAndSettlementIdIsNullAndPaymentDateBefore(
            UUID merchantId, LocalDate date);

    @Query("SELECT DISTINCT t.merchantId FROM MerchantTransaction t WHERE t.settlementId IS NULL AND t.paymentDate < :date")
    List<UUID> findDistinctMerchantIdsWithUnsettledTransactions(@Param("date") LocalDate date);
}
