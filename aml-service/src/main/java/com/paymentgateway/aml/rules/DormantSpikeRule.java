package com.paymentgateway.aml.rules;

import com.paymentgateway.aml.dto.AmlContext;
import com.paymentgateway.aml.entity.enums.AmlSeverity;
import org.springframework.stereotype.Component;

@Component
public class DormantSpikeRule implements AmlRule {

    @Override
    public String ruleCode() {
        return "DORMANT_SPIKE";
    }

    @Override
    public AmlSeverity severity() {
        return AmlSeverity.MEDIUM;
    }

    @Override
    public boolean evaluate(AmlContext context) {
        // Stub: would detect a dormant account/merchant with sudden transaction spike
        return false;
    }

    @Override
    public String buildDescription(AmlContext context) {
        return String.format("Dormant account spike detected for merchantId=%s walletId=%s",
                context.getMerchantId(), context.getWalletId());
    }
}
