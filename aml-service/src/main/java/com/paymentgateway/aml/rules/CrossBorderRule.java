package com.paymentgateway.aml.rules;

import com.paymentgateway.aml.dto.AmlContext;
import com.paymentgateway.aml.entity.enums.AmlSeverity;
import org.springframework.stereotype.Component;

@Component
public class CrossBorderRule implements AmlRule {

    @Override
    public String ruleCode() {
        return "CROSS_BORDER";
    }

    @Override
    public AmlSeverity severity() {
        return AmlSeverity.LOW;
    }

    @Override
    public boolean evaluate(AmlContext context) {
        // Trigger for any non-VND currency
        return context.getCurrency() != null && !"VND".equalsIgnoreCase(context.getCurrency());
    }

    @Override
    public String buildDescription(AmlContext context) {
        return String.format("Cross-border transaction detected: currency=%s for merchantId=%s",
                context.getCurrency(), context.getMerchantId());
    }
}
