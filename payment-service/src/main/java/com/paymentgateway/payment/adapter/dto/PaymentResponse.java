package com.paymentgateway.payment.adapter.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PaymentResponse {

    private String providerRef;
    private String paymentUrl;
    private String qrCode;
    private String status;
}
