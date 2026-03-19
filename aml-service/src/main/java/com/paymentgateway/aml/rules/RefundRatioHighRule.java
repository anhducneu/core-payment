package com.paymentgateway.aml.rules;

import com.paymentgateway.aml.dto.AmlContext;
import com.paymentgateway.aml.entity.enums.AmlSeverity;
import org.springframework.stereotype.Component;

@Component
public class RefundRatioHighRule implements AmlRule {

    @Override
    public String ruleCode() {
        return "REFUND_RATIO_HIGH";
    }

    @Override
    public AmlSeverity severity() {
        return AmlSeverity.MEDIUM;
    }

    @Override
    public boolean evaluate(AmlContext context) {
        // Stub: would check if refund ratio exceeds threshold (e.g., > 20%)
        return false;
    }

    @Override
    public String buildDescription(AmlContext context) {
        return String.format("High refund ratio detected for merchantId=%s", context.getMerchantId());
    }
}
