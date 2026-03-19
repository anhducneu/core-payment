package com.paymentgateway.payment.adapter;

import com.paymentgateway.payment.adapter.dto.PaymentCallback;
import com.paymentgateway.payment.adapter.dto.PaymentRequest;
import com.paymentgateway.payment.adapter.dto.PaymentResponse;
import com.paymentgateway.payment.adapter.dto.RefundRequest;
import com.paymentgateway.payment.entity.enums.PaymentMethod;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
public class ZaloPayAdapter implements PaymentGateway {

    @Value("${payment.zalopay.app-id}")
    private String appId;

    @Value("${payment.zalopay.key1}")
    private String key1;

    @Value("${payment.zalopay.key2}")
    private String key2;

    @Value("${payment.zalopay.create-order-url}")
    private String createOrderUrl;

    @Override
    public PaymentResponse createPayment(PaymentRequest request) {
        log.info("ZaloPay createPayment stub for orderId={}", request.getOrderId());
        return PaymentResponse.builder()
                .providerRef("zalopay-" + request.getOrderId())
                .paymentUrl("https://sb-openapi.zalopay.vn/pay?orderId=" + request.getOrderId())
                .status("PENDING")
                .build();
    }

    @Override
    public PaymentCallback parseCallback(String payload, Map<String, String> headers) {
        log.info("ZaloPay parseCallback stub");
        return PaymentCallback.builder()
                .rawPayload(payload)
                .status("COMPLETED")
                .build();
    }

    @Override
    public PaymentResponse queryPayment(String providerRef) {
        log.info("ZaloPay queryPayment stub for ref={}", providerRef);
        return PaymentResponse.builder()
                .providerRef(providerRef)
                .status("PENDING")
                .build();
    }

    @Override
    public PaymentResponse refund(RefundRequest request) {
        log.info("ZaloPay refund stub for ref={}", request.getProviderRef());
        return PaymentResponse.builder()
                .providerRef(request.getProviderRef())
                .status("REFUNDED")
                .build();
    }

    @Override
    public PaymentMethod supportedMethod() {
        return PaymentMethod.ZALOPAY;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }
}
