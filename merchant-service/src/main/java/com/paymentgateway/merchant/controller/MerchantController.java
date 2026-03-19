package com.paymentgateway.merchant.controller;

import com.paymentgateway.common.dto.ApiResponse;
import com.paymentgateway.merchant.dto.*;
import com.paymentgateway.merchant.entity.enums.Environment;
import com.paymentgateway.merchant.service.ApiKeyService;
import com.paymentgateway.merchant.service.MerchantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/merchants")
@RequiredArgsConstructor
public class MerchantController {

    private final MerchantService merchantService;
    private final ApiKeyService apiKeyService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<MerchantRegisterResponse>> register(
            @Valid @RequestBody MerchantRegisterRequest req) {
        MerchantRegisterResponse response = merchantService.register(req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Merchant registered successfully"));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<MerchantResponse>> getProfile(
            @RequestHeader("X-Merchant-Id") UUID merchantId) {
        return ResponseEntity.ok(ApiResponse.success(merchantService.getMerchant(merchantId)));
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<MerchantResponse>> updateProfile(
            @RequestHeader("X-Merchant-Id") UUID merchantId,
            @RequestBody MerchantUpdateRequest req) {
        return ResponseEntity.ok(ApiResponse.success(merchantService.updateMerchant(merchantId, req)));
    }

    @PostMapping("/me/webhook")
    public ResponseEntity<ApiResponse<Void>> setWebhook(
            @RequestHeader("X-Merchant-Id") UUID merchantId,
            @Valid @RequestBody SetWebhookRequest req) {
        merchantService.setWebhookUrl(merchantId, req.getWebhookUrl());
        return ResponseEntity.ok(ApiResponse.success(null, "Webhook URL updated"));
    }

    @GetMapping("/me/balance")
    public ResponseEntity<ApiResponse<MerchantBalanceResponse>> getBalance(
            @RequestHeader("X-Merchant-Id") UUID merchantId) {
        return ResponseEntity.ok(ApiResponse.success(merchantService.getBalance(merchantId)));
    }

    @GetMapping("/me/keys")
    public ResponseEntity<ApiResponse<List<ApiKeyResponse>>> listKeys(
            @RequestHeader("X-Merchant-Id") UUID merchantId) {
        return ResponseEntity.ok(ApiResponse.success(apiKeyService.listApiKeys(merchantId)));
    }

    @PostMapping("/me/keys")
    public ResponseEntity<ApiResponse<ApiKeyPairDto>> generateKeys(
            @RequestHeader("X-Merchant-Id") UUID merchantId,
            @RequestParam(defaultValue = "SANDBOX") Environment environment) {
        ApiKeyPairDto keys = apiKeyService.generateApiKeyPair(merchantId, environment);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(keys, "API key pair generated. Store keys securely — not shown again."));
    }

    @DeleteMapping("/me/keys/{keyId}")
    public ResponseEntity<ApiResponse<Void>> revokeKey(
            @RequestHeader("X-Merchant-Id") UUID merchantId,
            @PathVariable UUID keyId) {
        apiKeyService.revokeApiKey(merchantId, keyId);
        return ResponseEntity.ok(ApiResponse.success(null, "API key revoked"));
    }
}
