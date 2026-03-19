# Payment Gateway System

A production-grade payment gateway built with microservices architecture using Java 17 and Spring Boot 3.x. Supports multiple payment providers (Stripe, MoMo, ZaloPay, VNPay, Coinbase), double-entry bookkeeping, consumer wallets, AML compliance, and automated daily settlements.

---

## Architecture

```
External Clients (Merchants, Consumers, Admins)
                        │
                        ▼
              ┌─────────────────┐
              │   API Gateway   │  :8080
              │  (Spring Cloud) │  - JWT/API Key auth
              │                 │  - Rate limiting
              └────────┬────────┘
                       │
     ┌─────────────────┼──────────────────────────┐
     │                 │                           │
     ▼                 ▼                           ▼
┌──────────┐    ┌──────────────┐           ┌──────────────┐
│ Merchant │    │   Payment    │           │    Wallet    │
│ Service  │    │   Service    │           │   Service    │
│  :8081   │    │    :8082     │           │    :8084     │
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
             └───────────┘ └──────────┘    └──────────────┘
                    │
                    ▼
           ┌─────────────────┐
           │   Settlement    │
           │    Service      │
           │     :8085       │
           └─────────────────┘
```

### Services

| Service | Port | Description |
|---|---|---|
| `api-gateway` | 8080 | Entry point — JWT/API key auth, rate limiting, routing |
| `merchant-service` | 8081 | Merchant onboarding, KYB, API key management, balances |
| `payment-service` | 8082 | Payment creation, provider adapters, webhook ingestion |
| `ledger-service` | 8083 | Double-entry bookkeeping, account management |
| `wallet-service` | 8084 | Consumer wallet, top-up, transfer, On-Us payments |
| `settlement-service` | 8085 | Daily merchant payout, pending fund release |
| `aml-service` | 8086 | AML rules engine, fraud detection, alert management |
| `notification-service` | 8087 | Merchant webhook delivery, email, SMS notifications |
| `admin-service` | 8088 | Internal ops — KYB review, AML management, reports |

---

## Technology Stack

| Layer | Technology |
|---|---|
| Backend | Java 17 + Spring Boot 3.2.3 |
| API Gateway | Spring Cloud Gateway |
| Database | PostgreSQL 15 (one DB per service) |
| Cache | Redis 7 |
| Message Broker | Apache Kafka |
| DB Migration | Liquibase (XML changelog format) |
| Payment Providers | Stripe, MoMo, ZaloPay, VNPay, Coinbase Commerce |
| Security | Spring Security + JWT + API Key |
| Testing | JUnit 5 + Mockito + TestContainers + WireMock |
| Build | Maven (parent POM + modules) |
| Container | Docker + Docker Compose |

---

## Prerequisites

- Java 17+
- Maven 3.8+
- Docker & Docker Compose

---

## Getting Started

### 1. Clone the repository

```bash
git clone <repository-url>
cd core-payment
```

### 2. Configure environment variables

```bash
cp .env.example .env
# Edit .env with your credentials
```

### 3. Start infrastructure

```bash
docker-compose up -d
```

This starts:
- 8 PostgreSQL databases (one per service, ports 5433–5440)
- Redis (port 6379)
- Kafka + Zookeeper (port 9092)
- All Kafka topics are auto-created on startup

### 4. Build all modules

```bash
mvn clean install -DskipTests
```

### 5. Run tests

```bash
mvn test
```

Tests use TestContainers — Docker must be running. Each service starts its own PostgreSQL, Redis, and Kafka containers automatically.

---

## API Overview

All responses follow a standard envelope:

