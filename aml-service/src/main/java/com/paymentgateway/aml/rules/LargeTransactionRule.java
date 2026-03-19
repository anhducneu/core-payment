package com.paymentgateway.aml.rules;

import com.paymentgateway.aml.dto.AmlContext;
import com.paymentgateway.aml.entity.enums.AmlSeverity;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class LargeTransactionRule implements AmlRule {

    private static final BigDecimal THRESHOLD = new BigDecimal("50000000");

    @Override
    public String ruleCode() {
        return "LARGE_TRANSACTION";
    }

    @Override
    public AmlSeverity severity() {
        return AmlSeverity.HIGH;
    }

    @Override
    public boolean evaluate(AmlContext context) {
        return context.getAmount() != null && context.getAmount().compareTo(THRESHOLD) > 0;
    }

    @Override
    public String buildDescription(AmlContext context) {
        return String.format("Large transaction detected: amount=%s exceeds threshold=%s for merchantId=%s",
                context.getAmount(), THRESHOLD, context.getMerchantId());
    }
}
