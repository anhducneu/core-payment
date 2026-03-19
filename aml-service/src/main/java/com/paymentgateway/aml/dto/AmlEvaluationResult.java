package com.paymentgateway.aml.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AmlEvaluationResult {

    private boolean passed;
    private String alertId;
    private String severity;
}
