package com.paymentgateway.common.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends BusinessException {

    public ResourceNotFoundException(String resource, String id) {
        super("RESOURCE_NOT_FOUND",
              resource + " with id " + id + " not found",
              HttpStatus.NOT_FOUND);
    }
}
