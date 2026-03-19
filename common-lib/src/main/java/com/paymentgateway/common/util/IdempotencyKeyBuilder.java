package com.paymentgateway.common.util;

public class IdempotencyKeyBuilder {

    private IdempotencyKeyBuilder() {}

    /**
     * Build idempotency key in format: {service}:{action}:{id}
     */
    public static String build(String service, String action, String id) {
        return service + ":" + action + ":" + id;
    }

    public static String forPaymentCompleted(String paymentId) {
        return build("ledger", "payment-completed", paymentId);
    }

    public static String forPaymentRefunded(String refundId) {
        return build("ledger", "payment-refunded", refundId);
    }

    public static String forWalletTransfer(String paymentId) {
        return build("ledger", "wallet-transfer", paymentId);
    }

    public static String forWalletTopup(String eventId) {
        return build("ledger", "wallet-topup", eventId);
    }

    public static String forSettlementCompleted(String settlementId) {
        return build("ledger", "settlement-completed", settlementId);
    }

    public static String forProviderWebhook(String provider, String providerRef) {
        return build(provider, "webhook", providerRef);
    }
}
