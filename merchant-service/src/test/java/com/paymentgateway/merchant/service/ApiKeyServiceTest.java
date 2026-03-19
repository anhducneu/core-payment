package com.paymentgateway.merchant.service;

import com.paymentgateway.merchant.dto.ApiKeyPairDto;
import com.paymentgateway.merchant.dto.ApiKeyValidateResponse;
import com.paymentgateway.merchant.entity.ApiKey;
import com.paymentgateway.merchant.entity.enums.ApiKeyStatus;
import com.paymentgateway.merchant.entity.enums.ApiKeyType;
import com.paymentgateway.merchant.entity.enums.Environment;
import com.paymentgateway.merchant.repository.ApiKeyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApiKeyServiceTest {

    @Mock
    private ApiKeyRepository apiKeyRepository;

    @Mock
    private BCryptPasswordEncoder passwordEncoder;

    @InjectMocks
    private ApiKeyService apiKeyService;

    @Test
    void generateApiKeyPair_shouldCreateHashedKeys() {
        // Arrange
        UUID merchantId = UUID.randomUUID();
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$12$hashedKey");
        when(apiKeyRepository.save(any())).thenReturn(new ApiKey());

        // Act
        ApiKeyPairDto result = apiKeyService.generateApiKeyPair(merchantId, Environment.SANDBOX);

        // Assert
        assertThat(result.getPublicKey()).startsWith("pk_test_");
        assertThat(result.getSecretKey()).startsWith("sk_test_");
        assertThat(result.getEnvironment()).isEqualTo("SANDBOX");
        verify(apiKeyRepository, times(2)).save(any(ApiKey.class));
        verify(passwordEncoder, times(2)).encode(anyString());
    }

    @Test
    void generateApiKeyPair_live_shouldGenerateLiveKeys() {
        // Arrange
        UUID merchantId = UUID.randomUUID();
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$12$hashedKey");
        when(apiKeyRepository.save(any())).thenReturn(new ApiKey());

        // Act
        ApiKeyPairDto result = apiKeyService.generateApiKeyPair(merchantId, Environment.LIVE);

        // Assert
        assertThat(result.getPublicKey()).startsWith("pk_live_");
        assertThat(result.getSecretKey()).startsWith("sk_live_");
    }

    @Test
    void validateApiKey_shouldReturnValidForCorrectKey() {
        // Arrange
        UUID merchantId = UUID.randomUUID();
        String rawKey = "sk_test_validKey123";
        ApiKey apiKey = ApiKey.builder()
                .id(UUID.randomUUID())
                .merchantId(merchantId)
                .keyPrefix("sk_test_")
                .hashedKey("$2a$12$hashedVersion")
                .environment(Environment.SANDBOX)
                .keyType(ApiKeyType.SECRET)
                .status(ApiKeyStatus.ACTIVE)
                .build();

        when(apiKeyRepository.findActiveByPrefix("sk_test_")).thenReturn(List.of(apiKey));
        when(passwordEncoder.matches(rawKey, apiKey.getHashedKey())).thenReturn(true);
        when(apiKeyRepository.save(any())).thenReturn(apiKey);

        // Act
        ApiKeyValidateResponse result = apiKeyService.validateApiKey(merchantId, rawKey);

        // Assert
        assertThat(result.isValid()).isTrue();
        assertThat(result.getMerchantId()).isEqualTo(merchantId);
        assertThat(result.getEnvironment()).isEqualTo("SANDBOX");
    }

    @Test
    void validateApiKey_shouldReturnInvalidForWrongKey() {
        // Arrange
        UUID merchantId = UUID.randomUUID();
        when(apiKeyRepository.findActiveByPrefix(anyString())).thenReturn(List.of());

        // Act
        ApiKeyValidateResponse result = apiKeyService.validateApiKey(merchantId, "sk_test_wrongKey");

        // Assert
        assertThat(result.isValid()).isFalse();
    }

    @Test
    void rawKeysShouldNeverBeStored() {
        // This test verifies BCrypt is always called - raw keys are never stored
        UUID merchantId = UUID.randomUUID();
        String capturedRawKey = null;

        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> {
            String raw = inv.getArgument(0);
            assertThat(raw).doesNotContain("hashed"); // should be a real raw key
            return "$2a$12$mockedHash";
        });
        when(apiKeyRepository.save(any(ApiKey.class))).thenAnswer(inv -> {
            ApiKey key = inv.getArgument(0);
            // Verify raw key is never stored - only hashed
            assertThat(key.getHashedKey()).startsWith("$2a$12$");
            return key;
        });

        ApiKeyPairDto result = apiKeyService.generateApiKeyPair(merchantId, Environment.SANDBOX);

        // Verify raw keys are not the same as hashed values stored
        assertThat(result.getPublicKey()).doesNotStartWith("$2a$");
        assertThat(result.getSecretKey()).doesNotStartWith("$2a$");
    }
}
