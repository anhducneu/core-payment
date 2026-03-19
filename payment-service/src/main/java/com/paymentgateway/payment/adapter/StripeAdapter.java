package com.paymentgateway.payment.adapter;

import com.paymentgateway.common.exception.InvalidSignatureException;
import com.paymentgateway.payment.adapter.dto.PaymentCallback;
import com.paymentgateway.payment.adapter.dto.PaymentRequest;
import com.paymentgateway.payment.adapter.dto.PaymentResponse;
import com.paymentgateway.payment.adapter.dto.RefundRequest;
import com.paymentgateway.payment.entity.enums.PaymentMethod;
import com.stripe.Stripe;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.net.Webhook;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.RefundCreateParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Slf4j
@Component
public class StripeAdapter implements PaymentGateway {

    @Value("${payment.stripe.secret-key}")
    private String secretKey;

    @Value("${payment.stripe.webhook-secret}")
    private String webhookSecret;

    @Override
    public PaymentResponse createPayment(PaymentRequest request) {
        try {
            Stripe.apiKey = secretKey;

            long amountInCents = request.getAmount()
                    .multiply(BigDecimal.valueOf(100))
                    .longValue();

            PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                    .setAmount(amountInCents)
                    .setCurrency(request.getCurrency().toLowerCase())
                    .setDescription(request.getDescription())
                    .putMetadata("merchantId", request.getMerchantId().toString())
                    .putMetadata("orderId", request.getOrderId())
                    .putMetadata("idempotencyKey", request.getIdempotencyKey())
                    .build();

            PaymentIntent intent = PaymentIntent.create(params);

            return PaymentResponse.builder()
                    .providerRef(intent.getId())
                    .paymentUrl(intent.getClientSecret())
                    .status(intent.getStatus())
                    .build();
        } catch (StripeException e) {
            log.error("Stripe createPayment failed: {}", e.getMessage(), e);
            throw new RuntimeException("Stripe payment creation failed: " + e.getMessage(), e);
        }
    }

    @Override
    public PaymentCallback parseCallback(String payload, Map<String, String> headers) {
        String sigHeader = headers.get("stripe-signature");
        if (sigHeader == null) {
            sigHeader = headers.get("Stripe-Signature");
        }

        Event event;
        try {
            event = Webhook.constructEvent(payload, sigHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            log.error("Stripe webhook signature verification failed", e);
            throw new InvalidSignatureException("stripe");
        }

        String providerRef = null;
        String status = null;
        BigDecimal amount = null;
        String currency = null;

        if (event.getDataObjectDeserializer().getObject().isPresent()) {
            Object stripeObject = event.getDataObjectDeserializer().getObject().get();
            if (stripeObject instanceof PaymentIntent intent) {
                providerRef = intent.getId();
                status = intent.getStatus();
                amount = BigDecimal.valueOf(intent.getAmount()).divide(BigDecimal.valueOf(100));
                currency = intent.getCurrency();
            }
        }

        return PaymentCallback.builder()
                .providerRef(providerRef)
                .status(status)
                .amount(amount)
                .currency(currency)
                .rawPayload(payload)
                .build();
    }

    @Override
    public PaymentResponse queryPayment(String providerRef) {
        try {
            Stripe.apiKey = secretKey;
            PaymentIntent intent = PaymentIntent.retrieve(providerRef);
            return PaymentResponse.builder()
                    .providerRef(intent.getId())
                    .status(intent.getStatus())
                    .build();
        } catch (StripeException e) {
            log.error("Stripe queryPayment failed for ref {}: {}", providerRef, e.getMessage(), e);
            throw new RuntimeException("Stripe query failed: " + e.getMessage(), e);
        }
    }

    @Override
    public PaymentResponse refund(RefundRequest request) {
        try {
            Stripe.apiKey = secretKey;

            long amountInCents = request.getAmount()
                    .multiply(BigDecimal.valueOf(100))
                    .longValue();

            RefundCreateParams params = RefundCreateParams.builder()
                    .setPaymentIntent(request.getProviderRef())
                    .setAmount(amountInCents)
                    .build();

            Refund refund = Refund.create(params);

            return PaymentResponse.builder()
                    .providerRef(refund.getId())
                    .status(refund.getStatus())
                    .build();
        } catch (StripeException e) {
            log.error("Stripe refund failed for ref {}: {}", request.getProviderRef(), e.getMessage(), e);
            throw new RuntimeException("Stripe refund failed: " + e.getMessage(), e);
        }
    }

    @Override
    public PaymentMethod supportedMethod() {
        return PaymentMethod.CARD;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }
}
