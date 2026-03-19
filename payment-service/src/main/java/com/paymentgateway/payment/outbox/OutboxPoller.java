package com.paymentgateway.payment.outbox;

import com.paymentgateway.payment.entity.Outbox;
import com.paymentgateway.payment.repository.OutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.MimeTypeUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPoller {

    private static final int BATCH_SIZE = 50;
    private static final int MAX_RETRIES = 5;

    private final OutboxRepository outboxRepository;
    private final StreamBridge streamBridge;

    @Scheduled(fixedDelay = 1000)
    @Transactional
    public void pollAndPublish() {
        List<Outbox> pendingMessages = outboxRepository.findByStatusAndNextRetryAtBeforeOrderByCreatedAtAsc(
                "NEW", Instant.now(), PageRequest.of(0, BATCH_SIZE));

        if (pendingMessages.isEmpty()) {
            return;
        }

        log.debug("OutboxPoller: processing {} messages", pendingMessages.size());

        for (Outbox outbox : pendingMessages) {
            try {
                streamBridge.send(outbox.getTopic(),
                        MessageBuilder.withPayload(outbox.getPayload().getBytes(StandardCharsets.UTF_8))
                                .setHeader(KafkaHeaders.KEY, outbox.getSagaId())
                                .setHeader("contentType", MimeTypeUtils.APPLICATION_JSON_VALUE)
                                .build());
                outbox.setStatus("SENT");
                outbox.setSentAt(Instant.now());
                log.debug("Outbox message published: id={}, topic={}", outbox.getId(), outbox.getTopic());
            } catch (Exception e) {
                log.error("Failed to publish outbox message id={}, topic={}: {}", outbox.getId(), outbox.getTopic(), e.getMessage());
                int retryCount = outbox.getRetryCount() + 1;
                outbox.setRetryCount(retryCount);

                if (retryCount >= MAX_RETRIES) {
                    outbox.setStatus("FAILED");
                    log.error("Outbox message id={} exhausted all retries, marked as FAILED", outbox.getId());
                } else {
                    // Exponential backoff: 2^retryCount seconds
                    long backoffSeconds = (long) Math.pow(2, retryCount);
                    outbox.setNextRetryAt(Instant.now().plusSeconds(backoffSeconds));
                    log.warn("Outbox message id={} scheduled for retry {} at {}", outbox.getId(), retryCount, outbox.getNextRetryAt());
                }
            }
            outboxRepository.save(outbox);
        }
    }
}
