package com.paymentgateway.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymentgateway.notification.entity.MerchantWebhook;
import com.paymentgateway.notification.entity.enums.WebhookStatus;
import com.paymentgateway.notification.repository.MerchantWebhookRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WebhookDeliveryService {

    private static final int MAX_RETRIES = 5;
    private static final long[] RETRY_DELAYS_SECONDS = {10, 30, 60, 300, 600};

    private final MerchantWebhookRepository webhookRepository;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    @Transactional
    public MerchantWebhook createWebhookEvent(UUID merchantId, String webhookUrl, String webhookSecret,
                                               String eventType, String paymentId, Object payload) {
        try {
            String payloadJson = objectMapper.writeValueAsString(payload);
            MerchantWebhook webhook = MerchantWebhook.builder()
                    .merchantId(merchantId)
                    .merchantWebhookUrl(webhookUrl)
                    .webhookSecret(webhookSecret)
                    .eventType(eventType)
                    .paymentId(paymentId)
                    .payload(payloadJson)
                    .status(WebhookStatus.PENDING)
                    .retryCount(0)
                    .build();
            return webhookRepository.save(webhook);
        } catch (Exception e) {
            log.error("Failed to create webhook event for merchantId={}, eventType={}: {}",
                    merchantId, eventType, e.getMessage(), e);
            throw new RuntimeException("Failed to create webhook event", e);
        }
    }

    @Scheduled(fixedDelay = 1000)
    @Transactional
    public void deliverPendingWebhooks() {
        List<MerchantWebhook> pending = webhookRepository
                .findByStatusAndNextRetryAtBefore(WebhookStatus.PENDING, LocalDateTime.now());

        for (MerchantWebhook webhook : pending) {
            try {
                deliver(webhook);
            } catch (Exception e) {
                log.error("Unexpected error delivering webhook id={}: {}", webhook.getId(), e.getMessage(), e);
            }
        }
    }

    private void deliver(MerchantWebhook webhook) {
        try {
            long timestamp = System.currentTimeMillis() / 1000;
            String signature = buildSignature(timestamp, webhook.getPayload(), webhook.getWebhookSecret());
            String deliveryId = UUID.randomUUID().toString();

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("X-Gateway-Signature", "t=" + timestamp + ",v1=" + signature);
            headers.set("X-Gateway-Event", webhook.getEventType());
            headers.set("X-Gateway-Delivery", deliveryId);
            headers.set("X-Gateway-Timestamp", String.valueOf(timestamp));

            HttpEntity<String> entity = new HttpEntity<>(webhook.getPayload(), headers);
            ResponseEntity<String> response = restTemplate.postForEntity(
                    webhook.getMerchantWebhookUrl(), entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                webhook.setStatus(WebhookStatus.DELIVERED);
                webhook.setDeliveredAt(LocalDateTime.now());
                log.info("Webhook delivered successfully: id={}, eventType={}", webhook.getId(), webhook.getEventType());
            } else {
                handleFailure(webhook, "Non-2xx response: " + response.getStatusCode());
            }
        } catch (Exception e) {
            handleFailure(webhook, e.getMessage());
        }
        webhookRepository.save(webhook);
    }

    private void handleFailure(MerchantWebhook webhook, String reason) {
        int retryCount = webhook.getRetryCount() + 1;
        webhook.setRetryCount(retryCount);

        if (retryCount >= MAX_RETRIES) {
            webhook.setStatus(WebhookStatus.FAILED);
            log.warn("Webhook permanently failed after {} retries: id={}, reason={}",
                    MAX_RETRIES, webhook.getId(), reason);
        } else {
            long delaySeconds = RETRY_DELAYS_SECONDS[Math.min(retryCount - 1, RETRY_DELAYS_SECONDS.length - 1)];
            webhook.setNextRetryAt(LocalDateTime.now().plusSeconds(delaySeconds));
            log.warn("Webhook delivery failed (retry {}/{}): id={}, nextRetryIn={}s, reason={}",
                    retryCount, MAX_RETRIES, webhook.getId(), delaySeconds, reason);
        }
    }

    private String buildSignature(long timestamp, String payload, String secret) {
        try {
            String message = timestamp + "." + payload;
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(keySpec);
            byte[] hash = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            log.error("Failed to build HMAC signature: {}", e.getMessage(), e);
            return "";
        }
    }
}
