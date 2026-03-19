package com.paymentgateway.notification.repository;

import com.paymentgateway.notification.entity.MerchantWebhook;
import com.paymentgateway.notification.entity.enums.WebhookStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface MerchantWebhookRepository extends JpaRepository<MerchantWebhook, UUID> {

    List<MerchantWebhook> findByStatusAndNextRetryAtBefore(WebhookStatus status, LocalDateTime time);
}
