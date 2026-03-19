package com.paymentgateway.ledger.repository;

import com.paymentgateway.ledger.entity.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Repository
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {

    List<LedgerEntry> findByReferenceId(String referenceId);

    @Query("SELECT SUM(e.amount) FROM LedgerEntry e WHERE e.referenceId = :refId")
    BigDecimal sumAmountByReferenceId(@Param("refId") String refId);
}
