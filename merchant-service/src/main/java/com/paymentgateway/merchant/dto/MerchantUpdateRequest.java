package com.paymentgateway.merchant.dto;

import lombok.Data;

@Data
public class MerchantUpdateRequest {
    private String phone;
    private String bankAccount;
    private String country;
}
