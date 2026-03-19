package com.paymentgateway.admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MerchantSuspendRequest {

    @NotBlank(message = "Reason is required")
    private String reason;
}
