# Payment Gateway System — Requirements Document
# Microservices Architecture
**Version:** 1.0  
**Date:** March 2026  
**Status:** DRAFT — For Claude Code Implementation  
**Migration Tool:** Liquibase (XML changelog format)  
**Communication:** Kafka (async) + REST (sync)  
**DB Strategy:** Each service owns its own database  

---

## Table of Contents
1. [Project Overview](#1-project-overview)
2. [Microservices Architecture](#2-microservices-architecture)
3. [Project Structure](#3-project-structure)
4. [Kafka Topics & Events](#4-kafka-topics--events)
5. [REST Communication Between Services](#5-rest-communication-between-services)
6. [Database Schemas (Per Service)](#6-database-schemas-per-service)
7. [API Specification](#7-api-specification)
8. [Core Service Requirements](#8-core-service-requirements)
9. [Security Requirements](#9-security-requirements)
10. [Transaction Flows](#10-transaction-flows)
11. [Testing Requirements](#11-testing-requirements)
12. [Implementation Order](#12-implementation-order)
13. [Configuration Reference](#13-configuration-reference)
14. [Claude Code Instructions](#14-claude-code-instructions)

---

## 1. Project Overview

### 1.1 Purpose
Build a Payment Gateway system using microservices architecture.
The system supports multiple payment methods, merchant management, double-entry ledger accounting,
AML compliance, consumer wallets, and automated daily settlement.

### 1.2 System Components

| Service               | Port | Description |
|-----------------------|------|-------------|
| api-gateway           | 8080 | Entry point — auth, rate limiting, routing to services |
| merchant-service      | 8081 | Merchant onboarding, KYB, API key management, balances |
| payment-service       | 8082 | Payment creation, provider adapters, webhook ingestion |
| ledger-service        | 8083 | Double-entry bookkeeping, account management |
| wallet-service        | 8084 | Consumer wallet, top-up, transfer, On-Us payments |
| settlement-service    | 8085 | Daily merchant payout, pending fund release |
| aml-service           | 8086 | AML rules engine, fraud detection, alert management |
| notification-service  | 8087 | Merchant webhook delivery, email, SMS notifications |
| admin-service         | 8088 | Internal ops — KYB review, AML management, reports |

### 1.3 Technology Stack

| Layer             | Technology                          | Purpose |
|-------------------|-------------------------------------|---------|
| Backend           | Java 17 + Spring Boot 3.x           | All microservices |
| API Gateway       | Spring Cloud Gateway                | Routing, auth, rate limiting |
| Service Discovery | Static endpoint configuration       | Service URL per environment |
| Database          | PostgreSQL 15 (one DB per service)  | Primary data store |
| Cache             | Redis 7                             | Sessions, rate limiting, idempotency |
| Message Broker    | Apache Kafka                        | Async events between services |
| Migration         | **Liquibase (XML changelog format)**| DB version control per service |
| Payment Providers | Stripe, MoMo, ZaloPay, VNPay, Coinbase | Payment processing |
| Security          | Spring Security + JWT + API Key     | Authentication & authorization |
| Testing           | JUnit 5 + Mockito + TestContainers  | Unit & integration tests |
| Build             | Maven (parent POM + modules)        | Multi-module project |
| Container         | Docker + Docker Compose             | Local development |

---

## 2. Microservices Architecture

### 2.1 High-Level Diagram

```
External Clients (Merchants, Consumers, Admins)
                        │
                        ▼
              ┌─────────────────┐
              │   API Gateway   │  :8080
              │  (Spring Cloud) │  - JWT/API Key auth
              │                 │  - Rate limiting
              │                 │  - Route to services
              └────────┬────────┘
                       │
     ┌─────────────────┼──────────────────────────┐
     │                 │                           │
     ▼                 ▼                           ▼
┌──────────┐    ┌──────────────┐           ┌──────────────┐
│ Merchant │    │   Payment    │           │    Wallet    │
│ Service  │    │   Service    │           │   Service    │
│  :8081   │    │    :8082     │           │    :8084     │
│  own DB  │    │    own DB    │           │    own DB    │
└──────────┘    └──────┬───────┘           └──────┬───────┘
                       │                          │
                       └──────────┬───────────────┘
                                  │ Kafka Events
                    ┌─────────────┼─────────────────┐
                    ▼             ▼                  ▼
             ┌───────────┐ ┌──────────┐    ┌──────────────┐
             │  Ledger   │ │   AML    │    │Notification  │
             │  Service  │ │ Service  │    │   Service    │
             │   :8083   │ │  :8086   │    │    :8087     │
             │   own DB  │ │  own DB  │    │    own DB    │
             └───────────┘ └──────────┘    └──────────────┘
                    │
                    ▼
           ┌─────────────────┐
           │   Settlement    │
           │    Service      │
           │     :8085       │
           │     own DB      │
           └─────────────────┘
```

### 2.2 Communication Patterns

```
Sync (REST) — when response needed immediately:
  api-gateway      → merchant-service   (validate merchant)
  api-gateway      → payment-service    (create payment)
  payment-service  → merchant-service   (get merchant fee/config)
  payment-service  → ledger-service     (check balance for refund)
  wallet-service   → ledger-service     (check wallet balance)
  admin-service    → merchant-service   (approve KYB)
  admin-service    → aml-service        (resolve alert)

Async (Kafka) — fire and forget, eventual consistency:
  payment-service  → ledger-service     (payment.completed → update ledger)
  payment-service  → aml-service        (payment.created → check AML)
  payment-service  → notification-service (payment.completed → notify merchant)
  wallet-service   → ledger-service     (wallet.topup → update ledger)
  ledger-service   → settlement-service (ledger.entry.created → track for settlement)
  aml-service      → notification-service (aml.alert.created → notify ops)
  admin-service    → merchant-service   (merchant.kyb.approved → generate live keys)
```

---

## 3. Project Structure

```
payment-gateway/
├── pom.xml                          ← parent POM with shared deps
├── docker-compose.yml               ← local dev environment
├── .env.example                     ← environment variables template
├── docs/
│   └── REQUIREMENTS.md              ← this file
│
├── api-gateway/
│   ├── pom.xml
│   └── src/
│       └── main/java/com/paymentgateway/gateway/
│           ├── config/
│           │   ├── GatewayConfig.java       ← routes config
│           │   ├── SecurityConfig.java      ← JWT filter
│           │   └── RateLimitConfig.java     ← Redis rate limit
│           ├── filter/
│           │   ├── AuthFilter.java          ← validate JWT/API key
│           │   ├── RateLimitFilter.java
│           │   └── LoggingFilter.java
│           └── ApiGatewayApplication.java
│
├── merchant-service/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/paymentgateway/merchant/
│       │   │   ├── config/
│       │   │   ├── controller/
│       │   │   │   ├── MerchantController.java
│       │   │   │   └── InternalMerchantController.java  ← for service-to-service
│       │   │   ├── service/
│       │   │   │   ├── MerchantService.java
│       │   │   │   ├── ApiKeyService.java
│       │   │   │   └── KybService.java
│       │   │   ├── repository/
│       │   │   ├── entity/
│       │   │   ├── dto/
│       │   │   ├── event/               ← Kafka event classes
│       │   │   ├── kafka/               ← Kafka consumers/producers
│       │   │   ├── security/
│       │   │   └── exception/
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/changelog/
│       │           ├── db.changelog-master.xml   ← Liquibase master
│       │           ├── changes/
│       │           │   ├── 001-create-merchant.xml
│       │           │   ├── 002-create-api-key.xml
│       │           │   └── 003-create-kyb-document.xml
│       └── test/
│
├── payment-service/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/paymentgateway/payment/
│       │   │   ├── adapter/             ← payment provider adapters
│       │   │   │   ├── PaymentGateway.java       ← interface
│       │   │   │   ├── PaymentGatewayRegistry.java
│       │   │   │   ├── StripeAdapter.java
│       │   │   │   ├── MoMoAdapter.java
│       │   │   │   ├── ZaloPayAdapter.java
│       │   │   │   ├── VNPayAdapter.java
│       │   │   │   └── CryptoAdapter.java
│       │   │   ├── controller/
│       │   │   │   ├── PaymentController.java
│       │   │   │   └── WebhookController.java
│       │   │   ├── service/
│       │   │   ├── repository/
│       │   │   ├── entity/
│       │   │   ├── dto/
│       │   │   ├── event/
│       │   │   ├── kafka/
│       │   │   ├── outbox/              ← OutboxPoller + OutboxRepository
│       │   │   └── exception/
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/changelog/
│       │           ├── db.changelog-master.xml
│       │           └── changes/
│       │               ├── 001-create-payment.xml
│       │               ├── 002-create-outbox.xml
│       │               └── 003-create-processed-event.xml
│       └── test/
│
├── ledger-service/
│   └── src/main/java/com/paymentgateway/ledger/
│       ├── controller/
│       │   └── InternalLedgerController.java   ← REST for balance queries
│       ├── service/
│       │   ├── LedgerService.java
│       │   └── AccountService.java
│       ├── repository/
│       ├── entity/
│       ├── kafka/                              ← consume payment events
│       └── db/changelog/
│           └── changes/
│               ├── 001-create-account.xml
│               └── 002-create-ledger-entry.xml
│
├── wallet-service/
│   └── src/main/java/com/paymentgateway/wallet/
│       ├── outbox/              ← OutboxPoller (mirrors payment-service)
│       ├── saga/                ← SagaMonitor + SagaCompensationService
│       └── db/changelog/changes/
│           ├── 001-create-consumer-user.xml
│           ├── 002-create-consumer-wallet.xml
│           ├── 003-create-wallet-transaction.xml
│           ├── 004-create-outbox.xml
│           └── 005-create-wallet-transfer-saga.xml
│
├── settlement-service/
│   └── src/main/java/com/paymentgateway/settlement/
│       ├── outbox/              ← OutboxPoller (mirrors payment-service)
│       └── db/changelog/changes/
│           ├── 001-create-settlement.xml
│           ├── 002-create-merchant-transaction.xml
│           └── 003-create-outbox.xml
│
├── aml-service/
│   └── db/changelog/changes/
│       ├── 001-create-aml-alert.xml
│       └── 002-create-aml-rule-config.xml
│
├── notification-service/
│   └── db/changelog/changes/
│       ├── 001-create-merchant-webhook.xml
│       └── 002-create-notification-log.xml
│
└── admin-service/
    └── db/changelog/changes/
        └── 001-create-admin-user.xml
```

---

## 4. Kafka Topics & Events

### 4.1 Topic List

| Topic | Producer | Consumers | Description |
|-------|----------|-----------|-------------|
| `payment.created` | payment-service | aml-service | New payment initiated |
| `payment.completed` | payment-service | ledger-service, notification-service, settlement-service | Payment confirmed by provider |
| `payment.failed` | payment-service | notification-service | Payment failed |
| `payment.refunded` | payment-service | ledger-service, notification-service | Refund issued |
| `payment.cancelled` | payment-service | ledger-service | Payment cancelled |
| `wallet.topup` | wallet-service | ledger-service, aml-service | Consumer topped up wallet |
| `wallet.transfer` | wallet-service | ledger-service, aml-service | On-Us wallet payment |
| `wallet.withdrawal` | wallet-service | ledger-service | Consumer withdrew funds |
| `merchant.registered` | merchant-service | notification-service | New merchant signed up |
| `merchant.kyb.approved` | admin-service | merchant-service, notification-service | KYB approved |
| `merchant.suspended` | admin-service | payment-service, notification-service | Merchant suspended |
| `aml.alert.created` | aml-service | notification-service, admin-service | New AML alert |
| `settlement.completed` | settlement-service | ledger-service, notification-service | Settlement paid out |
| `ledger.entry.created` | ledger-service | settlement-service | New ledger entry for tracking |

### 4.2 Kafka Topic Configuration

```yaml
# All topics must be created with these settings
replication-factor: 3
partitions: 6        # increase for higher throughput
retention: 7 days
enable.idempotence: true
acks: all
```

### 4.3 Event Schemas

```java
// payment.completed event
PaymentCompletedEvent {
  String    eventId          // UUID — for idempotency
  String    paymentId        // internal payment UUID
  String    merchantId       // merchant UUID
  String    orderId          // merchant order reference
  String    method           // CARD, MOMO, etc.
  BigDecimal amount
  BigDecimal feeAmount
  BigDecimal netAmount
  String    currency
  String    providerRef      // Stripe/MoMo transaction ID
  Instant   paidAt
  Instant   eventTime
}

// wallet.transfer event (On-Us)
WalletTransferEvent {
  String    eventId
  String    fromWalletId
  String    toMerchantId
  BigDecimal amount
  BigDecimal feeAmount
  BigDecimal netAmount
  String    currency
  String    paymentId
  Instant   eventTime
}

// aml.alert.created event
AmlAlertCreatedEvent {
  String    eventId
  String    alertId
  String    ruleCode
  String    severity         // LOW, MEDIUM, HIGH, CRITICAL
  String    merchantId
  String    walletId         // nullable
  String    paymentId        // nullable
  String    description
  Instant   eventTime
}

// settlement.completed event
SettlementCompletedEvent {
  String    eventId
  String    settlementId
  String    merchantId
  BigDecimal netAmount
  String    currency
  String    bankAccount
  Instant   settledAt
  Instant   eventTime
}
```

---

## 5. REST Communication Between Services

### 5.1 Internal REST Endpoints

All internal endpoints use header `X-Internal-Service-Key: {shared_secret}` for auth.
Never expose internal endpoints through the API gateway.

#### merchant-service internal endpoints
```
GET  /internal/merchants/{id}
     Response: { id, status, feePercent, webhookUrl, webhookSecret, tier }
     Used by: payment-service, api-gateway

GET  /internal/merchants/{id}/api-key/validate?key={rawKey}
     Response: { valid, merchantId, environment }
     Used by: api-gateway

POST /internal/merchants/{id}/live-keys
     Body: none
     Response: { publicKey, secretKey }
     Used by: admin-service (after KYB approval)
```

#### ledger-service internal endpoints
```
GET  /internal/accounts/{accountId}/balance
     Response: { accountId, balance, currency }
     Used by: payment-service, wallet-service, settlement-service

POST /internal/ledger/entries
     Body: LedgerEntryBatchRequest
     Response: { success, entries[] }
     Used by: payment-service (for refund balance check)
```

#### aml-service internal endpoints
```
POST /internal/aml/evaluate
     Body: { paymentId, merchantId, walletId, amount, method }
     Response: { passed, alertId, severity }
     Used by: payment-service (sync check before processing)
```

### 5.2 Service Client Pattern

Each service that calls another must implement a Feign client or RestTemplate wrapper:

```java
// Example: PaymentService calling MerchantService
@FeignClient(name = "merchant-service", url = "${services.merchant.url}")
public interface MerchantServiceClient {

    @GetMapping("/internal/merchants/{id}")
    MerchantInfoResponse getMerchant(@PathVariable String id,
        @RequestHeader("X-Internal-Service-Key") String serviceKey);
}

// Always handle service unavailability with circuit breaker:
@CircuitBreaker(name = "merchant-service", fallbackMethod = "getMerchantFallback")
public MerchantInfoResponse getMerchant(String id) { ... }
```

---

## 6. Database Schemas (Per Service)

### 6.1 Liquibase Master Changelog Format

Every service MUST have this structure:

```xml
<!-- src/main/resources/db/changelog/db.changelog-master.xml -->
<?xml version="1.0" encoding="UTF-8"?>
<databaseChangeLog
    xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
    xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog
    http://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-4.20.xsd">

    <include file="changes/001-create-{main-table}.xml"
             relativeToChangelogFile="true"/>
    <include file="changes/002-create-{second-table}.xml"
             relativeToChangelogFile="true"/>
</databaseChangeLog>
```

### 6.2 Liquibase Changeset Format (Use This Template)

```xml
<!-- changes/001-create-merchant.xml -->
<?xml version="1.0" encoding="UTF-8"?>
<databaseChangeLog
    xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
    xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog
    http://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-4.20.xsd">

    <changeSet id="001" author="payment-gateway">
        <createTable tableName="merchant">
            <column name="id" type="UUID">
                <constraints primaryKey="true" nullable="false"/>
            </column>
            <column name="business_name" type="VARCHAR(255)">
                <constraints nullable="false"/>
            </column>
            <column name="email" type="VARCHAR(255)">
                <constraints nullable="false" unique="true"/>
            </column>
            <column name="status" type="VARCHAR(20)" defaultValue="PENDING">
                <constraints nullable="false"/>
            </column>
            <column name="created_at" type="TIMESTAMP" defaultValueComputed="NOW()">
                <constraints nullable="false"/>
            </column>
        </createTable>

        <createIndex tableName="merchant" indexName="idx_merchant_email">
            <column name="email"/>
        </createIndex>

        <rollback>
            <dropTable tableName="merchant"/>
        </rollback>
    </changeSet>
</databaseChangeLog>
```

---

### 6.3 merchant-service Schema

#### `db.changelog-master.xml` includes:
- `001-create-merchant.xml`
- `002-create-api-key.xml`
- `003-create-kyb-document.xml`
- `004-create-merchant-balance.xml`
- `005-create-merchant-ledger.xml`

#### merchant table
```
id               UUID         PK
business_name    VARCHAR(255) NOT NULL
email            VARCHAR(255) NOT NULL UNIQUE
phone            VARCHAR(20)
country          VARCHAR(10)  NOT NULL DEFAULT 'VN'
status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                 -- PENDING | ACTIVE | SUSPENDED | TERMINATED
kyb_status       VARCHAR(20)  NOT NULL DEFAULT 'NOT_SUBMITTED'
                 -- NOT_SUBMITTED | SUBMITTED | APPROVED | REJECTED
tier             VARCHAR(20)  NOT NULL DEFAULT 'STARTER'
                 -- STARTER | GROWTH | ENTERPRISE
webhook_url      VARCHAR(500)
webhook_secret   VARCHAR(100) NOT NULL  -- signs webhooks TO merchant
fee_percent      DECIMAL(5,4) NOT NULL DEFAULT 0.0200
settlement_days  INT          NOT NULL DEFAULT 1
bank_account     VARCHAR(100)
created_at       TIMESTAMP    NOT NULL DEFAULT NOW()
updated_at       TIMESTAMP    NOT NULL DEFAULT NOW()
```

#### api_key table
```
id               UUID         PK
merchant_id      UUID         NOT NULL FK merchant(id)
key_prefix       VARCHAR(10)  NOT NULL   -- pk_live_ | sk_live_ | pk_test_ | sk_test_
hashed_key       VARCHAR(255) NOT NULL UNIQUE  -- BCrypt — NEVER store raw
display_hint     VARCHAR(20)  NOT NULL   -- pk_live_****abcd
environment      VARCHAR(10)  NOT NULL   -- LIVE | SANDBOX
key_type         VARCHAR(10)  NOT NULL   -- PUBLIC | SECRET
status           VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                 -- ACTIVE | REVOKED | EXPIRED
last_used_at     TIMESTAMP
expires_at       TIMESTAMP               -- NULL = never expires
created_at       TIMESTAMP    NOT NULL DEFAULT NOW()
revoked_at       TIMESTAMP

INDEX: idx_api_key_merchant_id ON api_key(merchant_id)
INDEX: idx_api_key_prefix ON api_key(key_prefix, status)
```

#### kyb_document table
```
id               UUID         PK
merchant_id      UUID         NOT NULL FK merchant(id)
document_type    VARCHAR(50)  NOT NULL
                 -- BUSINESS_LICENSE | TAX_ID | BANK_STATEMENT | ID_CARD
file_url         VARCHAR(500) NOT NULL  -- S3 URL
status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                 -- PENDING | APPROVED | REJECTED
reviewer_note    VARCHAR(500)
submitted_at     TIMESTAMP    NOT NULL DEFAULT NOW()
reviewed_at      TIMESTAMP
```

#### merchant_balance table
```
merchant_id      UUID         PK FK merchant(id)
available        DECIMAL(15,2) NOT NULL DEFAULT 0  -- ready to settle
pending          DECIMAL(15,2) NOT NULL DEFAULT 0  -- holding period
reserved         DECIMAL(15,2) NOT NULL DEFAULT 0  -- frozen for disputes
currency         VARCHAR(10)  NOT NULL DEFAULT 'VND'
updated_at       TIMESTAMP    NOT NULL DEFAULT NOW()
```

#### merchant_ledger table (per-merchant movement log)
```
id               UUID         PK
merchant_id      UUID         NOT NULL FK merchant(id)
type             VARCHAR(30)  NOT NULL
                 -- PAYMENT_IN | FEE_DEDUCTION | REFUND_OUT
                 -- SETTLEMENT_OUT | CHARGEBACK | ADJUSTMENT
amount           DECIMAL(15,2) NOT NULL  -- positive or negative
balance_before   DECIMAL(15,2) NOT NULL
balance_after    DECIMAL(15,2) NOT NULL
reference_id     VARCHAR(100)            -- payment_id or settlement_id
description      VARCHAR(255)
created_at       TIMESTAMP    NOT NULL DEFAULT NOW()

INDEX: idx_merchant_ledger_merchant_id ON merchant_ledger(merchant_id, created_at)
```

---

### 6.4 payment-service Schema

#### `db.changelog-master.xml` includes:
- `001-create-payment.xml`
- `002-create-outbox.xml`
- `003-create-processed-event.xml`

#### payment table
```
id               UUID         PK
merchant_id      UUID         NOT NULL   -- denormalized (own DB)
order_id         VARCHAR(100) NOT NULL
method           VARCHAR(20)  NOT NULL
                 -- CARD | MOMO | ZALOPAY | VNPAY | BANK_TRANSFER | CRYPTO
status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                 -- PENDING | PROCESSING | COMPLETED | FAILED
                 -- CANCELLED | REFUNDED | EXPIRED
amount           DECIMAL(15,2) NOT NULL
currency         VARCHAR(10)  NOT NULL
fee_amount       DECIMAL(15,2)
net_amount       DECIMAL(15,2)
provider_ref     VARCHAR(200)           -- Stripe/MoMo transaction ID
idempotency_key  VARCHAR(200) NOT NULL UNIQUE
description      VARCHAR(500)
return_url       VARCHAR(500)
callback_url     VARCHAR(500)
payment_url      VARCHAR(500)           -- URL for customer to pay
qr_code          TEXT                   -- QR string if applicable
expires_at       TIMESTAMP
paid_at          TIMESTAMP
metadata         JSONB
created_at       TIMESTAMP    NOT NULL DEFAULT NOW()
updated_at       TIMESTAMP    NOT NULL DEFAULT NOW()

INDEX: idx_payment_merchant_id ON payment(merchant_id, created_at)
INDEX: idx_payment_order_id ON payment(order_id)
INDEX: idx_payment_provider_ref ON payment(provider_ref)
INDEX: idx_payment_idempotency ON payment(idempotency_key)
```

#### outbox table (used by ALL services — each has own copy)
```
id               BIGSERIAL    PK
saga_id          VARCHAR(100) NOT NULL UNIQUE -- related payment/event ID (UNIQUE in wallet-service)
topic            VARCHAR(100) NOT NULL   -- Kafka topic name
payload          JSONB        NOT NULL
status           VARCHAR(20)  NOT NULL DEFAULT 'NEW'
                 -- NEW | SENT | FAILED
retry_count      INT          NOT NULL DEFAULT 0
next_retry_at    TIMESTAMP    NOT NULL DEFAULT NOW()
created_at       TIMESTAMP    NOT NULL DEFAULT NOW()
sent_at          TIMESTAMP

INDEX: idx_outbox_status ON outbox(status, next_retry_at)
```


#### wallet_transfer_saga table (wallet-service only)
```
id               UUID         PK
order_id         VARCHAR(100) NOT NULL   -- merchant order reference
user_id          UUID         NOT NULL
merchant_id      UUID         NOT NULL
wallet_id        UUID                    -- set after wallet lock acquired
amount           DECIMAL(15,2) NOT NULL  -- gross amount debited
fee_amount       DECIMAL(15,2)
net_amount       DECIMAL(15,2)
status           VARCHAR(30)  NOT NULL
                 -- STARTED | WALLET_DEBITED | COMPLETED
                 -- COMPENSATING | COMPENSATED
version          BIGINT       NOT NULL DEFAULT 0   -- optimistic lock
compensation_reason VARCHAR(255)
created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW()
updated_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW()

INDEX: idx_saga_status ON wallet_transfer_saga(status)
INDEX: idx_saga_user_id ON wallet_transfer_saga(user_id)
```

#### processed_event table (idempotency — used by ALL services)
```
idempotency_key  VARCHAR(200) PK         -- format: {service}:{action}:{id}
processed_at     TIMESTAMP    NOT NULL DEFAULT NOW()
```

---

### 6.5 ledger-service Schema

#### `db.changelog-master.xml` includes:
- `001-create-account.xml`
- `002-create-ledger-entry.xml`

#### account table
```
id               VARCHAR(100) PK
                 -- format: merchant_{id}_available
                 --         merchant_{id}_pending
                 --         wallet_{userId}
                 --         system_fee
                 --         system_acquiring
                 --         system_settlement_float
                 --         system_reserve
                 --         system_suspense
account_type     VARCHAR(30)  NOT NULL
                 -- MERCHANT_AVAILABLE | MERCHANT_PENDING | CONSUMER_WALLET
                 -- SYSTEM_FEE | SYSTEM_ACQUIRING | SYSTEM_SETTLEMENT_FLOAT
                 -- SYSTEM_RESERVE | SYSTEM_SUSPENSE
owner_id         UUID                    -- merchant or consumer ID
balance          DECIMAL(15,2) NOT NULL DEFAULT 0
currency         VARCHAR(10)  NOT NULL DEFAULT 'VND'
updated_at       TIMESTAMP    NOT NULL DEFAULT NOW()

INDEX: idx_account_owner ON account(owner_id)
INDEX: idx_account_type ON account(account_type)
```

#### ledger_entry table (APPEND-ONLY — NEVER UPDATE OR DELETE)
```
id               UUID         PK
account_id       VARCHAR(100) NOT NULL FK account(id)
entry_type       VARCHAR(50)  NOT NULL
                 -- WALLET_DEBIT | MERCHANT_CREDIT | FEE_CREDIT
                 -- PENDING_RELEASE | SETTLEMENT_DEBIT | REFUND_DEBIT
                 -- FEE_REVERSAL | WALLET_REFUND_CREDIT
                 -- ACQUIRING_CREDIT | ACQUIRING_DEBIT | ADJUSTMENT
amount           DECIMAL(15,2) NOT NULL  -- positive=credit negative=debit
balance_before   DECIMAL(15,2) NOT NULL
balance_after    DECIMAL(15,2) NOT NULL
reference_id     VARCHAR(100) NOT NULL   -- payment_id or settlement_id
description      VARCHAR(255)
created_at       TIMESTAMP    NOT NULL DEFAULT NOW()

INDEX: idx_ledger_account_id ON ledger_entry(account_id, created_at)
INDEX: idx_ledger_reference ON ledger_entry(reference_id)
```

---

### 6.6 wallet-service Schema

#### `db.changelog-master.xml` includes:
- `001-create-consumer-user.xml`
- `002-create-consumer-wallet.xml`
- `003-create-wallet-transaction.xml`

#### consumer_user table
```
id               UUID         PK
phone            VARCHAR(20)  NOT NULL UNIQUE
email            VARCHAR(255) UNIQUE
full_name        VARCHAR(255) NOT NULL
status           VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
kyc_status       VARCHAR(20)  NOT NULL DEFAULT 'NOT_VERIFIED'
password_hash    VARCHAR(255) NOT NULL
created_at       TIMESTAMP    NOT NULL DEFAULT NOW()
```

#### consumer_wallet table
```
id               UUID         PK
user_id          UUID         NOT NULL UNIQUE FK consumer_user(id)
balance          DECIMAL(15,2) NOT NULL DEFAULT 0
currency         VARCHAR(10)  NOT NULL DEFAULT 'VND'
status           VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                 -- ACTIVE | FROZEN | CLOSED
daily_limit      DECIMAL(15,2) NOT NULL DEFAULT 20000000  -- 20M VND
daily_spent      DECIMAL(15,2) NOT NULL DEFAULT 0          -- resets midnight
limit_reset_at   TIMESTAMP    NOT NULL DEFAULT NOW()
created_at       TIMESTAMP    NOT NULL DEFAULT NOW()
updated_at       TIMESTAMP    NOT NULL DEFAULT NOW()
```

#### wallet_transaction table
```
id               UUID         PK
wallet_id        UUID         NOT NULL FK consumer_wallet(id)
type             VARCHAR(20)  NOT NULL  -- TOPUP | TRANSFER | WITHDRAWAL | PAYMENT
amount           DECIMAL(15,2) NOT NULL
direction        VARCHAR(10)  NOT NULL  -- IN | OUT
balance_before   DECIMAL(15,2) NOT NULL
balance_after    DECIMAL(15,2) NOT NULL
reference_id     VARCHAR(100)           -- payment_id or transfer_id
description      VARCHAR(255)
created_at       TIMESTAMP    NOT NULL DEFAULT NOW()

INDEX: idx_wallet_txn_wallet_id ON wallet_transaction(wallet_id, created_at)
```

---

### 6.7 settlement-service Schema

#### `db.changelog-master.xml` includes:
- `001-create-settlement.xml`
- `002-create-merchant-transaction.xml`

#### settlement table
```
id                  UUID         PK
merchant_id         UUID         NOT NULL   -- denormalized
period_start        DATE         NOT NULL
period_end          DATE         NOT NULL
gross_amount        DECIMAL(15,2) NOT NULL
fee_amount          DECIMAL(15,2) NOT NULL
net_amount          DECIMAL(15,2) NOT NULL
status              VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                    -- PENDING | PROCESSING | SETTLED | FAILED
bank_account        VARCHAR(100) NOT NULL
transaction_count   INT          NOT NULL DEFAULT 0
settled_at          TIMESTAMP
failure_reason      VARCHAR(255)
created_at          TIMESTAMP    NOT NULL DEFAULT NOW()

INDEX: idx_settlement_merchant ON settlement(merchant_id, period_start)
INDEX: idx_settlement_status ON settlement(status)
```

#### merchant_transaction table (tracks payments for settlement)
```
id               UUID         PK
merchant_id      UUID         NOT NULL
payment_id       UUID         NOT NULL UNIQUE
gross_amount     DECIMAL(15,2) NOT NULL
fee_amount       DECIMAL(15,2) NOT NULL
net_amount       DECIMAL(15,2) NOT NULL
currency         VARCHAR(10)  NOT NULL
settlement_id    UUID         FK settlement(id)  -- null until settled
payment_date     DATE         NOT NULL
created_at       TIMESTAMP    NOT NULL DEFAULT NOW()

INDEX: idx_merchant_txn_unsettled ON merchant_transaction(merchant_id, settlement_id, payment_date)
```

---

### 6.8 aml-service Schema

#### `db.changelog-master.xml` includes:
- `001-create-aml-alert.xml`
- `002-create-aml-rule-config.xml`
- `003-create-transaction-pattern.xml`

#### aml_alert table
```
id               UUID         PK
payment_id       UUID                    -- nullable
merchant_id      UUID                    -- nullable
wallet_id        UUID                    -- nullable
rule_code        VARCHAR(50)  NOT NULL
severity         VARCHAR(20)  NOT NULL   -- LOW | MEDIUM | HIGH | CRITICAL
status           VARCHAR(20)  NOT NULL DEFAULT 'OPEN'
                 -- OPEN | INVESTIGATING | CLEARED | ESCALATED
description      TEXT         NOT NULL
resolved_by      UUID
resolved_at      TIMESTAMP
created_at       TIMESTAMP    NOT NULL DEFAULT NOW()

INDEX: idx_aml_alert_status ON aml_alert(status, created_at)
INDEX: idx_aml_alert_merchant ON aml_alert(merchant_id, created_at)
```

#### aml_rule_config table (configurable rules)
```
id               UUID         PK
rule_code        VARCHAR(50)  NOT NULL UNIQUE
enabled          BOOLEAN      NOT NULL DEFAULT TRUE
threshold_amount DECIMAL(15,2)
threshold_count  INT
window_minutes   INT
severity         VARCHAR(20)  NOT NULL
description      VARCHAR(255)
updated_at       TIMESTAMP    NOT NULL DEFAULT NOW()
```

---

### 6.9 notification-service Schema

#### `db.changelog-master.xml` includes:
- `001-create-merchant-webhook.xml`
- `002-create-notification-log.xml`

#### merchant_webhook table (outgoing webhooks to merchants)
```
id               UUID         PK
merchant_id      UUID         NOT NULL   -- denormalized
merchant_webhook_url VARCHAR(500) NOT NULL
webhook_secret   VARCHAR(100) NOT NULL   -- for HMAC signing
payment_id       VARCHAR(100)
event_type       VARCHAR(50)  NOT NULL
                 -- payment.completed | payment.failed | payment.refunded
                 -- settlement.completed | aml.alert (for merchants)
payload          JSONB        NOT NULL
status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                 -- PENDING | DELIVERED | FAILED
retry_count      INT          NOT NULL DEFAULT 0
next_retry_at    TIMESTAMP    NOT NULL DEFAULT NOW()
delivered_at     TIMESTAMP
created_at       TIMESTAMP    NOT NULL DEFAULT NOW()

INDEX: idx_webhook_pending ON merchant_webhook(status, next_retry_at)
```

---

## 7. API Specification

### 7.1 Standard Response Format
```json
// Success
{
  "success": true,
  "data": { ... },
  "message": "Operation successful",
  "timestamp": "2026-03-01T10:00:00Z"
}

// Error
{
  "success": false,
  "error": {
    "code": "RESOURCE_NOT_FOUND",
    "message": "Payment with id abc123 not found",
    "details": []
  },
  "timestamp": "2026-03-01T10:00:00Z"
}

// Paginated list
{
  "success": true,
  "data": {
    "content": [...],
    "page": 0,
    "size": 20,
    "totalElements": 100,
    "totalPages": 5
  }
}
```

### 7.2 Merchant Management APIs (via api-gateway → merchant-service)

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/api/v1/merchants/register` | None | Register — returns sandbox API keys |
| POST | `/api/v1/merchants/kyb/documents` | JWT | Upload KYB document (multipart) |
| GET | `/api/v1/merchants/me` | JWT | Get merchant profile |
| PUT | `/api/v1/merchants/me` | JWT | Update merchant profile |
| POST | `/api/v1/merchants/me/webhook` | JWT | Set webhook URL |
| GET | `/api/v1/merchants/me/balance` | API Key | Balance breakdown (available/pending/reserved) |
| GET | `/api/v1/merchants/me/keys` | JWT | List API keys (display hints only — never raw) |
| POST | `/api/v1/merchants/me/keys` | JWT | Generate new API key pair |
| DELETE | `/api/v1/merchants/me/keys/{id}` | JWT | Revoke API key |
| GET | `/api/v1/merchants/me/transactions` | API Key | Paginated transaction list |
| GET | `/api/v1/merchants/me/settlements` | API Key | Paginated settlement list |

### 7.3 Payment APIs (via api-gateway → payment-service)

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/api/v1/payments` | API Key (sk_) | Create payment — returns paymentUrl/QR |
| GET | `/api/v1/payments/{id}` | API Key | Query payment status |
| POST | `/api/v1/payments/{id}/cancel` | API Key | Cancel pending payment |
| POST | `/api/v1/payments/{id}/refund` | API Key (sk_) | Issue full or partial refund |
| GET | `/api/v1/payments` | API Key | List payments (paginated, filterable) |

#### POST /api/v1/payments — Request Body
```json
{
  "orderId": "your-order-123",
  "amount": 100000,
  "currency": "VND",
  "method": "MOMO",
  "description": "Concert ticket purchase",
  "returnUrl": "https://yourshop.com/success",
  "metadata": { "customerId": "cust_abc" }
}
```

### 7.4 Wallet APIs (via api-gateway → wallet-service)

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/api/v1/wallet/topup` | JWT (consumer) | Top up wallet |
| POST | `/api/v1/wallet/pay` | JWT (consumer) | Pay to merchant (On-Us) |
| POST | `/api/v1/wallet/transfer` | JWT (consumer) | Transfer to another wallet |
| POST | `/api/v1/wallet/withdraw` | JWT (consumer) | Withdraw to bank |
| GET | `/api/v1/wallet/balance` | JWT (consumer) | Get balance |
| GET | `/api/v1/wallet/transactions` | JWT (consumer) | Transaction history |

### 7.5 Webhook Ingestion (payment-service only — NOT through gateway)

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/webhooks/stripe` | HMAC-SHA256 | Stripe payment events |
| POST | `/webhooks/momo` | HMAC-SHA256 | MoMo IPN callbacks |
| POST | `/webhooks/zalopay` | HMAC-SHA256 | ZaloPay callbacks |
| POST | `/webhooks/vnpay` | HMAC-SHA256 | VNPay IPN |
| POST | `/webhooks/crypto` | HMAC-SHA256 | Coinbase Commerce events |

> **NOTE:** Webhook endpoints receive traffic directly from payment providers.
> They must respond 200 OK within 3 seconds. Process async via outbox.

### 7.6 Admin APIs (via api-gateway → admin-service)

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/api/admin/merchants` | Admin JWT | List all merchants |
| GET | `/api/admin/merchants/{id}` | Admin JWT | Merchant detail + KYB docs |
| POST | `/api/admin/merchants/{id}/approve` | Admin JWT | Approve KYB |
| POST | `/api/admin/merchants/{id}/suspend` | Admin JWT | Suspend merchant |
| GET | `/api/admin/aml/alerts` | Admin JWT | List open AML alerts |
| POST | `/api/admin/aml/alerts/{id}/resolve` | Admin JWT | Resolve alert |
| GET | `/api/admin/ledger/accounts` | Admin JWT | All account balances |
| POST | `/api/admin/settlement/run` | Admin JWT | Manual settlement trigger |

---

## 8. Core Service Requirements

### 8.1 api-gateway

**Routes configuration (application.yml):**
```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: merchant-service
          uri: lb://merchant-service
          predicates:
            - Path=/api/v1/merchants/**
          filters:
            - AuthFilter
            - RateLimitFilter

        - id: payment-service
          uri: lb://payment-service
          predicates:
            - Path=/api/v1/payments/**
          filters:
            - AuthFilter
            - RateLimitFilter

        - id: wallet-service
          uri: lb://wallet-service
          predicates:
            - Path=/api/v1/wallet/**
          filters:
            - AuthFilter
            - RateLimitFilter

        - id: admin-service
          uri: lb://admin-service
          predicates:
            - Path=/api/admin/**
          filters:
            - AdminAuthFilter
```

**AuthFilter must:**
1. Extract Bearer token from Authorization header
2. For `sk_` or `pk_` prefix → call `GET /internal/merchants/{id}/api-key/validate`
3. For JWT → validate signature locally using shared secret
4. Forward `X-Merchant-Id` and `X-User-Id` headers to downstream services
5. Return 401 if auth fails — never forward unauthenticated requests

**RateLimitFilter:**
- Use Redis sliding window algorithm
- Key: `rate_limit:{merchantId}:{endpoint}`
- Limits: 100 req/min for POST /payments, 500 req/min for GET
- Return 429 with `Retry-After` header on breach

---

### 8.2 merchant-service

**MerchantService — required methods:**
```java
MerchantResponse        register(MerchantRegisterRequest req)
ApiKeyPair              generateApiKeyPair(UUID merchantId, Environment env)
void                    revokeApiKey(UUID merchantId, UUID keyId)
void                    submitKybDocument(UUID merchantId, KybDocumentType type, MultipartFile file)
void                    approveKyb(UUID merchantId)          // called by admin-service event
MerchantBalanceResponse getBalance(UUID merchantId)
void                    creditPayment(UUID merchantId, BigDecimal gross, BigDecimal fee, String paymentId)
void                    deductRefund(UUID merchantId, BigDecimal amount, String paymentId)
MerchantInfoResponse    getMerchantInfo(UUID merchantId)     // internal endpoint
```

**Rules:**
- NEVER store raw API keys — BCrypt hash (strength 12)
- Raw API key shown EXACTLY ONCE — never retrievable after
- Sandbox keys generated on registration automatically
- Live keys ONLY generated after KYB approval (triggered by `merchant.kyb.approved` Kafka event)
- `webhook_secret` generated on registration for signing webhooks to merchant
- Balance operations must use SELECT FOR UPDATE (pessimistic lock)

**Kafka consumers:**
- `merchant.kyb.approved` → generate live keys, update kyb_status
- `payment.completed` → credit merchant balance
- `payment.refunded` → deduct merchant balance
- `settlement.completed` → deduct merchant available balance

---

### 8.3 payment-service

**PaymentGateway interface — ALL adapters must implement:**
```java
interface PaymentGateway {
    PaymentResponse  createPayment(PaymentRequest request)
    PaymentCallback  parseCallback(String payload, Map<String,String> headers)
    PaymentResponse  queryPayment(String providerRef)
    PaymentResponse  refund(RefundRequest request)
    PaymentMethod    supportedMethod()
    boolean          isAvailable()
}
```

**Required adapters:**
- `StripeAdapter` — card payments, HMAC-SHA256 webhook verification
- `MoMoAdapter` — HMAC-SHA256 signature on all requests and callbacks
- `ZaloPayAdapter` — HMAC-SHA256 signature
- `VNPayAdapter` — HMAC-SHA256 signature
- `CryptoAdapter` — Coinbase Commerce, HMAC-SHA256 webhook

**PaymentService — required methods:**
```java
PaymentResponse createPayment(PaymentRequest req, UUID merchantId)
PaymentResponse queryPayment(String paymentId, UUID merchantId)
PaymentResponse cancelPayment(String paymentId, UUID merchantId)
PaymentResponse refund(String paymentId, BigDecimal amount, UUID merchantId)
void            handleProviderCallback(String provider, String payload, Map<String,String> headers)
```

**Webhook handling rules:**
1. Respond 200 OK IMMEDIATELY — before any processing
2. Save raw payload to outbox table in SAME transaction as payment status update
3. Verify HMAC signature in adapter — throw `InvalidSignatureException` if invalid
4. Use idempotency key `{provider}:{providerRef}` to prevent duplicate processing

**Kafka producers:**
- Publish `payment.completed` after successful payment
- Publish `payment.failed` after failed payment
- Publish `payment.refunded` after refund
- Publish `payment.created` on creation (for AML check)

**Sync REST calls:**
- Call merchant-service `/internal/merchants/{id}` to get fee config before creating payment
- AML sync check: call aml-service `/internal/aml/evaluate` — block if CRITICAL

---

### 8.4 ledger-service

**LedgerService — required methods:**
```java
void processOnUsPayment(String fromWalletId, String toMerchantId,
                         BigDecimal amount, BigDecimal feePercent, String paymentId)
void processOffUsPayment(BigDecimal amount, BigDecimal feePercent,
                          String merchantId, String paymentId)
void releasePendingFunds(String merchantId, String paymentId)
void processSettlement(String merchantId, BigDecimal amount, String settlementId)
void processRefund(String merchantId, String walletId,
                   BigDecimal amount, String refundId)
void validateDoubleEntry(String referenceId)   // throws LedgerImbalanceException
```

**CRITICAL rules:**
- ALL ledger operations wrapped in `@Transactional`
- ALWAYS use `SELECT FOR UPDATE` (pessimistic lock) on account before updating balance
- NEVER allow balance to go negative — throw `InsufficientFundsException`
- `ledger_entry` table is APPEND-ONLY — NEVER update or delete rows
- `validateDoubleEntry()` MUST be called at end of every operation
- If `validateDoubleEntry()` fails → rollback transaction + send CRITICAL alert

**Kafka consumers:**
- `payment.completed` → `processOffUsPayment()`
- `wallet.transfer` → `processOnUsPayment()`
- `wallet.topup` → credit wallet account
- `settlement.completed` → `processSettlement()`
- `payment.refunded` → `processRefund()`

**Internal REST endpoints:**
- `GET /internal/accounts/{accountId}/balance`
- Used by payment-service and settlement-service

---

### 8.5 wallet-service

**WalletService — required methods:**
```java
WalletResponse topUp(UUID userId, BigDecimal amount, String source)
WalletResponse pay(UUID userId, UUID merchantId, BigDecimal amount, String orderId)
WalletResponse transfer(UUID fromUserId, UUID toUserId, BigDecimal amount)
WalletResponse withdraw(UUID userId, BigDecimal amount, String bankAccount)
WalletBalance  getBalance(UUID userId)
```

**Rules:**
- Check daily limit before every outgoing transaction
- Reset `daily_spent` to 0 at midnight (`@Scheduled cron = "0 0 0 * * *"`)
- Use `SELECT FOR UPDATE` on wallet before any balance change
- For `pay()` — this is an On-Us transaction → publish `wallet.transfer` event

**Kafka producers:**
- `wallet.topup` → ledger-service credits wallet account
- `wallet.transfer` → ledger-service processes On-Us payment
- `wallet.withdrawal` → ledger-service debits wallet account

---

### 8.6 settlement-service

**SettlementService — required methods:**
```java
void runDailySettlement()        // @Scheduled cron = "0 0 2 * * *"
void releasePendingFunds()       // @Scheduled cron = "0 0 1 * * *"
void settleMerchant(UUID merchantId, LocalDate date)
void runReconciliation()         // @Scheduled cron = "0 0 3 * * *"
```

**Daily settlement flow:**
1. Query `merchant_transaction` for unsettled records where `payment_date <= today - settlement_days`
2. Calculate gross, fee, net per merchant
3. Create `settlement` record (status = PROCESSING)
4. Call bank transfer API (or mock)
5. Update settlement status to SETTLED
6. Publish `settlement.completed` Kafka event
7. If transfer fails — status = FAILED, alert ops team

**Reconciliation checks (3am daily):**
1. Internal: `SUM(ledger debits)` == `SUM(ledger credits)` for yesterday
2. Balance: `SUM(all merchant available balances)` == `system_settlement_float account balance`
3. Settlement: `SUM(unsettled merchant_transaction.net_amount)` == `merchant pending balance`
4. If any check fails → create reconciliation break record → alert ops

**Kafka consumers:**
- `payment.completed` → insert into `merchant_transaction` table
- `ledger.entry.created` → track for reconciliation

---

### 8.7 aml-service

**AmlRule interface — implement 7 rules:**
```java
interface AmlRule {
    String      ruleCode()
    AmlSeverity severity()
    boolean     evaluate(AmlContext context)
    String      buildDescription(AmlContext context)
}
```

**Required rules:**

| Rule Code | Condition | Threshold | Severity |
|-----------|-----------|-----------|----------|
| `LARGE_TRANSACTION` | Single transaction amount | > 50,000,000 VND | HIGH |
| `RAPID_SMALL_TX` | Many transactions in short window (structuring) | > 10 txns in 10 mins | HIGH |
| `DAILY_LIMIT_BREACH` | Merchant daily volume | > 500,000,000 VND | MEDIUM |
| `NEW_MERCHANT_HIGH_VOL` | New merchant high volume | > 50M VND in first 7 days | HIGH |
| `REFUND_RATIO_HIGH` | Refund rate | > 20% of transactions | MEDIUM |
| `CROSS_BORDER` | Non-local currency detected | Any foreign currency | LOW |
| `DORMANT_SPIKE` | Dormant account suddenly active | No activity 30+ days then > 10M VND | MEDIUM |

**AmlService — required methods:**
```java
AmlEvaluationResult evaluate(AmlContext context)   // sync — used by payment-service
void                processEvent(PaymentCreatedEvent event)  // async from Kafka
List<AmlAlert>      getOpenAlerts(Pageable pageable)
void                resolveAlert(UUID alertId, UUID resolvedBy)
```

**Kafka consumers:**
- `payment.created` → run all AML rules
- `wallet.topup` → run AML rules
- `wallet.transfer` → run AML rules

**Kafka producers:**
- `aml.alert.created` → when any rule triggers

---

### 8.8 notification-service

**Responsibilities:**
1. Deliver webhook events to merchant `webhook_url`
2. Send emails (registration, KYB approved, settlement)
3. Send SMS (OTP, payment confirmation for consumers)

**WebhookDeliveryService:**
```java
void createWebhookEvent(UUID merchantId, String eventType, Object payload)
void deliverPendingWebhooks()   // @Scheduled fixedDelay = 1000ms
```

**Webhook signing format:**
```
X-Gateway-Signature: t={timestamp},v1={HMAC-SHA256(timestamp.payload, webhook_secret)}
X-Gateway-Event:     payment.completed
X-Gateway-Delivery:  {webhook delivery UUID}
X-Gateway-Timestamp: {unix timestamp}
```

**Retry policy:**
- Attempt 1: immediately
- Attempt 2: 10 seconds
- Attempt 3: 30 seconds
- Attempt 4: 1 minute
- Attempt 5: 5 minutes
- After 5 failures: status = FAILED, alert ops team

**Kafka consumers:**
- `payment.completed` → create webhook event for merchant
- `payment.failed` → create webhook event
- `payment.refunded` → create webhook event
- `merchant.registered` → send welcome email
- `merchant.kyb.approved` → send live keys email
- `aml.alert.created` → notify ops team (email/Slack)
- `settlement.completed` → notify merchant (email + webhook)

---

## 9. Security Requirements

### 9.1 Authentication Summary

| Actor | Method | Where Validated |
|-------|--------|-----------------|
| Merchant (dashboard) | JWT | api-gateway AuthFilter |
| Merchant (API calls) | Bearer sk_live_xxx / pk_live_xxx | api-gateway → merchant-service |
| Consumer | JWT | api-gateway AuthFilter |
| Admin | JWT + role check | api-gateway AdminAuthFilter |
| Provider webhooks | HMAC-SHA256 per provider | payment-service adapter |
| Service-to-service | X-Internal-Service-Key header | Each service internal filter |

### 9.2 Security Non-Negotiables (Claude Code Must Enforce)

```
❌ NEVER log: passwords, raw API keys, card numbers, CVV
❌ NEVER store raw API keys — BCrypt hash only
❌ NEVER return stack traces to API consumers
❌ NEVER use string concatenation in SQL queries — use JPA
❌ NEVER skip webhook signature verification
❌ NEVER allow negative account balance
❌ NEVER update or delete ledger_entry rows
❌ NEVER expose internal service endpoints through api-gateway
❌ NEVER trust X-Merchant-Id header from client — set only by gateway

✅ ALWAYS validate @RequestBody with @Valid
✅ ALWAYS verify webhook signatures before any processing
✅ ALWAYS use idempotency keys for payment operations
✅ ALWAYS use @Transactional for DB write operations
✅ ALWAYS use SELECT FOR UPDATE for balance updates
✅ ALWAYS call validateDoubleEntry() in LedgerService
✅ ALWAYS respond 200 to provider webhooks before processing
```

### 9.3 Rate Limiting

| Endpoint Group | Limit | Window |
|----------------|-------|--------|
| POST /api/v1/payments | 100 req | per minute per merchant |
| GET /api/v1/payments | 500 req | per minute per merchant |
| POST /api/v1/merchants/register | 10 req | per hour per IP |
| POST /webhooks/* | 1000 req | per minute per IP |
| Admin endpoints | 200 req | per minute per admin |

---

## 10. Transaction Flows

### 10.1 On-Us Payment (Wallet → Merchant)

```
Consumer → POST /api/v1/wallet/pay
         → api-gateway (auth JWT, forward X-User-Id)
         → wallet-service
              1. SELECT wallet FOR UPDATE — check balance
              2. Check daily limit not exceeded
              3. AML sync check → aml-service POST /internal/aml/evaluate
                 → CRITICAL? → reject payment
              4. Deduct wallet balance
              5. INSERT wallet_transaction
              6. Publish wallet.transfer event (Kafka)
              7. Save to outbox (atomic with above)
         → return success with transactionId

Async (ledger-service consumes wallet.transfer):
    8. processOnUsPayment():
       DEBIT  wallet_{userId}           -amount
       CREDIT merchant_{id}_pending     +netAmount
       CREDIT system_fee                +feeAmount
       validateDoubleEntry() ✅

Async (notification-service consumes wallet.transfer):
    9. Create merchant webhook event: payment.completed
    10. Deliver to merchant webhook_url
```

### 10.2 Off-Us Payment (Card → Merchant)

```
Merchant → POST /api/v1/payments {method:CARD, amount:100000}
         → api-gateway (validate API key)
         → payment-service
              1. GET merchant-service /internal/merchants/{id} (get fee)
              2. AML sync check → aml-service /internal/aml/evaluate
              3. StripeAdapter.createPayment() → Stripe API
              4. INSERT payment (status=PENDING) + INSERT outbox
              5. Return { paymentUrl, qrCode }

Customer pays on Stripe hosted page

Stripe → POST /webhooks/stripe (direct, not through gateway)
         → payment-service WebhookController
              6. Return 200 OK IMMEDIATELY
              7. Validate Stripe HMAC signature
              8. UPDATE payment status=COMPLETED
              9. INSERT outbox (payment.completed event)
              [all in @Transactional]

Outbox poller picks up → Kafka payment.completed published

Async consumers:
   ledger-service:
     10. processOffUsPayment():
         CREDIT system_acquiring        +amount
         DEBIT  system_acquiring        -amount
         CREDIT merchant_{id}_pending   +netAmount
         CREDIT system_fee              +feeAmount
         validateDoubleEntry() ✅

   notification-service:
     11. Create merchant webhook: payment.completed
     12. Deliver with HMAC signature

   settlement-service:
     13. INSERT merchant_transaction for settlement tracking

Next day 1am:
     14. settlement-service releasePendingFunds()
         → DEBIT merchant_{id}_pending
         → CREDIT merchant_{id}_available

Next day 2am:
     15. settlement-service runDailySettlement()
         → Bank transfer of net_amount
         → Publish settlement.completed
```

### 10.3 Refund Flow

```
Merchant → POST /api/v1/payments/{id}/refund {amount: 50000}
         → payment-service
              1. Verify payment.status == COMPLETED
              2. GET ledger-service /internal/accounts/merchant_{id}_available/balance
                 → InsufficientBalanceException if not enough
              3. adapter.refund() with idempotencyKey = "refund-{paymentId}"
              4. UPDATE payment status=REFUNDED
              5. INSERT outbox (payment.refunded event)

Kafka payment.refunded → ledger-service:
    6. processRefund():
       DEBIT  merchant_{id}_available   -amount
       DEBIT  system_fee                -feeAmount  (return fee)
       CREDIT wallet_{userId}           +amount (if on-us)
       OR external refund (if off-us card payment)
       validateDoubleEntry() ✅

Kafka payment.refunded → notification-service:
    7. Deliver payment.refunded webhook to merchant

Kafka payment.refunded → merchant-service:
    8. Deduct merchant_ledger + balance
```

---

## 11. Testing Requirements

### 11.1 Coverage Requirements Per Service

| Service | Min Coverage | Critical Tests |
|---------|-------------|----------------|
| ledger-service | 95% | Double-entry validation, negative balance prevention, concurrent access |
| payment-service | 90% | All 5 adapters, webhook signature verification, idempotency |
| merchant-service | 90% | Registration, API key hashing, balance operations |
| aml-service | 90% | All 7 rules individually, CRITICAL block behavior |
| wallet-service | 85% | Balance check, daily limit, On-Us flow |
| settlement-service | 85% | Calculation accuracy, ledger interaction |
| api-gateway | 80% | Auth filter, rate limiting, routing |
| notification-service | 80% | Retry logic, HMAC signing |

### 11.2 Mandatory Test Scenarios

Every service must have explicit tests for:

```
✅ Happy path — normal successful operation
✅ Idempotency — same request twice returns same result, not duplicate
✅ Auth failure — missing/invalid token returns 401
✅ Validation failure — invalid request body returns 400 with details
✅ Service unavailable — circuit breaker fallback works
✅ Concurrent requests — SELECT FOR UPDATE prevents race conditions (ledger)
✅ Double-entry balance — debits == credits for every operation (ledger)
✅ Webhook signature — invalid signature returns 401, not processed
✅ AML block — CRITICAL alert prevents payment processing
✅ Outbox delivery — message delivered exactly once
```

### 11.3 TestContainers Config (shared test base)

Create `src/test/java/config/AbstractIntegrationTest.java` in each service:

```java
@SpringBootTest
@Testcontainers
public abstract class AbstractIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
        new PostgreSQLContainer<>("postgres:15");

    @Container
    static GenericContainer<?> redis =
        new GenericContainer<>("redis:7").withExposedPorts(6379);

    @Container
    static KafkaContainer kafka =
        new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.4.0"));

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }
}
```

### 11.4 WireMock for External APIs

Each payment adapter test must use WireMock to mock the provider:

```java
@WireMockTest
class StripeAdapterTest {

    @Test
    void shouldCreatePaymentIntentSuccessfully() {
        stubFor(post(urlEqualTo("/v1/payment_intents"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBodyFile("stripe/payment-intent-success.json")));
        // ...
    }
}
```

---

## 12. Implementation Order

### Phase 1 — Infrastructure & Shared Libraries (Week 1)

**Goal:** Docker environment running, all services start and connect to their DBs.

```
Step 1:  Create parent pom.xml with all shared dependency versions
Step 2:  Create docker-compose.yml:
         - 9 PostgreSQL databases (one per service)
         - Redis
         - Kafka + Zookeeper
Step 3:  Create shared library module (common-lib):
         - ApiResponse wrapper class
         - BaseEntity (id, createdAt, updatedAt)
         - All shared Kafka event classes
         - All shared exception classes
         - IdempotencyKeyBuilder utility
Step 4:  Create each service as Spring Boot module with:
         - application.yml pointing to own DB
         - Liquibase master changelog
         - First Liquibase changeset for main table
         - Health check endpoint GET /health
Step 5:  Verify: docker-compose up → all services start
Step 6:  Verify: all Liquibase changesets apply successfully
```

### Phase 2 — merchant-service (Week 1-2)

**Goal:** Merchant can register, get API keys, authenticate.

```
Step 1:  All Liquibase changesets (merchant, api_key, kyb_document, balance, ledger)
Step 2:  All entities and repositories
Step 3:  MerchantService.register() — merchant + sandbox API key generation
Step 4:  ApiKeyService — BCrypt hash, display hint generation
Step 5:  MerchantController — register, profile, key management
Step 6:  InternalMerchantController — for service-to-service calls
Step 7:  MerchantBalanceService — credit/debit with SELECT FOR UPDATE
Step 8:  Write ALL tests — registration, auth, balance operations
Step 9:  mvn test → must PASS
```

### Phase 3 — api-gateway (Week 2)

**Goal:** All traffic routes through gateway with proper auth.

```
Step 1:  Spring Cloud Gateway setup with static service URL configuration
Step 2:  AuthFilter — JWT validation + API key validation
         (calls merchant-service /internal/merchants/{id}/api-key/validate)
Step 3:  RateLimitFilter — Redis sliding window
Step 4:  Route configuration for all 5 services
Step 5:  Write filter tests with WireMock for merchant-service
Step 6:  mvn test → must PASS
```

### Phase 4 — ledger-service (Week 2-3)

**Goal:** Double-entry ledger works correctly with full audit trail.

```
Step 1:  All Liquibase changesets (account, ledger_entry)
Step 2:  AccountService — getOrCreate, balance with SELECT FOR UPDATE
Step 3:  LedgerService — all 5 operations
Step 4:  validateDoubleEntry() — throws LedgerImbalanceException if debits != credits
Step 5:  InternalLedgerController — balance query endpoint
Step 6:  Kafka consumers for payment events
Step 7:  Write concurrent access tests — verify no double-booking
Step 8:  Write double-entry tests — verify every operation balances
Step 9:  mvn test → must PASS
```

### Phase 5 — payment-service (Week 3-4)

**Goal:** Payments can be created and provider callbacks processed.

```
Step 1:  All Liquibase changesets (payment, outbox, processed_event)
Step 2:  PaymentGateway interface + PaymentGatewayRegistry
Step 3:  StripeAdapter — full implementation with HMAC verification
Step 4:  MoMoAdapter — HMAC-SHA256 implementation
Step 5:  ZaloPayAdapter
Step 6:  VNPayAdapter
Step 7:  CryptoAdapter — Coinbase Commerce
Step 8:  PaymentService — create, query, cancel, refund
Step 9:  WebhookController — all 5 providers
Step 10: OutboxPoller — publishes to Kafka
Step 11: Feign client for merchant-service
Step 12: Write adapter tests with WireMock
Step 13: Write idempotency tests — duplicate webhook processed once
Step 14: mvn test → must PASS
```

### Phase 6 — wallet-service (Week 4)

**Goal:** Consumer wallet works with On-Us payments.

```
Step 1:  All Liquibase changesets
Step 2:  WalletService — topUp, pay, transfer, withdraw
Step 3:  Daily limit enforcement + midnight reset job
Step 4:  WalletController — all endpoints
Step 5:  Kafka producers (wallet.topup, wallet.transfer)
Step 6:  Write tests including daily limit enforcement
Step 7:  mvn test → must PASS
```

### Phase 7 — aml-service (Week 4-5)

**Goal:** All 7 AML rules detect suspicious activity.

```
Step 1:  AmlRule interface
Step 2:  Implement all 7 rule classes
Step 3:  AmlService.evaluate() — sync check for payment-service
Step 4:  InternalAmlController
Step 5:  Kafka consumers for payment events
Step 6:  Write individual rule tests — each rule tested independently
Step 7:  Write integration test — CRITICAL alert blocks payment
Step 8:  mvn test → must PASS
```

### Phase 8 — notification-service (Week 5)

**Goal:** Merchants receive webhooks reliably.

```
Step 1:  All Liquibase changesets
Step 2:  WebhookDeliveryService — HMAC signing + retry logic
Step 3:  Outbox poller for webhook delivery
Step 4:  Kafka consumers for all relevant events
Step 5:  Email service (use SMTP or SendGrid)
Step 6:  Write retry tests — verify backoff schedule
Step 7:  mvn test → must PASS
```

### Phase 9 — settlement-service (Week 5-6)

**Goal:** Merchants get paid daily, books balance.

```
Step 1:  All Liquibase changesets
Step 2:  SettlementService — daily settlement job
Step 3:  releasePendingFunds() — 1am job
Step 4:  runReconciliation() — 3am job (3 checks)
Step 5:  Kafka consumers (payment.completed → merchant_transaction)
Step 6:  Write settlement calculation tests
Step 7:  Write reconciliation break detection tests
Step 8:  mvn test → must PASS
```

### Phase 10 — admin-service (Week 6)

**Goal:** Ops team can manage the system.

```
Step 1:  Admin JWT auth setup
Step 2:  AdminController — all endpoints
Step 3:  KYB approval flow — publishes merchant.kyb.approved
Step 4:  AML alert management
Step 5:  Integration with merchant-service, aml-service via REST
Step 6:  Write admin flow tests
Step 7:  mvn test → must PASS
Step 8:  Full end-to-end test: register merchant → KYB approve → create payment → webhook → settlement
```

---

## 13. Configuration Reference

### 13.1 docker-compose.yml Structure

```yaml
version: '3.8'
services:

  # ── Databases (one per service) ──────────────────────
  postgres-merchant:
    image: postgres:15
    environment:
      POSTGRES_DB: merchant_db
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: postgres
    ports: ["5433:5432"]

  postgres-payment:
    image: postgres:15
    environment:
      POSTGRES_DB: payment_db
    ports: ["5434:5432"]

  postgres-ledger:
    image: postgres:15
    environment:
      POSTGRES_DB: ledger_db
    ports: ["5435:5432"]

  postgres-wallet:
    image: postgres:15
    environment:
      POSTGRES_DB: wallet_db
    ports: ["5436:5432"]

  postgres-settlement:
    image: postgres:15
    environment:
      POSTGRES_DB: settlement_db
    ports: ["5437:5432"]

  postgres-aml:
    image: postgres:15
    environment:
      POSTGRES_DB: aml_db
    ports: ["5438:5432"]

  postgres-notification:
    image: postgres:15
    environment:
      POSTGRES_DB: notification_db
    ports: ["5439:5432"]

  postgres-admin:
    image: postgres:15
    environment:
      POSTGRES_DB: admin_db
    ports: ["5440:5432"]

  # ── Redis ─────────────────────────────────────────────
  redis:
    image: redis:7
    ports: ["6379:6379"]

  # ── Kafka ─────────────────────────────────────────────
  zookeeper:
    image: confluentinc/cp-zookeeper:7.4.0
    environment:
      ZOOKEEPER_CLIENT_PORT: 2181

  kafka:
    image: confluentinc/cp-kafka:7.4.0
    ports: ["9092:9092"]
    environment:
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://localhost:9092
      KAFKA_AUTO_CREATE_TOPICS_ENABLE: 'false'

```

### 13.2 application.yml Per Service Template

```yaml
# Replace {service-name} and {port}
spring:
  application:
    name: {service-name}
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:{db-port}/{service}_db}
    username: ${DB_USER:postgres}
    password: ${DB_PASS:postgres}
    driver-class-name: org.postgresql.Driver
  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false
    properties:
      hibernate.dialect: org.hibernate.dialect.PostgreSQLDialect
  liquibase:
    change-log: classpath:db/changelog/db.changelog-master.xml
    enabled: true
  kafka:
    bootstrap-servers: ${KAFKA_SERVERS:localhost:9092}
    producer:
      enable-idempotence: true
      acks: all
      retries: 2147483647
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JsonSerializer
    consumer:
      group-id: {service-name}-group
      auto-offset-reset: earliest
      enable-auto-commit: false
      isolation-level: read_committed
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      value-deserializer: org.springframework.kafka.support.serializer.JsonDeserializer
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}

server:
  port: {service-port}


# Payment provider credentials (payment-service only)
payment:
  stripe:
    secret-key: ${STRIPE_SECRET_KEY:sk_test_xxx}
    webhook-secret: ${STRIPE_WEBHOOK_SECRET:whsec_xxx}
  momo:
    partner-code: ${MOMO_PARTNER_CODE}
    access-key: ${MOMO_ACCESS_KEY}
    secret-key: ${MOMO_SECRET_KEY}
    create-order-url: https://test-payment.momo.vn/v2/gateway/api/create
    query-order-url: https://test-payment.momo.vn/v2/gateway/api/query
  zalopay:
    app-id: ${ZALOPAY_APP_ID}
    key1: ${ZALOPAY_KEY1}
    key2: ${ZALOPAY_KEY2}
    create-order-url: https://sb-openapi.zalopay.vn/v2/create
  coinbase:
    api-key: ${COINBASE_API_KEY}
    webhook-secret: ${COINBASE_WEBHOOK_SECRET}
    create-charge-url: https://api.commerce.coinbase.com/charges

# Internal service URLs
services:
  merchant:
    url: ${MERCHANT_SERVICE_URL:http://localhost:8081}
  ledger:
    url: ${LEDGER_SERVICE_URL:http://localhost:8083}
  aml:
    url: ${AML_SERVICE_URL:http://localhost:8086}
  internal-key: ${INTERNAL_SERVICE_KEY:internal-secret-change-in-prod}

# JWT
jwt:
  secret: ${JWT_SECRET:your-256-bit-secret-change-in-production}
  expiry-minutes: 60
```

### 13.3 Parent pom.xml Dependencies

```xml
<!-- Key dependency versions to pin in parent pom.xml -->
<properties>
  <java.version>17</java.version>
  <spring-boot.version>3.2.3</spring-boot.version>
  <spring-cloud.version>2023.0.0</spring-cloud.version>
  <liquibase.version>4.26.0</liquibase.version>
  <stripe.version>24.3.0</stripe.version>
  <jjwt.version>0.12.5</jjwt.version>
  <mapstruct.version>1.5.5.Final</mapstruct.version>
  <testcontainers.version>1.19.6</testcontainers.version>
  <wiremock.version>3.4.2</wiremock.version>
</properties>

<!-- Shared dependencies (ALL services) -->
spring-boot-starter-web
spring-boot-starter-data-jpa
spring-boot-starter-validation
spring-boot-starter-actuator
spring-boot-starter-data-redis
spring-kafka
postgresql
liquibase-core
jjwt-api + jjwt-impl + jjwt-jackson
mapstruct
lombok
spring-boot-starter-test
testcontainers (postgresql + kafka + redis modules)
wiremock-spring-boot

<!-- Additional per service -->
spring-cloud-starter-gateway          (api-gateway only)
spring-cloud-starter-openfeign        (payment, admin, wallet)
spring-cloud-starter-circuitbreaker-resilience4j  (services calling others)
stripe-java                           (payment-service only)
commons-codec                         (payment-service — HMAC utils)
aws-java-sdk-s3                       (merchant-service — KYB file upload)
```

---

## 14. Claude Code Instructions

### 14.1 How to Use This Document

Place `REQUIREMENTS.md` in the project root. Use these exact prompts per phase:

```bash
# Phase 1
claude "Read REQUIREMENTS.md Phase 1. Create the parent POM,
        docker-compose.yml with all 8 PostgreSQL databases + Redis + Kafka,
        and the common-lib module with all shared classes.
        Then scaffold all 9 service modules with health endpoints.
        Verify docker-compose up starts everything successfully."

# Phase 2
claude "Read REQUIREMENTS.md Phase 2. Implement merchant-service completely:
        all Liquibase changesets, entities, repositories, MerchantService,
        ApiKeyService, MerchantController, InternalMerchantController,
        and MerchantBalanceService with SELECT FOR UPDATE.
        Write full test suite. Run mvn test — all tests must pass."

# Phase 3
claude "Read REQUIREMENTS.md Phase 3. Implement api-gateway:
        AuthFilter calling merchant-service for API key validation,
        JWT filter, RateLimitFilter with Redis, and all route configs.
        Write tests with WireMock for merchant-service mock."

# Phase 4
claude "Read REQUIREMENTS.md Phase 4. Implement ledger-service completely.
        CRITICAL: validateDoubleEntry() must be called in every operation.
        CRITICAL: Never allow negative balance.
        CRITICAL: ledger_entry is APPEND-ONLY.
        Write concurrent access tests with multiple threads."

# Phase 5
claude "Read REQUIREMENTS.md Phase 5. Implement payment-service with all 5 adapters.
        Use WireMock to mock Stripe, MoMo, ZaloPay, VNPay, and Coinbase APIs.
        Implement outbox pattern — respond 200 to webhooks immediately.
        Write idempotency tests — same webhook processed exactly once."

# Phases 6-10 follow same pattern
claude "Read REQUIREMENTS.md Phase {N}. Implement {service-name} completely.
        Follow all rules in section 8 for this service.
        Write tests for all scenarios in section 11.2.
        Run mvn test — BUILD SUCCESS required before moving on."
```

### 14.2 Rules Claude Code MUST Follow

```
1.  Read the full REQUIREMENTS.md before writing any code
2.  Follow implementation phases in order — do not skip
3.  Write Liquibase XML changesets (NOT SQL scripts, NOT Flyway)
4.  Every changeset MUST have a <rollback> section
5.  Write tests FIRST (TDD) — test must fail before implementing
6.  Run mvn test after every phase — BUILD SUCCESS required to proceed
7.  Never hardcode credentials — always use ${ENV_VAR:default}
8.  Never store raw API keys — BCrypt hash (strength 12)
9.  Never return stack traces — GlobalExceptionHandler in every service
10. Call validateDoubleEntry() in EVERY LedgerService method
11. Use SELECT FOR UPDATE on ALL balance update operations
12. Respond 200 to provider webhooks BEFORE processing (save to outbox first)
13. Use idempotency keys format: {service}:{action}:{id}
14. Every Kafka consumer checks processed_event table before processing
15. Commit after each phase: git commit -m "feat: Phase {N} - {service} complete"
```

### 14.3 Definition of Done Per Phase

A phase is complete ONLY when ALL conditions are met:

```
✅ mvn test shows BUILD SUCCESS with 0 failures
✅ Test coverage meets minimum from section 11.1
✅ No hardcoded credentials in any file
✅ All endpoints return standard ApiResponse format
✅ No stack traces in error responses
✅ All Liquibase changesets have <rollback> sections
✅ docker-compose up starts the service without errors
✅ Liquibase applies all changesets cleanly
✅ Git commit created with phase tag
```

### 14.4 Error Codes Reference

| Code | HTTP | Description |
|------|------|-------------|
| `UNAUTHORIZED` | 401 | Missing/invalid API key or JWT |
| `FORBIDDEN` | 403 | Valid auth but wrong permissions |
| `RESOURCE_NOT_FOUND` | 404 | Payment, merchant, or entity not found |
| `DUPLICATE_PAYMENT` | 409 | Idempotency key already processed |
| `INSUFFICIENT_BALANCE` | 422 | Balance too low for operation |
| `INVALID_PAYMENT_STATE` | 422 | Cannot refund non-completed payment |
| `PAYMENT_EXPIRED` | 422 | Payment window expired |
| `GATEWAY_UNAVAILABLE` | 503 | Provider temporarily down |
| `VALIDATION_ERROR` | 400 | Request failed bean validation |
| `RATE_LIMIT_EXCEEDED` | 429 | Too many requests — check Retry-After header |
| `LEDGER_IMBALANCE` | 500 | CRITICAL — double-entry check failed |
| `INVALID_SIGNATURE` | 401 | Webhook HMAC verification failed |
| `UNSUPPORTED_METHOD` | 400 | Payment method not supported |
| `KYB_NOT_APPROVED` | 403 | KYB required for live payments |
| `AML_BLOCKED` | 422 | Transaction blocked by AML engine |
| `DAILY_LIMIT_EXCEEDED` | 422 | Wallet daily spending limit reached |

### 14.5 Enum Reference

```
PaymentMethod:    CARD | MOMO | ZALOPAY | VNPAY | BANK_TRANSFER | CRYPTO
PaymentStatus:    PENDING | PROCESSING | COMPLETED | FAILED | CANCELLED | REFUNDED | EXPIRED
MerchantStatus:   PENDING | ACTIVE | SUSPENDED | TERMINATED
KybStatus:        NOT_SUBMITTED | SUBMITTED | APPROVED | REJECTED
MerchantTier:     STARTER | GROWTH | ENTERPRISE
Environment:      LIVE | SANDBOX
ApiKeyStatus:     ACTIVE | REVOKED | EXPIRED
ApiKeyType:       PUBLIC | SECRET
AccountType:      MERCHANT_AVAILABLE | MERCHANT_PENDING | CONSUMER_WALLET |
                  SYSTEM_FEE | SYSTEM_ACQUIRING | SYSTEM_SETTLEMENT_FLOAT |
                  SYSTEM_RESERVE | SYSTEM_SUSPENSE
AmlSeverity:      LOW | MEDIUM | HIGH | CRITICAL
AmlAlertStatus:   OPEN | INVESTIGATING | CLEARED | ESCALATED
SettlementStatus: PENDING | PROCESSING | SETTLED | FAILED
WalletStatus:     ACTIVE | FROZEN | CLOSED
LedgerEntryType:  WALLET_DEBIT | MERCHANT_CREDIT | FEE_CREDIT | PENDING_RELEASE |
                  SETTLEMENT_DEBIT | REFUND_DEBIT | FEE_REVERSAL |
                  WALLET_REFUND_CREDIT | ACQUIRING_CREDIT | ACQUIRING_DEBIT | ADJUSTMENT
```

---

*END OF REQUIREMENTS — Payment Gateway System v1.0*  
*Microservices Architecture | Liquibase XML | Kafka + REST | 9 Services*
