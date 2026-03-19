package com.paymentgateway.wallet.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class TransferRequest {

    @NotNull(message = "Recipient user ID is required")
    private UUID toUserId;

    @NotNull(message = "Amount is required")
    private BigDecimal amount;
}
