package com.paymentgateway.aml.rules;

import com.paymentgateway.aml.dto.AmlContext;
import com.paymentgateway.aml.entity.enums.AmlSeverity;
import org.springframework.stereotype.Component;

@Component
public class RapidSmallTxRule implements AmlRule {

    @Override
    public String ruleCode() {
        return "RAPID_SMALL_TX";
    }

    @Override
    public AmlSeverity severity() {
        return AmlSeverity.HIGH;
    }

    @Override
    public boolean evaluate(AmlContext context) {
        // Stub: would check > 10 transactions in 10 mins using transaction pattern tracking
        return false;
    }

    @Override
    public String buildDescription(AmlContext context) {
        return String.format("Rapid small transaction pattern detected for merchantId=%s",
                context.getMerchantId());
    }
}
