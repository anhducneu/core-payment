package com.paymentgateway.aml.rules;

import com.paymentgateway.aml.dto.AmlContext;
import com.paymentgateway.aml.entity.enums.AmlSeverity;
import org.springframework.stereotype.Component;

@Component
public class NewMerchantHighVolRule implements AmlRule {

    @Override
    public String ruleCode() {
        return "NEW_MERCHANT_HIGH_VOL";
    }

    @Override
    public AmlSeverity severity() {
        return AmlSeverity.HIGH;
    }

    @Override
    public boolean evaluate(AmlContext context) {
        // Stub: would check if merchant is new (< 30 days) and has unusually high transaction volume
        return false;
    }

    @Override
    public String buildDescription(AmlContext context) {
        return String.format("New merchant with high transaction volume detected for merchantId=%s",
                context.getMerchantId());
    }
}
