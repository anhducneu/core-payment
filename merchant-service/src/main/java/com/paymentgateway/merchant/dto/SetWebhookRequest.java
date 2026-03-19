package com.paymentgateway.merchant.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

@Data
public class SetWebhookRequest {
    @NotBlank(message = "Webhook URL is required")
    @URL(message = "Must be a valid URL")
    private String webhookUrl;
}
