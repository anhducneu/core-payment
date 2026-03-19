package com.paymentgateway.payment.adapter;

import com.paymentgateway.payment.adapter.dto.PaymentCallback;
import com.paymentgateway.payment.adapter.dto.PaymentRequest;
import com.paymentgateway.payment.adapter.dto.PaymentResponse;
import com.paymentgateway.payment.adapter.dto.RefundRequest;
import com.paymentgateway.payment.entity.enums.PaymentMethod;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
public class VNPayAdapter implements PaymentGateway {

    @Override
    public PaymentResponse createPayment(PaymentRequest request) {
        log.info("VNPay createPayment stub for orderId={}", request.getOrderId());
        return PaymentResponse.builder()
                .providerRef("vnpay-" + request.getOrderId())
                .paymentUrl("https://sandbox.vnpayment.vn/pay?orderId=" + request.getOrderId())
                .status("PENDING")
                .build();
    }

    @Override
    public PaymentCallback parseCallback(String payload, Map<String, String> headers) {
        log.info("VNPay parseCallback stub");
        return PaymentCallback.builder()
                .rawPayload(payload)
                .status("COMPLETED")
                .build();
    }

    @Override
    public PaymentResponse queryPayment(String providerRef) {
        log.info("VNPay queryPayment stub for ref={}", providerRef);
        return PaymentResponse.builder()
                .providerRef(providerRef)
                .status("PENDING")
                .build();
    }

    @Override
    public PaymentResponse refund(RefundRequest request) {
        log.info("VNPay refund stub for ref={}", request.getProviderRef());
        return PaymentResponse.builder()
                .providerRef(request.getProviderRef())
                .status("REFUNDED")
                .build();
    }

    @Override
    public PaymentMethod supportedMethod() {
        return PaymentMethod.VNPAY;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }
}