```json
{
  "success": true,
  "data": { ... },
  "message": "Operation successful",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

### Authentication

| Actor | Method |
|---|---|
| Merchant (dashboard) | JWT Bearer token |
| Merchant (API calls) | `sk_live_xxx` / `pk_live_xxx` API key |
| Consumer | JWT Bearer token |
| Admin | JWT + role check |
| Provider webhooks | HMAC-SHA256 per provider |
| Service-to-service | `X-Internal-Service-Key` header |

### Key Endpoints

**Payments**
```
POST   /api/v1/payments              # Create payment (returns paymentUrl/QR)
GET    /api/v1/payments/{id}         # Query payment status
POST   /api/v1/payments/{id}/refund  # Issue refund
POST   /api/v1/payments/{id}/cancel  # Cancel pending payment
GET    /api/v1/payments              # List payments (paginated)
```

**Merchants**
```
POST   /api/v1/merchants/register          # Register (returns sandbox keys)
GET    /api/v1/merchants/me                # Get profile
GET    /api/v1/merchants/me/balance        # Balance breakdown
POST   /api/v1/merchants/kyb/documents     # Upload KYB document
```

**Wallet**
```
POST   /api/v1/wallet/topup       # Top up wallet
POST   /api/v1/wallet/pay         # Pay to merchant (On-Us)
GET    /api/v1/wallet/balance     # Get balance
GET    /api/v1/wallet/transactions # Transaction history
```

**Webhooks** (direct — not through gateway)
```
POST   /webhooks/stripe
POST   /webhooks/momo
POST   /webhooks/zalopay
POST   /webhooks/vnpay
POST   /webhooks/crypto
```

---

## Kafka Topics

| Topic | Producer | Consumers |
|---|---|---|
| `payment.created` | payment-service | aml-service |
| `payment.completed` | payment-service | ledger-service, notification-service, settlement-service |
| `payment.failed` | payment-service | notification-service |
| `payment.refunded` | payment-service | ledger-service, notification-service |
| `wallet.topup` | wallet-service | ledger-service, aml-service |
| `wallet.transfer` | wallet-service | ledger-service, aml-service |
| `merchant.kyb.approved` | admin-service | merchant-service, notification-service |
| `aml.alert.created` | aml-service | notification-service, admin-service |
| `settlement.completed` | settlement-service | ledger-service, notification-service |

---

## Project Structure

```
core-payment/
├── pom.xml                    # Parent POM with shared dependency versions
├── docker-compose.yml         # Local dev environment
├── .env.example               # Environment variables template
├── docs/
│   └── REQUIREMENTS.md        # Full system specification
├── common-lib/                # Shared classes: ApiResponse, events, exceptions
├── api-gateway/               # Spring Cloud Gateway + auth filters
├── merchant-service/          # Merchant management + API key service
├── payment-service/           # Payment processing + provider adapters
├── ledger-service/            # Double-entry bookkeeping
├── wallet-service/            # Consumer wallet
├── settlement-service/        # Daily settlement jobs
├── aml-service/               # AML rules engine
├── notification-service/      # Webhook delivery + email/SMS
└── admin-service/             # Internal operations
```

---

## Security

- API keys are BCrypt-hashed (strength 12) — raw key shown **once only** at creation
- Webhook signatures verified via HMAC-SHA256 per provider before any processing
- All ledger operations use `SELECT FOR UPDATE` — no negative balances permitted
- `ledger_entry` table is append-only — no updates or deletes
- Internal service endpoints are never exposed through the API gateway
- `X-Merchant-Id` header is set only by the gateway — never trusted from clients

---

## Scheduled Jobs

| Service | Job | Schedule |
|---|---|---|
| wallet-service | Reset daily spending limits | `0 0 0 * * *` (midnight) |
| settlement-service | Release pending funds | `0 0 1 * * *` (1am) |
| settlement-service | Daily settlement payout | `0 0 2 * * *` (2am) |
| settlement-service | Reconciliation checks | `0 0 3 * * *` (3am) |

---

## AML Rules

| Rule | Condition | Severity |
|---|---|---|
| `LARGE_TRANSACTION` | Single transaction > 50,000,000 VND | HIGH |
| `RAPID_SMALL_TX` | > 10 transactions in 10 minutes | HIGH |
| `DAILY_LIMIT_BREACH` | Merchant daily volume > 500,000,000 VND | MEDIUM |
| `NEW_MERCHANT_HIGH_VOL` | New merchant > 50M VND in first 7 days | HIGH |
| `REFUND_RATIO_HIGH` | Refund rate > 20% | MEDIUM |
| `CROSS_BORDER` | Non-local currency detected | LOW |
| `DORMANT_SPIKE` | No activity 30+ days then > 10M VND | MEDIUM |

---

## Development Notes

- **Liquibase XML** changelogs only — no SQL scripts, no Flyway
- Every changeset must include a `<rollback>` section
- Idempotency key format: `{service}:{action}:{id}`
- Every Kafka consumer checks `processed_event` table before processing
- Use `${ENV_VAR:default}` pattern — no hardcoded credentials

See [`REQUIREMENTS.md`](REQUIREMENTS.md) for full specification including database schemas, transaction flows, and implementation phases.
