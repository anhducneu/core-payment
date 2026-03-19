package com.paymentgateway.aml.repository;

import com.paymentgateway.aml.entity.AmlAlert;
import com.paymentgateway.aml.entity.enums.AmlAlertStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AmlAlertRepository extends JpaRepository<AmlAlert, UUID> {

    Page<AmlAlert> findByStatus(AmlAlertStatus status, Pageable pageable);

    List<AmlAlert> findByMerchantId(UUID merchantId);
}
