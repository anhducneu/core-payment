package com.paymentgateway.payment.client.dto;

import lombok.Data;

@Data
public class AmlEvaluateResponse {

    private boolean passed;
    private String alertId;
    private String severity;
}
