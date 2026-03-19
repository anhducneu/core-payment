package com.paymentgateway.aml.rules;

import com.paymentgateway.aml.dto.AmlContext;
import com.paymentgateway.aml.entity.enums.AmlSeverity;

public interface AmlRule {

    String ruleCode();

    AmlSeverity severity();

    boolean evaluate(AmlContext context);

    String buildDescription(AmlContext context);
}
