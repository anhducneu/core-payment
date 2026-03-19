package com.paymentgateway.admin.service;

import com.paymentgateway.admin.client.AmlServiceClient;
import com.paymentgateway.admin.client.MerchantServiceClient;
import com.paymentgateway.common.event.MerchantKybApprovedEvent;
import com.paymentgateway.common.event.MerchantSuspendedEvent;
import com.paymentgateway.common.kafka.KafkaTopics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminService {

    private final MerchantServiceClient merchantServiceClient;
    private final AmlServiceClient amlServiceClient;
    private final StreamBridge streamBridge;

    public List<Map<String, Object>> getAllMerchants() {
        return merchantServiceClient.getAllMerchants();
    }

    public Map<String, Object> getMerchantById(UUID merchantId) {
        return merchantServiceClient.getMerchantById(merchantId);
    }

    public void approveMerchantKyb(UUID merchantId, String adminUsername, String note) {
        log.info("Admin {} approving KYB for merchantId={}", adminUsername, merchantId);
        Map<String, String> body = Map.of("note", note != null ? note : "", "approvedBy", adminUsername);
        merchantServiceClient.approveKyb(merchantId, body);

        MerchantKybApprovedEvent event = MerchantKybApprovedEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .merchantId(merchantId.toString())
                .approvedBy(adminUsername)
                .eventTime(Instant.now())
                .build();
        streamBridge.send(KafkaTopics.MERCHANT_KYB_APPROVED,
                MessageBuilder.withPayload(event)
                        .setHeader(KafkaHeaders.KEY, merchantId.toString())
                        .build());

        log.info("KYB approved for merchantId={}", merchantId);
    }

    public void suspendMerchant(UUID merchantId, String adminUsername, String reason) {
        log.info("Admin {} suspending merchantId={} reason={}", adminUsername, merchantId, reason);
        Map<String, String> body = Map.of("reason", reason, "suspendedBy", adminUsername);
        merchantServiceClient.suspendMerchant(merchantId, body);

        MerchantSuspendedEvent event = MerchantSuspendedEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .merchantId(merchantId.toString())
                .reason(reason)
                .suspendedBy(adminUsername)
                .eventTime(Instant.now())
                .build();
        streamBridge.send(KafkaTopics.MERCHANT_SUSPENDED,
                MessageBuilder.withPayload(event)
                        .setHeader(KafkaHeaders.KEY, merchantId.toString())
                        .build());

        log.info("Merchant suspended: merchantId={}", merchantId);
    }

    public List<Map<String, Object>> getOpenAmlAlerts(int page, int size) {
        return amlServiceClient.getOpenAlerts(page, size);
    }

    public Map<String, Object> resolveAmlAlert(UUID alertId, String adminUsername, String note) {
        log.info("Admin {} resolving AML alert alertId={}", adminUsername, alertId);
        Map<String, String> body = Map.of(
                "note", note != null ? note : "",
                "resolvedBy", adminUsername
        );
        return amlServiceClient.resolveAlert(alertId, body);
    }
}
