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
public class CryptoAdapter implements PaymentGateway {

    @Value("${payment.coinbase.api-key}")
    private String apiKey;

    @Value("${payment.coinbase.webhook-secret}")
    private String webhookSecret;

    @Value("${payment.coinbase.create-charge-url}")
    private String createChargeUrl;

    @Override
    public PaymentResponse createPayment(PaymentRequest request) {
        log.info("Crypto (Coinbase) createPayment stub for orderId={}", request.getOrderId());
        return PaymentResponse.builder()
                .providerRef("coinbase-" + request.getOrderId())
                .paymentUrl("https://commerce.coinbase.com/charges/" + request.getOrderId())
                .status("PENDING")
                .build();
    }

    @Override
    public PaymentCallback parseCallback(String payload, Map<String, String> headers) {
        log.info("Crypto (Coinbase) parseCallback stub");
        return PaymentCallback.builder()
                .rawPayload(payload)
                .status("COMPLETED")
                .build();
    }

    @Override
    public PaymentResponse queryPayment(String providerRef) {
        log.info("Crypto (Coinbase) queryPayment stub for ref={}", providerRef);
        return PaymentResponse.builder()
                .providerRef(providerRef)
                .status("PENDING")
                .build();
    }

    @Override
    public PaymentResponse refund(RefundRequest request) {
        log.info("Crypto (Coinbase) refund stub for ref={}", request.getProviderRef());
        // Crypto refunds are typically manual / not supported by all providers
        return PaymentResponse.builder()
                .providerRef(request.getProviderRef())
                .status("REFUNDED")
                .build();
    }

    @Override
    public PaymentMethod supportedMethod() {
        return PaymentMethod.CRYPTO;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }
}
