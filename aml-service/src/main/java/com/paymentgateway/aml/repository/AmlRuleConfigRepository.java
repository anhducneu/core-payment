package com.paymentgateway.aml.repository;

import com.paymentgateway.aml.entity.AmlRuleConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AmlRuleConfigRepository extends JpaRepository<AmlRuleConfig, UUID> {

    Optional<AmlRuleConfig> findByRuleCodeAndEnabled(String ruleCode, boolean enabled);
}
