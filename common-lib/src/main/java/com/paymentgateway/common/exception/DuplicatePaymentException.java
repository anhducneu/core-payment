package com.paymentgateway.common.exception;

import org.springframework.http.HttpStatus;

public class DuplicatePaymentException extends BusinessException {

    public DuplicatePaymentException(String idempotencyKey) {
        super("DUPLICATE_PAYMENT",
              "Payment with idempotency key " + idempotencyKey + " already processed",
              HttpStatus.CONFLICT);
    }
}
