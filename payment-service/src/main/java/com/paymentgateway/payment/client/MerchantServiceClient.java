package com.paymentgateway.payment.client;

import com.paymentgateway.payment.client.dto.MerchantInfoDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.UUID;

@FeignClient(name = "merchant-service", url = "${services.merchant.url}")
public interface MerchantServiceClient {

    @GetMapping("/internal/merchants/{id}")
    MerchantInfoDto getMerchantById(
            @PathVariable("id") UUID id,
            @RequestHeader("X-Internal-Service-Key") String internalServiceKey
    );
}
