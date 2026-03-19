package com.paymentgateway.payment.adapter;

import com.paymentgateway.common.exception.InvalidSignatureException;
import com.paymentgateway.payment.adapter.dto.PaymentCallback;
import com.paymentgateway.payment.adapter.dto.PaymentRequest;
import com.paymentgateway.payment.adapter.dto.PaymentResponse;
import com.paymentgateway.payment.adapter.dto.RefundRequest;
import com.paymentgateway.payment.entity.enums.PaymentMethod;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.HmacUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Component
public class MoMoAdapter implements PaymentGateway {

    @Value("${payment.momo.partner-code}")
    private String partnerCode;

    @Value("${payment.momo.access-key}")
    private String accessKey;

    @Value("${payment.momo.secret-key}")
    private String secretKey;

    @Value("${payment.momo.create-order-url}")
    private String createOrderUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    private String buildHmacSha256(String data) {
        return HmacUtils.hmacSha256Hex(secretKey, data);
    }

    @Override
    public PaymentResponse createPayment(PaymentRequest request) {
        log.info("MoMo createPayment stub for orderId={}", request.getOrderId());
        // Stub: build raw signature and POST to MoMo API
        String rawSignature = "accessKey=" + accessKey
                + "&amount=" + request.getAmount().toPlainString()
                + "&orderId=" + request.getOrderId()
                + "&partnerCode=" + partnerCode;
        String signature = buildHmacSha256(rawSignature);
        log.debug("MoMo signature: {}", signature);

        return PaymentResponse.builder()
                .providerRef("momo-" + request.getOrderId())
                .paymentUrl("https://test-payment.momo.vn/pay?orderId=" + request.getOrderId())
                .status("PENDING")
                .build();
    }

    @Override
    public PaymentCallback parseCallback(String payload, Map<String, String> headers) {
        log.info("MoMo parseCallback stub");
        // Stub: verify HMAC signature from MoMo callback
        return PaymentCallback.builder()
                .rawPayload(payload)
                .status("COMPLETED")
                .build();
    }

    @Override
    public PaymentResponse queryPayment(String providerRef) {
        log.info("MoMo queryPayment stub for ref={}", providerRef);
        return PaymentResponse.builder()
                .providerRef(providerRef)
                .status("PENDING")
                .build();
    }

    @Override
    public PaymentResponse refund(RefundRequest request) {
        log.info("MoMo refund stub for ref={}", request.getProviderRef());
        return PaymentResponse.builder()
                .providerRef(request.getProviderRef())
                .status("REFUNDED")
                .build();
    }

    @Override
    public PaymentMethod supportedMethod() {
        return PaymentMethod.MOMO;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }
}
