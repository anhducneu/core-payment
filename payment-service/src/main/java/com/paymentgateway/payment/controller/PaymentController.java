package com.paymentgateway.payment.controller;

import com.paymentgateway.common.dto.ApiResponse;
import com.paymentgateway.payment.dto.PaymentCreateRequest;
import com.paymentgateway.payment.dto.PaymentResponseDto;
import com.paymentgateway.payment.dto.RefundRequest;
import com.paymentgateway.payment.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    public ResponseEntity<ApiResponse<PaymentResponseDto>> createPayment(
            @Valid @RequestBody PaymentCreateRequest request,
            @RequestHeader("X-Merchant-Id") UUID merchantId) {

        log.info("Create payment request from merchantId={}, orderId={}", merchantId, request.getOrderId());
        PaymentResponseDto response = paymentService.createPayment(request, merchantId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PaymentResponseDto>> getPayment(
            @PathVariable UUID id,
            @RequestHeader("X-Merchant-Id") UUID merchantId) {

        log.info("Get payment id={} for merchantId={}", id, merchantId);
        PaymentResponseDto response = paymentService.queryPayment(id, merchantId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<PaymentResponseDto>> cancelPayment(
            @PathVariable UUID id,
            @RequestHeader("X-Merchant-Id") UUID merchantId) {

        log.info("Cancel payment id={} for merchantId={}", id, merchantId);
        PaymentResponseDto response = paymentService.cancelPayment(id, merchantId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/{id}/refund")
    public ResponseEntity<ApiResponse<PaymentResponseDto>> refundPayment(
            @PathVariable UUID id,
            @Valid @RequestBody RefundRequest refundRequest,
            @RequestHeader("X-Merchant-Id") UUID merchantId) {

        log.info("Refund payment id={} for merchantId={}, amount={}", id, merchantId, refundRequest.getAmount());
        PaymentResponseDto response = paymentService.refund(id, refundRequest.getAmount(), merchantId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
