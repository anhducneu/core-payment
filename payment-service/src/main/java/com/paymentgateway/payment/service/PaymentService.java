package com.paymentgateway.payment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymentgateway.common.exception.ResourceNotFoundException;
import com.paymentgateway.payment.adapter.PaymentGateway;
import com.paymentgateway.payment.adapter.PaymentGatewayRegistry;
import com.paymentgateway.payment.adapter.dto.PaymentCallback;
import com.paymentgateway.payment.adapter.dto.PaymentRequest;
import com.paymentgateway.payment.adapter.dto.PaymentResponse;
import com.paymentgateway.payment.client.AmlServiceClient;
import com.paymentgateway.payment.client.MerchantServiceClient;
import com.paymentgateway.payment.client.dto.AmlEvaluateRequest;
import com.paymentgateway.payment.client.dto.AmlEvaluateResponse;
import com.paymentgateway.payment.client.dto.MerchantInfoDto;
import com.paymentgateway.payment.dto.PaymentCreateRequest;
import com.paymentgateway.payment.dto.PaymentResponseDto;
import com.paymentgateway.payment.entity.Outbox;
import com.paymentgateway.payment.entity.Payment;
import com.paymentgateway.payment.entity.ProcessedEvent;
import com.paymentgateway.payment.entity.enums.PaymentStatus;
import com.paymentgateway.payment.repository.OutboxRepository;
import com.paymentgateway.payment.repository.PaymentRepository;
import com.paymentgateway.payment.repository.ProcessedEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OutboxRepository outboxRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final PaymentGatewayRegistry gatewayRegistry;
    private final MerchantServiceClient merchantServiceClient;
    private final AmlServiceClient amlServiceClient;
    private final ObjectMapper objectMapper;

    @Value("${services.internal-key}")
    private String internalServiceKey;

    @Transactional
    public PaymentResponseDto createPayment(PaymentCreateRequest req, UUID merchantId) {
        // Fetch merchant info
        MerchantInfoDto merchant = merchantServiceClient.getMerchantById(merchantId, internalServiceKey);
        if (!"ACTIVE".equalsIgnoreCase(merchant.getStatus())) {
            throw new IllegalStateException("Merchant account is not active: " + merchant.getStatus());
        }

        // AML sync check
        AmlEvaluateRequest amlRequest = AmlEvaluateRequest.builder()
                .merchantId(merchantId)
                .orderId(req.getOrderId())
                .amount(req.getAmount())
                .currency(req.getCurrency())
                .paymentMethod(req.getMethod().name())
                .idempotencyKey(buildIdempotencyKey(merchantId, req.getOrderId()))
                .build();

        AmlEvaluateResponse amlResponse = amlServiceClient.evaluate(amlRequest, internalServiceKey);
        if (!amlResponse.isPassed() && "CRITICAL".equalsIgnoreCase(amlResponse.getSeverity())) {
            throw new IllegalStateException("Payment blocked by AML check. Alert: " + amlResponse.getAlertId());
        }

        // Build idempotency key
        String idempotencyKey = buildIdempotencyKey(merchantId, req.getOrderId());

        // Check for duplicate
        paymentRepository.findByIdempotencyKey(idempotencyKey).ifPresent(existing -> {
            throw new IllegalStateException("Duplicate payment for orderId: " + req.getOrderId());
        });

        // Get gateway and create payment with provider
        PaymentGateway gateway = gatewayRegistry.getGateway(req.getMethod());
        PaymentRequest gatewayRequest = PaymentRequest.builder()
                .merchantId(merchantId)
                .orderId(req.getOrderId())
                .amount(req.getAmount())
                .currency(req.getCurrency())
                .description(req.getDescription())
                .returnUrl(req.getReturnUrl())
                .idempotencyKey(idempotencyKey)
                .build();

        PaymentResponse gatewayResponse = gateway.createPayment(gatewayRequest);

        // Calculate fee
        BigDecimal feePercent = merchant.getFeePercent() != null ? merchant.getFeePercent() : BigDecimal.ZERO;
        BigDecimal feeAmount = req.getAmount().multiply(feePercent).divide(BigDecimal.valueOf(100));
        BigDecimal netAmount = req.getAmount().subtract(feeAmount);

        // Serialize metadata
        String metadataJson = null;
        if (req.getMetadata() != null) {
            try {
                metadataJson = objectMapper.writeValueAsString(req.getMetadata());
            } catch (JsonProcessingException e) {
                log.warn("Failed to serialize metadata", e);
            }
        }

        // Save Payment entity
        Payment payment = Payment.builder()
                .merchantId(merchantId)
                .orderId(req.getOrderId())
                .method(req.getMethod())
                .status(PaymentStatus.PENDING)
                .amount(req.getAmount())
                .currency(req.getCurrency())
                .feeAmount(feeAmount)
                .netAmount(netAmount)
                .providerRef(gatewayResponse.getProviderRef())
                .idempotencyKey(idempotencyKey)
                .description(req.getDescription())
                .returnUrl(req.getReturnUrl())
                .paymentUrl(gatewayResponse.getPaymentUrl())
                .qrCode(gatewayResponse.getQrCode())
                .metadata(metadataJson)
                .build();

        payment = paymentRepository.save(payment);

        // Save to outbox (payment.created event)
        saveToOutbox(payment.getId().toString(), "payment.created", payment);

        return toDto(payment);
    }

    @Transactional(readOnly = true)
    public PaymentResponseDto queryPayment(UUID paymentId, UUID merchantId) {
        Payment payment = paymentRepository.findById(paymentId)
                .filter(p -> p.getMerchantId().equals(merchantId))
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId.toString()));
        return toDto(payment);
    }

    @Transactional
    public PaymentResponseDto cancelPayment(UUID paymentId, UUID merchantId) {
        Payment payment = paymentRepository.findById(paymentId)
                .filter(p -> p.getMerchantId().equals(merchantId))
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId.toString()));

        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new IllegalStateException("Only PENDING payments can be cancelled. Current status: " + payment.getStatus());
        }

        payment.setStatus(PaymentStatus.CANCELLED);
        payment = paymentRepository.save(payment);
        return toDto(payment);
    }

    @Transactional
    public PaymentResponseDto refund(UUID paymentId, BigDecimal amount, UUID merchantId) {
        Payment payment = paymentRepository.findById(paymentId)
                .filter(p -> p.getMerchantId().equals(merchantId))
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId.toString()));

        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new IllegalStateException("Only COMPLETED payments can be refunded. Current status: " + payment.getStatus());
        }

        PaymentGateway gateway = gatewayRegistry.getGateway(payment.getMethod());
        com.paymentgateway.payment.adapter.dto.RefundRequest refundRequest =
                com.paymentgateway.payment.adapter.dto.RefundRequest.builder()
                        .providerRef(payment.getProviderRef())
                        .amount(amount)
                        .currency(payment.getCurrency())
                        .build();

        gateway.refund(refundRequest);

        payment.setStatus(PaymentStatus.REFUNDED);
        payment = paymentRepository.save(payment);

        // Save to outbox (payment.refunded event)
        saveToOutbox(payment.getId().toString(), "payment.refunded", payment);

        return toDto(payment);
    }

    @Transactional
    public void handleProviderCallback(String provider, String payload, Map<String, String> headers) {
        // Determine gateway by provider name
        PaymentGateway gateway = resolveGatewayByProvider(provider);
        PaymentCallback callback = gateway.parseCallback(payload, headers);

        // Idempotency check using providerRef + payload hash as key
        String idempotencyKey = provider + ":" + callback.getProviderRef() + ":" + payload.hashCode();
        if (processedEventRepository.existsById(idempotencyKey)) {
            log.info("Duplicate callback ignored for provider={}, providerRef={}", provider, callback.getProviderRef());
            return;
        }

        // Find payment by providerRef
        if (callback.getProviderRef() == null) {
            log.warn("Callback from provider={} has no providerRef, skipping", provider);
            return;
        }

        Payment payment = paymentRepository.findByProviderRef(callback.getProviderRef())
                .orElse(null);

        if (payment == null) {
            log.warn("No payment found for providerRef={}", callback.getProviderRef());
            return;
        }

        // Update payment status based on callback
        String callbackStatus = callback.getStatus();
        PaymentStatus newStatus = mapProviderStatus(callbackStatus);

        payment.setStatus(newStatus);
        if (newStatus == PaymentStatus.COMPLETED) {
            payment.setPaidAt(Instant.now());
        }
        payment = paymentRepository.save(payment);

        // Save to outbox
        String topic = newStatus == PaymentStatus.COMPLETED ? "payment.completed" : "payment.failed";
        saveToOutbox(payment.getId().toString(), topic, payment);

        // Mark as processed
        ProcessedEvent processedEvent = ProcessedEvent.builder()
                .idempotencyKey(idempotencyKey)
                .processedAt(Instant.now())
                .build();
        processedEventRepository.save(processedEvent);

        log.info("Callback processed: provider={}, providerRef={}, newStatus={}", provider, callback.getProviderRef(), newStatus);
    }

    private PaymentGateway resolveGatewayByProvider(String provider) {
        return switch (provider.toLowerCase()) {
            case "stripe" -> gatewayRegistry.getGateway(com.paymentgateway.payment.entity.enums.PaymentMethod.CARD);
            case "momo" -> gatewayRegistry.getGateway(com.paymentgateway.payment.entity.enums.PaymentMethod.MOMO);
            case "zalopay" -> gatewayRegistry.getGateway(com.paymentgateway.payment.entity.enums.PaymentMethod.ZALOPAY);
            case "vnpay" -> gatewayRegistry.getGateway(com.paymentgateway.payment.entity.enums.PaymentMethod.VNPAY);
            case "crypto" -> gatewayRegistry.getGateway(com.paymentgateway.payment.entity.enums.PaymentMethod.CRYPTO);
            default -> throw new IllegalArgumentException("Unknown provider: " + provider);
        };
    }

    private PaymentStatus mapProviderStatus(String providerStatus) {
        if (providerStatus == null) return PaymentStatus.FAILED;
        return switch (providerStatus.toLowerCase()) {
            case "succeeded", "completed", "paid" -> PaymentStatus.COMPLETED;
            case "failed", "canceled", "cancelled" -> PaymentStatus.FAILED;
            case "processing" -> PaymentStatus.PROCESSING;
            default -> PaymentStatus.FAILED;
        };
    }

    private void saveToOutbox(String sagaId, String topic, Payment payment) {
        try {
            String payload = objectMapper.writeValueAsString(Map.of(
                    "paymentId", payment.getId().toString(),
                    "merchantId", payment.getMerchantId().toString(),
                    "orderId", payment.getOrderId(),
                    "status", payment.getStatus().name(),
                    "amount", payment.getAmount(),
                    "currency", payment.getCurrency()
            ));

            Outbox outbox = Outbox.builder()
                    .sagaId(sagaId)
                    .topic(topic)
                    .payload(payload)
                    .status("NEW")
                    .retryCount(0)
                    .nextRetryAt(Instant.now())
                    .build();

            outboxRepository.save(outbox);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize outbox payload for sagaId={}, topic={}", sagaId, topic, e);
        }
    }

    private String buildIdempotencyKey(UUID merchantId, String orderId) {
        return merchantId.toString() + ":" + orderId;
    }

    private PaymentResponseDto toDto(Payment payment) {
        return PaymentResponseDto.builder()
                .id(payment.getId())
                .merchantId(payment.getMerchantId())
                .orderId(payment.getOrderId())
                .method(payment.getMethod())
                .status(payment.getStatus())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .feeAmount(payment.getFeeAmount())
                .netAmount(payment.getNetAmount())
                .providerRef(payment.getProviderRef())
                .paymentUrl(payment.getPaymentUrl())
                .qrCode(payment.getQrCode())
                .expiresAt(payment.getExpiresAt())
                .paidAt(payment.getPaidAt())
                .createdAt(payment.getCreatedAt())
                .build();
    }
}
