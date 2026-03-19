package com.paymentgateway.aml.controller;

import com.paymentgateway.aml.dto.AmlContext;
import com.paymentgateway.aml.dto.AmlEvaluationResult;
import com.paymentgateway.aml.service.AmlService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/aml")
@RequiredArgsConstructor
@Slf4j
public class InternalAmlController {

    private final AmlService amlService;

    @PostMapping("/evaluate")
    public ResponseEntity<AmlEvaluationResult> evaluate(@RequestBody AmlContext context) {
        log.info("Internal AML evaluate request: merchantId={}, amount={}",
                context.getMerchantId(), context.getAmount());
        AmlEvaluationResult result = amlService.evaluate(context);
        return ResponseEntity.ok(result);
    }
}
