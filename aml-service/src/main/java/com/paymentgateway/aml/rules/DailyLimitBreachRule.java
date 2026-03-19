package com.paymentgateway.aml.rules;

import com.paymentgateway.aml.dto.AmlContext;
import com.paymentgateway.aml.entity.enums.AmlSeverity;
import org.springframework.stereotype.Component;

@Component
public class DailyLimitBreachRule implements AmlRule {

    @Override
    public String ruleCode() {
        return "DAILY_LIMIT_BREACH";
    }

    @Override
    public AmlSeverity severity() {
        return AmlSeverity.MEDIUM;
    }

    @Override
    public boolean evaluate(AmlContext context) {
        // Stub: would check if daily aggregate exceeds 500,000,000
        return false;
    }

    @Override
    public String buildDescription(AmlContext context) {
        return String.format("Daily transaction limit breach detected for merchantId=%s",
                context.getMerchantId());
    }
}
