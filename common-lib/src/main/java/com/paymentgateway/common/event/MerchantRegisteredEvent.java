package com.paymentgateway.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MerchantRegisteredEvent {
    private String eventId;
    private String merchantId;
    private String businessName;
    private String email;
    private Instant eventTime;
}
