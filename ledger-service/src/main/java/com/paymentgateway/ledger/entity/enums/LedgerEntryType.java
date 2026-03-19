package com.paymentgateway.ledger.entity.enums;

public enum LedgerEntryType {
    WALLET_DEBIT,
    MERCHANT_CREDIT,
    FEE_CREDIT,
    PENDING_RELEASE,
    SETTLEMENT_DEBIT,
    REFUND_DEBIT,
    FEE_REVERSAL,
    WALLET_REFUND_CREDIT,
    ACQUIRING_CREDIT,
    ACQUIRING_DEBIT,
    ADJUSTMENT
}
