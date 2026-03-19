package com.paymentgateway.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidSignatureException extends BusinessException {

    public InvalidSignatureException(String provider) {
        super("INVALID_SIGNATURE",
              "Webhook HMAC signature verification failed for provider: " + provider,
              HttpStatus.UNAUTHORIZED);
    }
}
