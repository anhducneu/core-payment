package com.paymentgateway.admin.client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@FeignClient(name = "aml-service", url = "${services.aml.url:http://localhost:8086}")
public interface AmlServiceClient {

    @GetMapping("/internal/aml/alerts")
    List<Map<String, Object>> getOpenAlerts(@RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size);

    @PostMapping("/internal/aml/alerts/{id}/resolve")
    Map<String, Object> resolveAlert(@PathVariable("id") UUID id, @RequestBody Map<String, String> body);
}
