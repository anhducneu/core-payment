package com.paymentgateway.merchant.repository;

import com.paymentgateway.merchant.entity.KybDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface KybDocumentRepository extends JpaRepository<KybDocument, UUID> {
    List<KybDocument> findByMerchantId(UUID merchantId);
}
