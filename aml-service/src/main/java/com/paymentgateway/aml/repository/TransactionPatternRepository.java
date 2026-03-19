package com.paymentgateway.aml.repository;

import com.paymentgateway.aml.entity.TransactionPattern;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface TransactionPatternRepository extends JpaRepository<TransactionPattern, UUID> {
}
