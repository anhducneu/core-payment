package com.paymentgateway.payment.adapter;

import com.paymentgateway.payment.entity.enums.PaymentMethod;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentGatewayRegistry {

    private final List<PaymentGateway> gateways;

    private Map<PaymentMethod, PaymentGateway> gatewayMap;

    @jakarta.annotation.PostConstruct
    public void init() {
        gatewayMap = gateways.stream()
                .collect(Collectors.toMap(PaymentGateway::supportedMethod, Function.identity()));
        log.info("Registered {} payment gateways: {}", gatewayMap.size(), gatewayMap.keySet());
    }

    public PaymentGateway getGateway(PaymentMethod method) {
        PaymentGateway gateway = gatewayMap.get(method);
        if (gateway == null) {
            throw new IllegalArgumentException("No payment gateway registered for method: " + method);
        }
        if (!gateway.isAvailable()) {
            throw new IllegalStateException("Payment gateway for method " + method + " is currently unavailable");
        }
        return gateway;
    }
}
