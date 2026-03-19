package com.paymentgateway.wallet.client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.math.BigDecimal;
import java.util.UUID;

@FeignClient(name = "aml-service", url = "${services.aml.url:http://localhost:8086}")
public interface AmlClient {

    @PostMapping("/internal/aml/evaluate")
    AmlEvaluationResult evaluate(@RequestBody AmlContext context);

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    class AmlContext {
        private UUID paymentId;
        private UUID merchantId;
        private UUID walletId;
        private BigDecimal amount;
        private String method;
        private String currency;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    class AmlEvaluationResult {
        private boolean passed;
        private String alertId;
        private String severity;
    }
}
