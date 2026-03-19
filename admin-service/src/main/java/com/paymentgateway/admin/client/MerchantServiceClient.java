package com.paymentgateway.admin.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@FeignClient(name = "merchant-service", url = "${services.merchant.url:http://localhost:8081}")
public interface MerchantServiceClient {

    @GetMapping("/internal/merchants")
    List<Map<String, Object>> getAllMerchants();

    @GetMapping("/internal/merchants/{id}")
    Map<String, Object> getMerchantById(@PathVariable("id") UUID id);

    @PostMapping("/internal/merchants/{id}/approve-kyb")
    Map<String, Object> approveKyb(@PathVariable("id") UUID id, @RequestBody Map<String, String> body);

    @PostMapping("/internal/merchants/{id}/suspend")
    Map<String, Object> suspendMerchant(@PathVariable("id") UUID id, @RequestBody Map<String, String> body);
}
