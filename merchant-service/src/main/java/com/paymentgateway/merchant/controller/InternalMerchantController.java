package com.paymentgateway.merchant.controller;

import com.paymentgateway.merchant.dto.ApiKeyValidateResponse;
import com.paymentgateway.merchant.dto.ApiKeyPairDto;
import com.paymentgateway.merchant.dto.MerchantInfoResponse;
import com.paymentgateway.merchant.entity.enums.Environment;
import com.paymentgateway.merchant.service.ApiKeyService;
import com.paymentgateway.merchant.service.MerchantService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/internal/merchants")
@RequiredArgsConstructor
public class InternalMerchantController {

    private final MerchantService merchantService;
    private final ApiKeyService apiKeyService;

    @GetMapping("/{id}")
    public ResponseEntity<MerchantInfoResponse> getMerchantInfo(@PathVariable UUID id) {
        return ResponseEntity.ok(merchantService.getMerchantInfo(id));
    }

    @GetMapping("/{id}/api-key/validate")
    public ResponseEntity<ApiKeyValidateResponse> validateApiKey(
            @PathVariable UUID id,
            @RequestParam String key) {
        return ResponseEntity.ok(apiKeyService.validateApiKey(id, key));
    }

    @PostMapping("/{id}/live-keys")
    public ResponseEntity<ApiKeyPairDto> generateLiveKeys(@PathVariable UUID id) {
        ApiKeyPairDto keys = apiKeyService.generateApiKeyPair(id, Environment.LIVE);
        return ResponseEntity.ok(keys);
    }
}
