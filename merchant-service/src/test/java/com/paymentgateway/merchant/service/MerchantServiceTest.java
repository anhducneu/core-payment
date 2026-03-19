package com.paymentgateway.merchant.service;

import com.paymentgateway.common.exception.BusinessException;
import com.paymentgateway.merchant.dto.MerchantRegisterRequest;
import com.paymentgateway.merchant.dto.MerchantRegisterResponse;
import com.paymentgateway.merchant.entity.Merchant;
import com.paymentgateway.merchant.entity.MerchantBalance;
import com.paymentgateway.merchant.entity.enums.MerchantStatus;
import com.paymentgateway.merchant.repository.MerchantBalanceRepository;
import com.paymentgateway.merchant.repository.MerchantLedgerRepository;
import com.paymentgateway.merchant.repository.MerchantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MerchantServiceTest {

    @Mock
    private MerchantRepository merchantRepository;

    @Mock
    private MerchantBalanceRepository merchantBalanceRepository;

    @Mock
    private MerchantLedgerRepository merchantLedgerRepository;

    @Mock
    private ApiKeyService apiKeyService;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    private MerchantService merchantService;

    private MerchantRegisterRequest registerRequest;

    @BeforeEach
    void setUp() {
        registerRequest = new MerchantRegisterRequest();
        registerRequest.setBusinessName("Test Business");
        registerRequest.setEmail("test@example.com");
        registerRequest.setPhone("+84901234567");
        registerRequest.setCountry("VN");
    }

    @Test
    void register_shouldCreateMerchantWithSandboxKeys() {
        // Arrange
        when(merchantRepository.existsByEmail(anyString())).thenReturn(false);
        Merchant savedMerchant = Merchant.builder()
                .id(UUID.randomUUID())
                .businessName("Test Business")
                .email("test@example.com")
                .status(MerchantStatus.PENDING)
                .webhookSecret("secret")
                .feePercent(new BigDecimal("0.0200"))
                .settlementDays(1)
                .build();
        when(merchantRepository.save(any(Merchant.class))).thenReturn(savedMerchant);
        when(merchantBalanceRepository.save(any(MerchantBalance.class))).thenReturn(null);
        when(apiKeyService.generateApiKeyPair(any(), any())).thenReturn(
                com.paymentgateway.merchant.dto.ApiKeyPairDto.builder()
                        .publicKey("pk_test_xxx")
                        .secretKey("sk_test_xxx")
                        .environment("SANDBOX")
                        .build());

        // Act
        MerchantRegisterResponse response = merchantService.register(registerRequest);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getMerchantId()).isEqualTo(savedMerchant.getId());
        assertThat(response.getSandboxKeys()).isNotNull();
        assertThat(response.getSandboxKeys().getPublicKey()).startsWith("pk_test_");
        verify(apiKeyService).generateApiKeyPair(eq(savedMerchant.getId()), eq(com.paymentgateway.merchant.entity.enums.Environment.SANDBOX));
        verify(kafkaTemplate).send(anyString(), anyString(), any());
    }

    @Test
    void register_shouldThrowWhenEmailAlreadyExists() {
        // Arrange
        when(merchantRepository.existsByEmail("test@example.com")).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> merchantService.register(registerRequest))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void creditPayment_shouldUpdatePendingBalance() {
        // Arrange
        UUID merchantId = UUID.randomUUID();
        MerchantBalance balance = MerchantBalance.builder()
                .merchantId(merchantId)
                .available(BigDecimal.ZERO)
                .pending(BigDecimal.ZERO)
                .reserved(BigDecimal.ZERO)
                .currency("VND")
                .build();
        when(merchantBalanceRepository.findByMerchantIdForUpdate(merchantId))
                .thenReturn(Optional.of(balance));
        when(merchantBalanceRepository.save(any())).thenReturn(balance);
        when(merchantLedgerRepository.save(any())).thenReturn(null);

        // Act
        merchantService.creditPayment(merchantId, new BigDecimal("100000"), new BigDecimal("2000"), "pay-123");

        // Assert
        // net = 100000 - 2000 = 98000
        assertThat(balance.getPending()).isEqualByComparingTo(new BigDecimal("98000"));
        verify(merchantLedgerRepository).save(any());
    }

    @Test
    void deductRefund_shouldThrowWhenInsufficientBalance() {
        // Arrange
        UUID merchantId = UUID.randomUUID();
        MerchantBalance balance = MerchantBalance.builder()
                .merchantId(merchantId)
                .available(new BigDecimal("5000"))
                .pending(BigDecimal.ZERO)
                .reserved(BigDecimal.ZERO)
                .currency("VND")
                .build();
        when(merchantBalanceRepository.findByMerchantIdForUpdate(merchantId))
                .thenReturn(Optional.of(balance));

        // Act & Assert
        assertThatThrownBy(() -> merchantService.deductRefund(merchantId, new BigDecimal("10000"), "pay-123"))
                .isInstanceOf(com.paymentgateway.common.exception.InsufficientFundsException.class);
    }

    @Test
    void getMerchant_shouldThrowWhenNotFound() {
        // Arrange
        UUID merchantId = UUID.randomUUID();
        when(merchantRepository.findById(merchantId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> merchantService.getMerchant(merchantId))
                .isInstanceOf(com.paymentgateway.common.exception.ResourceNotFoundException.class);
    }
}
