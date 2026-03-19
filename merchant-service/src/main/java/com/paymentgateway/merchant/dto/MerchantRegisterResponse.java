package com.paymentgateway.merchant.dto;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class MerchantRegisterResponse {
    private UUID merchantId;
    private String businessName;
    private String email;
    private String status;
    private ApiKeyPairDto sandboxKeys;
    private String message;
}
