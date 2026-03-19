package com.paymentgateway.merchant.service;

import com.paymentgateway.common.event.MerchantKybApprovedEvent;
import com.paymentgateway.common.event.MerchantRegisteredEvent;
import com.paymentgateway.common.exception.BusinessException;
import com.paymentgateway.common.exception.InsufficientFundsException;
import com.paymentgateway.common.exception.ResourceNotFoundException;
import com.paymentgateway.common.kafka.KafkaTopics;
import com.paymentgateway.merchant.dto.*;
import com.paymentgateway.merchant.entity.Merchant;
import com.paymentgateway.merchant.entity.MerchantBalance;
import com.paymentgateway.merchant.entity.MerchantLedger;
import com.paymentgateway.merchant.entity.enums.Environment;
import com.paymentgateway.merchant.entity.enums.KybStatus;
import com.paymentgateway.merchant.entity.enums.MerchantStatus;
import com.paymentgateway.merchant.entity.enums.MerchantTier;
import com.paymentgateway.merchant.repository.MerchantBalanceRepository;
import com.paymentgateway.merchant.repository.MerchantLedgerRepository;
import com.paymentgateway.merchant.repository.MerchantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MerchantService {

    private final MerchantRepository merchantRepository;
    private final MerchantBalanceRepository merchantBalanceRepository;
    private final MerchantLedgerRepository merchantLedgerRepository;
    private final ApiKeyService apiKeyService;
    private final StreamBridge streamBridge;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Transactional
    public MerchantRegisterResponse register(MerchantRegisterRequest req) {
        if (merchantRepository.existsByEmail(req.getEmail())) {
            throw new BusinessException("DUPLICATE_EMAIL",
                    "Merchant with email " + req.getEmail() + " already exists",
                    HttpStatus.CONFLICT);
        }

        Merchant merchant = Merchant.builder()
                .businessName(req.getBusinessName())
                .email(req.getEmail())
                .phone(req.getPhone())
                .country(req.getCountry() != null ? req.getCountry() : "VN")
                .status(MerchantStatus.PENDING)
                .kybStatus(KybStatus.NOT_SUBMITTED)
                .tier(MerchantTier.STARTER)
                .webhookSecret(generateWebhookSecret())
                .feePercent(new BigDecimal("0.0200"))
                .settlementDays(1)
                .build();

        merchant = merchantRepository.save(merchant);

        // Initialize merchant balance
        MerchantBalance balance = MerchantBalance.builder()
                .merchantId(merchant.getId())
                .available(BigDecimal.ZERO)
                .pending(BigDecimal.ZERO)
                .reserved(BigDecimal.ZERO)
                .currency("VND")
                .build();
        merchantBalanceRepository.save(balance);

        // Generate sandbox API keys
        ApiKeyPairDto sandboxKeys = apiKeyService.generateApiKeyPair(
                merchant.getId(), Environment.SANDBOX);

        // Publish merchant.registered event
        MerchantRegisteredEvent event = MerchantRegisteredEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .merchantId(merchant.getId().toString())
                .businessName(merchant.getBusinessName())
                .email(merchant.getEmail())
                .eventTime(Instant.now())
                .build();
        streamBridge.send(KafkaTopics.MERCHANT_REGISTERED,
                MessageBuilder.withPayload(event)
                        .setHeader(KafkaHeaders.KEY, merchant.getId().toString())
                        .build());

        log.info("Merchant registered: id={}, email={}", merchant.getId(), merchant.getEmail());

        return MerchantRegisterResponse.builder()
                .merchantId(merchant.getId())
                .businessName(merchant.getBusinessName())
                .email(merchant.getEmail())
                .status(merchant.getStatus().name())
                .sandboxKeys(sandboxKeys)
                .message("Registration successful. Sandbox API keys generated. Submit KYB to activate live payments.")
                .build();
    }

    @Transactional(readOnly = true)
    public MerchantResponse getMerchant(UUID merchantId) {
        Merchant merchant = findById(merchantId);
        return toResponse(merchant);
    }

    @Transactional
    public MerchantResponse updateMerchant(UUID merchantId, MerchantUpdateRequest req) {
        Merchant merchant = findById(merchantId);
        if (req.getPhone() != null) merchant.setPhone(req.getPhone());
        if (req.getBankAccount() != null) merchant.setBankAccount(req.getBankAccount());
        if (req.getCountry() != null) merchant.setCountry(req.getCountry());
        merchantRepository.save(merchant);
        return toResponse(merchant);
    }

    @Transactional
    public void setWebhookUrl(UUID merchantId, String webhookUrl) {
        Merchant merchant = findById(merchantId);
        merchant.setWebhookUrl(webhookUrl);
        merchantRepository.save(merchant);
    }

    @Transactional(readOnly = true)
    public MerchantBalanceResponse getBalance(UUID merchantId) {
        MerchantBalance balance = merchantBalanceRepository.findById(merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("MerchantBalance", merchantId.toString()));
        return MerchantBalanceResponse.builder()
                .available(balance.getAvailable())
                .pending(balance.getPending())
                .reserved(balance.getReserved())
                .currency(balance.getCurrency())
                .build();
    }

    @Transactional
    public void approveKyb(UUID merchantId) {
        Merchant merchant = findById(merchantId);
        merchant.setKybStatus(KybStatus.APPROVED);
        merchant.setStatus(MerchantStatus.ACTIVE);
        merchantRepository.save(merchant);

        // Generate live API keys
        apiKeyService.generateApiKeyPair(merchantId, Environment.LIVE);

        log.info("KYB approved for merchant {}, live keys generated", merchantId);
    }

    @Transactional
    public void creditPayment(UUID merchantId, BigDecimal gross, BigDecimal fee, String paymentId) {
        MerchantBalance balance = merchantBalanceRepository.findByMerchantIdForUpdate(merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("MerchantBalance", merchantId.toString()));

        BigDecimal net = gross.subtract(fee);
        BigDecimal balanceBefore = balance.getPending();
        balance.setPending(balance.getPending().add(net));
        merchantBalanceRepository.save(balance);

        // Record ledger entry
        MerchantLedger entry = MerchantLedger.builder()
                .merchantId(merchantId)
                .type("PAYMENT_IN")
                .amount(net)
                .balanceBefore(balanceBefore)
                .balanceAfter(balance.getPending())
                .referenceId(paymentId)
                .description("Payment received: " + paymentId)
                .build();
        merchantLedgerRepository.save(entry);
        log.debug("Credited merchant {} with net={} for payment {}", merchantId, net, paymentId);
    }

    @Transactional
    public void deductRefund(UUID merchantId, BigDecimal amount, String paymentId) {
        MerchantBalance balance = merchantBalanceRepository.findByMerchantIdForUpdate(merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("MerchantBalance", merchantId.toString()));

        if (balance.getAvailable().compareTo(amount) < 0) {
            throw new InsufficientFundsException(
                    "Insufficient available balance for refund. Available: " + balance.getAvailable());
        }

        BigDecimal balanceBefore = balance.getAvailable();
        balance.setAvailable(balance.getAvailable().subtract(amount));
        merchantBalanceRepository.save(balance);

        MerchantLedger entry = MerchantLedger.builder()
                .merchantId(merchantId)
                .type("REFUND_OUT")
                .amount(amount.negate())
                .balanceBefore(balanceBefore)
                .balanceAfter(balance.getAvailable())
                .referenceId(paymentId)
                .description("Refund issued: " + paymentId)
                .build();
        merchantLedgerRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public MerchantInfoResponse getMerchantInfo(UUID merchantId) {
        Merchant merchant = findById(merchantId);
        return MerchantInfoResponse.builder()
                .id(merchant.getId())
                .status(merchant.getStatus().name())
                .feePercent(merchant.getFeePercent())
                .webhookUrl(merchant.getWebhookUrl())
                .webhookSecret(merchant.getWebhookSecret())
                .tier(merchant.getTier().name())
                .settlementDays(merchant.getSettlementDays())
                .build();
    }

    private Merchant findById(UUID merchantId) {
        return merchantRepository.findById(merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("Merchant", merchantId.toString()));
    }

    private MerchantResponse toResponse(Merchant m) {
        return MerchantResponse.builder()
                .id(m.getId())
                .businessName(m.getBusinessName())
                .email(m.getEmail())
                .phone(m.getPhone())
                .country(m.getCountry())
                .status(m.getStatus().name())
                .kybStatus(m.getKybStatus().name())
                .tier(m.getTier().name())
                .webhookUrl(m.getWebhookUrl())
                .feePercent(m.getFeePercent())
                .settlementDays(m.getSettlementDays())
                .bankAccount(m.getBankAccount())
                .createdAt(m.getCreatedAt())
                .build();
    }

    private String generateWebhookSecret() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
