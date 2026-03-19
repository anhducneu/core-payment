package com.paymentgateway.merchant.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ApiKeyPairDto {
    private String publicKey;
    private String secretKey;
    private String environment;
    private String note;
}
