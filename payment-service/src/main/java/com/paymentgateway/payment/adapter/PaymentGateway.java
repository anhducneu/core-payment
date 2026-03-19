package com.paymentgateway.payment.adapter;

import com.paymentgateway.payment.adapter.dto.PaymentCallback;
import com.paymentgateway.payment.adapter.dto.PaymentRequest;
import com.paymentgateway.payment.adapter.dto.PaymentResponse;
import com.paymentgateway.payment.adapter.dto.RefundRequest;
import com.paymentgateway.payment.entity.enums.PaymentMethod;

import java.util.Map;

public interface PaymentGateway {

    PaymentResponse createPayment(PaymentRequest request);

    PaymentCallback parseCallback(String payload, Map<String, String> headers);

    PaymentResponse queryPayment(String providerRef);

    PaymentResponse refund(RefundRequest request);

    PaymentMethod supportedMethod();

    boolean isAvailable();
}
