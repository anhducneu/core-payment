package com.paymentgateway.aml.controller;

import com.paymentgateway.aml.dto.AmlEvaluationResult;
import com.paymentgateway.aml.entity.AmlAlert;
import com.paymentgateway.aml.service.AmlService;
import com.paymentgateway.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/internal/aml")
@RequiredArgsConstructor
@Slf4j
public class AmlAlertController {

    private final AmlService amlService;

    @GetMapping("/alerts")
    public ResponseEntity<Page<AmlAlert>> getOpenAlerts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<AmlAlert> alerts = amlService.getOpenAlerts(PageRequest.of(page, size));
        return ResponseEntity.ok(alerts);
    }

    @PostMapping("/alerts/{id}/resolve")
    public ResponseEntity<ApiResponse<AmlAlert>> resolveAlert(
            @PathVariable UUID id,
            @RequestBody Map<String, String> body) {
        String resolvedByStr = body.getOrDefault("resolvedBy", "admin");
        UUID resolvedBy;
        try {
            resolvedBy = UUID.fromString(resolvedByStr);
        } catch (IllegalArgumentException e) {
            resolvedBy = UUID.nameUUIDFromBytes(resolvedByStr.getBytes());
        }
        AmlAlert alert = amlService.resolveAlert(id, resolvedBy);
        return ResponseEntity.ok(ApiResponse.success(alert));
    }
}
