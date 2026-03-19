package com.paymentgateway.merchant.service;

import com.paymentgateway.merchant.dto.ApiKeyPairDto;
import com.paymentgateway.merchant.dto.ApiKeyResponse;
import com.paymentgateway.merchant.dto.ApiKeyValidateResponse;
import com.paymentgateway.merchant.entity.ApiKey;
import com.paymentgateway.merchant.entity.enums.ApiKeyStatus;
import com.paymentgateway.merchant.entity.enums.ApiKeyType;
import com.paymentgateway.merchant.entity.enums.Environment;
import com.paymentgateway.merchant.repository.ApiKeyRepository;
import com.paymentgateway.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApiKeyService {

    private final ApiKeyRepository apiKeyRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Transactional
    public ApiKeyPairDto generateApiKeyPair(UUID merchantId, Environment environment) {
        String rawPublicKey = generateRawKey(environment, "pk");
        String rawSecretKey = generateRawKey(environment, "sk");

        String pkPrefix = environment == Environment.LIVE ? "pk_live_" : "pk_test_";
        String skPrefix = environment == Environment.LIVE ? "sk_live_" : "sk_test_";

        ApiKey publicKey = ApiKey.builder()
                .merchantId(merchantId)
                .keyPrefix(pkPrefix)
                .hashedKey(passwordEncoder.encode(rawPublicKey))
                .displayHint(maskKey(rawPublicKey))
                .environment(environment)
                .keyType(ApiKeyType.PUBLIC)
                .status(ApiKeyStatus.ACTIVE)
                .build();

        ApiKey secretKey = ApiKey.builder()
                .merchantId(merchantId)
                .keyPrefix(skPrefix)
                .hashedKey(passwordEncoder.encode(rawSecretKey))
                .displayHint(maskKey(rawSecretKey))
                .environment(environment)
                .keyType(ApiKeyType.SECRET)
                .status(ApiKeyStatus.ACTIVE)
                .build();

        apiKeyRepository.save(publicKey);
        apiKeyRepository.save(secretKey);

        log.info("Generated API key pair for merchant {} environment {}", merchantId, environment);

        return ApiKeyPairDto.builder()
                .publicKey(rawPublicKey)
                .secretKey(rawSecretKey)
                .environment(environment.name())
                .note("Store these keys securely. They will not be shown again.")
                .build();
    }

    @Transactional
    public void revokeApiKey(UUID merchantId, UUID keyId) {
        ApiKey apiKey = apiKeyRepository.findById(keyId)
                .orElseThrow(() -> new ResourceNotFoundException("ApiKey", keyId.toString()));

        if (!apiKey.getMerchantId().equals(merchantId)) {
            throw new com.paymentgateway.common.exception.BusinessException(
                "FORBIDDEN", "API key does not belong to this merchant",
                org.springframework.http.HttpStatus.FORBIDDEN);
        }

        apiKey.setStatus(ApiKeyStatus.REVOKED);
        apiKey.setRevokedAt(Instant.now());
        apiKeyRepository.save(apiKey);
        log.info("Revoked API key {} for merchant {}", keyId, merchantId);
    }

    @Transactional(readOnly = true)
    public ApiKeyValidateResponse validateApiKey(UUID merchantId, String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return ApiKeyValidateResponse.builder().valid(false).build();
        }

        String prefix = extractPrefix(rawKey);
        List<ApiKey> candidates = apiKeyRepository.findActiveByPrefix(prefix);

        for (ApiKey candidate : candidates) {
            if (candidate.getMerchantId().equals(merchantId)
                    && passwordEncoder.matches(rawKey, candidate.getHashedKey())) {
                // Update last used timestamp asynchronously would be better, but for now inline
                candidate.setLastUsedAt(Instant.now());
                apiKeyRepository.save(candidate);
                return ApiKeyValidateResponse.builder()
                        .valid(true)
                        .merchantId(merchantId)
                        .environment(candidate.getEnvironment().name())
                        .keyType(candidate.getKeyType().name())
                        .build();
            }
        }
        return ApiKeyValidateResponse.builder().valid(false).build();
    }

    @Transactional(readOnly = true)
    public List<ApiKeyResponse> listApiKeys(UUID merchantId) {
        return apiKeyRepository.findByMerchantId(merchantId).stream()
                .map(k -> ApiKeyResponse.builder()
                        .id(k.getId())
                        .displayHint(k.getDisplayHint())
                        .environment(k.getEnvironment().name())
                        .keyType(k.getKeyType().name())
                        .status(k.getStatus().name())
                        .lastUsedAt(k.getLastUsedAt())
                        .createdAt(k.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    private String generateRawKey(Environment environment, String type) {
        String prefix = environment == Environment.LIVE
                ? type + "_live_"
                : type + "_test_";
        byte[] randomBytes = new byte[24];
        SECURE_RANDOM.nextBytes(randomBytes);
        return prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    private String maskKey(String rawKey) {
        if (rawKey.length() <= 8) return rawKey;
        String prefix = rawKey.substring(0, rawKey.lastIndexOf('_') + 1);
        String suffix = rawKey.substring(rawKey.length() - 4);
        return prefix + "****" + suffix;
    }

    private String extractPrefix(String rawKey) {
        if (rawKey.startsWith("pk_live_")) return "pk_live_";
        if (rawKey.startsWith("pk_test_")) return "pk_test_";
        if (rawKey.startsWith("sk_live_")) return "sk_live_";
        if (rawKey.startsWith("sk_test_")) return "sk_test_";
        return "";
    }
}
