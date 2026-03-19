package com.paymentgateway.common.exception;

import org.springframework.http.HttpStatus;

public class InsufficientFundsException extends BusinessException {

    public InsufficientFundsException(String message) {
        super("INSUFFICIENT_BALANCE", message, HttpStatus.UNPROCESSABLE_ENTITY);
    }
}
