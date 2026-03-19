package com.paymentgateway.common.exception;

import org.springframework.http.HttpStatus;

public class LedgerImbalanceException extends BusinessException {

    public LedgerImbalanceException(String referenceId) {
        super("LEDGER_IMBALANCE",
              "CRITICAL: Double-entry check failed for referenceId: " + referenceId,
              HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
