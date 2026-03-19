package com.paymentgateway.merchant.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "merchant_balance")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MerchantBalance {

    @Id
    @Column(name = "merchant_id")
    private UUID merchantId;

    @Column(name = "available", nullable = false, precision = 15, scale = 2)
    private BigDecimal available;

    @Column(name = "pending", nullable = false, precision = 15, scale = 2)
    private BigDecimal pending;

    @Column(name = "reserved", nullable = false, precision = 15, scale = 2)
    private BigDecimal reserved;

    @Column(name = "currency", nullable = false)
    private String currency;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
