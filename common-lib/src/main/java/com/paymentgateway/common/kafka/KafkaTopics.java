package com.paymentgateway.common.kafka;

public class KafkaTopics {

    private KafkaTopics() {}

    public static final String PAYMENT_CREATED = "payment.created";
    public static final String PAYMENT_COMPLETED = "payment.completed";
    public static final String PAYMENT_FAILED = "payment.failed";
    public static final String PAYMENT_REFUNDED = "payment.refunded";
    public static final String PAYMENT_CANCELLED = "payment.cancelled";

    public static final String WALLET_TOPUP = "wallet.topup";
    public static final String WALLET_TRANSFER = "wallet.transfer";
    public static final String WALLET_WITHDRAWAL = "wallet.withdrawal";

    public static final String MERCHANT_REGISTERED = "merchant.registered";
    public static final String MERCHANT_KYB_APPROVED = "merchant.kyb.approved";
    public static final String MERCHANT_SUSPENDED = "merchant.suspended";

    public static final String AML_ALERT_CREATED = "aml.alert.created";

    public static final String SETTLEMENT_COMPLETED = "settlement.completed";
    public static final String LEDGER_ENTRY_CREATED = "ledger.entry.created";
}
