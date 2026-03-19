package com.paymentgateway.merchant.entity;

import com.paymentgateway.merchant.entity.enums.KybStatus;
import com.paymentgateway.merchant.entity.enums.MerchantStatus;
import com.paymentgateway.merchant.entity.enums.MerchantTier;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "merchant")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Merchant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "business_name", nullable = false)
    private String businessName;

    @Column(name = "email", nullable = false, unique = true)
    private String email;

    @Column(name = "phone")
    private String phone;

    @Column(name = "country", nullable = false)
    private String country;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private MerchantStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "kyb_status", nullable = false)
    private KybStatus kybStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "tier", nullable = false)
    private MerchantTier tier;

    @Column(name = "webhook_url")
    private String webhookUrl;

    @Column(name = "webhook_secret", nullable = false)
    private String webhookSecret;

    @Column(name = "fee_percent", nullable = false, precision = 5, scale = 4)
    private BigDecimal feePercent;

    @Column(name = "settlement_days", nullable = false)
    private int settlementDays;

    @Column(name = "bank_account")
    private String bankAccount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
