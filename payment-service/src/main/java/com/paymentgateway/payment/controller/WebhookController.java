package com.paymentgateway.payment.controller;

import com.paymentgateway.payment.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/webhooks")
@RequiredArgsConstructor
public class WebhookController {

    private final PaymentService paymentService;

    @PostMapping("/stripe")
    public ResponseEntity<Void> stripeWebhook(
            @RequestBody String payload,
            HttpServletRequest request) {

        Map<String, String> headers = extractHeaders(request);
        processCallbackAsync("stripe", payload, headers);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/momo")
    public ResponseEntity<Void> momoWebhook(
            @RequestBody String payload,
            HttpServletRequest request) {

        Map<String, String> headers = extractHeaders(request);
        processCallbackAsync("momo", payload, headers);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/zalopay")
    public ResponseEntity<Void> zalopayWebhook(
            @RequestBody String payload,
            HttpServletRequest request) {

        Map<String, String> headers = extractHeaders(request);
        processCallbackAsync("zalopay", payload, headers);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/vnpay")
    public ResponseEntity<Void> vnpayWebhook(
            @RequestBody String payload,
            HttpServletRequest request) {

        Map<String, String> headers = extractHeaders(request);
        processCallbackAsync("vnpay", payload, headers);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/crypto")
    public ResponseEntity<Void> cryptoWebhook(
            @RequestBody String payload,
            HttpServletRequest request) {

        Map<String, String> headers = extractHeaders(request);
        processCallbackAsync("crypto", payload, headers);
        return ResponseEntity.ok().build();
    }

    private void processCallbackAsync(String provider, String payload, Map<String, String> headers) {
        try {
            paymentService.handleProviderCallback(provider, payload, headers);
        } catch (Exception e) {
            // Swallow exception to ensure 200 is always returned to the provider
            log.error("Error handling {} callback: {}", provider, e.getMessage(), e);
        }
    }

    private Map<String, String> extractHeaders(HttpServletRequest request) {
        return Collections.list(request.getHeaderNames())
                .stream()
                .collect(Collectors.toMap(
                        headerName -> headerName,
                        request::getHeader,
                        (v1, v2) -> v1
                ));
    }
}
