package com.paymentgateway.payment.dto;

import com.paymentgateway.payment.entity.enums.PaymentMethod;
import com.paymentgateway.payment.entity.enums.PaymentStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
public class PaymentResponseDto {

    private UUID id;
    private UUID merchantId;
    private String orderId;
    private PaymentMethod method;
    private PaymentStatus status;
    private BigDecimal amount;
    private String currency;
    private BigDecimal feeAmount;
    private BigDecimal netAmount;
    private String providerRef;
    private String paymentUrl;
    private String qrCode;
    private Instant expiresAt;
    private Instant paidAt;
    private Instant createdAt;
}
