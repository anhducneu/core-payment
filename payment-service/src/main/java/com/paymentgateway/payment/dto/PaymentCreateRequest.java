package com.paymentgateway.payment.dto;

import com.paymentgateway.payment.entity.enums.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

@Data
public class PaymentCreateRequest {

    @NotBlank
    private String orderId;

    @NotNull
    @Positive
    private BigDecimal amount;

    @NotBlank
    private String currency;

    @NotNull
    private PaymentMethod method;

    private String description;

    private String returnUrl;

    private Map<String, Object> metadata;
}
