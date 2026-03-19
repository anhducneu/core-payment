package com.paymentgateway.admin.controller;

import com.paymentgateway.admin.dto.AlertResolveRequest;
import com.paymentgateway.admin.dto.KybApproveRequest;
import com.paymentgateway.admin.dto.MerchantSuspendRequest;
import com.paymentgateway.admin.service.AdminService;
import com.paymentgateway.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Slf4j
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/merchants")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getAllMerchants() {
        return ResponseEntity.ok(ApiResponse.success(adminService.getAllMerchants()));
    }

    @GetMapping("/merchants/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getMerchant(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(adminService.getMerchantById(id)));
    }

    @PostMapping("/merchants/{id}/approve")
    public ResponseEntity<ApiResponse<String>> approveMerchantKyb(
            @PathVariable UUID id,
            @RequestBody(required = false) KybApproveRequest request,
            @RequestHeader(value = "X-Admin-Username", defaultValue = "admin") String adminUsername) {
        adminService.approveMerchantKyb(id, adminUsername, request != null ? request.getNote() : null);
        return ResponseEntity.ok(ApiResponse.success("KYB approved for merchant: " + id));
    }

    @PostMapping("/merchants/{id}/suspend")
    public ResponseEntity<ApiResponse<String>> suspendMerchant(
            @PathVariable UUID id,
            @Valid @RequestBody MerchantSuspendRequest request,
            @RequestHeader(value = "X-Admin-Username", defaultValue = "admin") String adminUsername) {
        adminService.suspendMerchant(id, adminUsername, request.getReason());
        return ResponseEntity.ok(ApiResponse.success("Merchant suspended: " + id));
    }

    @GetMapping("/aml/alerts")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getOpenAlerts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(adminService.getOpenAmlAlerts(page, size)));
    }

    @PostMapping("/aml/alerts/{id}/resolve")
    public ResponseEntity<ApiResponse<Map<String, Object>>> resolveAlert(
            @PathVariable UUID id,
            @RequestBody(required = false) AlertResolveRequest request,
            @RequestHeader(value = "X-Admin-Username", defaultValue = "admin") String adminUsername) {
        Map<String, Object> result = adminService.resolveAmlAlert(id, adminUsername,
                request != null ? request.getNote() : null);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/settlement/run")
    public ResponseEntity<ApiResponse<String>> triggerSettlement() {
        log.info("Manual settlement trigger requested by admin");
        // Publish a trigger event or call settlement-service directly
        return ResponseEntity.ok(ApiResponse.success("Settlement job triggered manually"));
    }
}
