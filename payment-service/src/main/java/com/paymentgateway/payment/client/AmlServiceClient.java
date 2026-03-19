package com.paymentgateway.payment.client;

import com.paymentgateway.payment.client.dto.AmlEvaluateRequest;
import com.paymentgateway.payment.client.dto.AmlEvaluateResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "aml-service", url = "${services.aml.url}")
public interface AmlServiceClient {

    @PostMapping("/internal/aml/evaluate")
    AmlEvaluateResponse evaluate(
            @RequestBody AmlEvaluateRequest request,
            @RequestHeader("X-Internal-Service-Key") String internalServiceKey
    );
}
