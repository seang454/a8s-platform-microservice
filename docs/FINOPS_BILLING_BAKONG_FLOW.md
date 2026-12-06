# A8S FinOps, Billing & Bakong KHQR Payment Flow

## 1. End-to-End Flow Overview

```text
[1] UI Loads Pricing & Current Plan (HTTP)
    a8s-frontend ──► gateway-server (9999) ──► a8s-billing-service (20270)
      • GET /api/v1/workspaces/quota-pricing
      • GET /api/v1/workspaces/entitlements

[2] User Submits Plan Upgrade (HTTP)
    POST /api/v1/workspaces/quota-requests
      ├── FREE ($0)       ──► Upgrade immediately (go to Step 4)
      ├── EDUCATION ($0)  ──► Upload student proof -> PENDING_REVIEW
      │                       Admin approves: POST /api/v1/billing/education-requests/{id}/approve
      │                       ──► (go to Step 4)
      └── PAID (PLUS/PRO/PREMIUM)
                          ──► Generate EMVCo Bakong KHQR + md5 locally
                          ──► Return { qrString, md5, amount } to UI

[3] User Scans KHQR & UI Polls Payment Status (HTTP via Cambodia Relay)
    User pays in ABA / Bakong / ACLEDA mobile app
    a8s-frontend polls: GET /api/v1/workspaces/quota-requests/payment-status?md5=...
      ──► a8s-billing-service
      ──► https://bakong-relay.seang.shop/v1/check_transaction_by_md5 (Cambodia VM)
      ──► https://api-bakong.nbc.gov.kh/v1/check_transaction_by_md5 (Official NBC)
      ──► Returns PAID + transactionHash

[4] Event Sourcing + Database + Kafka Broadcast (Async)
    a8s-billing-service dispatches via Axon CommandGateway:
      CreateBillingAccountCommand / UpgradeSubscriptionPlanCommand
      ├──► PostgreSQL (db_a8s_billing)  ──► BillingAccountProjection updates plan tier
      └──► Kafka (Axon.BillingService.Events)
             ├──► a8s-audit-service         (records tamper-proof audit log)
             └──► a8s-notification-service  (sends upgrade receipt/email)
```

---

## 2. Sequence Diagram

```mermaid
sequenceDiagram
    actor User
    participant UI as a8s-frontend
    participant GW as gateway-server (9999)
    participant Billing as a8s-billing-service (20270)
    participant Relay as bakong-relay.seang.shop (KH VM)
    participant NBC as api-bakong.nbc.gov.kh (NBC)
    participant PG as PostgreSQL (db_a8s_billing)
    participant Kafka as Kafka (Axon.BillingService.Events)
    participant Audit as a8s-audit-service

    User->>UI: Open Pricing & Upgrade page
    UI->>GW: GET /api/v1/workspaces/quota-pricing & /entitlements
    GW->>Billing: Route via lb://billing-service
    Billing-->>UI: Plans, prices & current tier

    User->>UI: Select PAID plan (PLUS / PRO / PREMIUM)
    UI->>GW: POST /api/v1/workspaces/quota-requests
    GW->>Billing: Forward request
    Billing->>Billing: Generate EMVCo KHQR + md5 locally
    Billing-->>UI: { qrString, md5, amount, status: "PENDING_PAYMENT" }

    User->>User: Scan KHQR with ABA / Bakong / ACLEDA app

    loop Every few seconds until PAID
        UI->>GW: GET /api/v1/workspaces/quota-requests/payment-status?md5=...
        GW->>Billing: Check status
        Billing->>Relay: POST /v1/check_transaction_by_md5 (X-Relay-Key + Bearer JWT)
        Relay->>NBC: Forward from Cambodia IP
        NBC-->>Relay: responseCode: 0 (PAID) + txHash
        Relay-->>Billing: JSON response
    end

    Billing->>PG: Axon CommandGateway -> BillingAccountProjection (plan upgraded)
    Billing->>Kafka: Publish event to Axon.BillingService.Events
    Kafka->>Audit: Auto-record audit log
    Billing-->>UI: { status: "PAID", planTier: "PRO" }
```

---

## 3. Where HTTP vs. Kafka Is Used

| Step | Transport | Why |
|---|---|---|
| Load pricing & entitlements | **HTTP/REST** | Instant UI read |
| Submit quota request & generate KHQR | **HTTP/REST** | Immediate QR code display |
| Poll Bakong payment status (`md5`) | **HTTP/REST** | Real-time payment confirmation for UI |
| Broadcast plan upgrade event | **Kafka (`Axon.BillingService.Events`)** | Async fan-out to `a8s-audit-service` and `a8s-notification-service` |
| React to new workspace creation | **Kafka (`a8s.workspace.events`)** | Inbound listener (`billing-service-workspace-group`) |

---

## 4. Subscription Plans & Pricing

| Tier | Monthly Price | Quota | Approval Flow |
|---|---|---|---|
| **FREE** | `$0` | 4 CPU / 4Gi RAM / 15Gi Storage | Instant |
| **EDUCATION** | `$0` | 6 CPU / 6Gi RAM / 30Gi Storage | Student proof upload → Admin approval |
| **PLUS** | `$21` | 6 CPU / 6Gi RAM / 30Gi Storage | Bakong KHQR → Auto-upgrade on `PAID` |
| **PRO** | `$29` | 8 CPU / 8Gi RAM / 50Gi Storage | Bakong KHQR → Auto-upgrade on `PAID` |
| **PREMIUM** | `$49` + `$0.20/extra Gi` | 8 CPU / 8Gi RAM / 100Gi+ Storage | Bakong KHQR → Auto-upgrade on `PAID` |

> **Test Mode:** Setting `BAKONG_TEST_MODE=true` charges **`$0.01`** for all paid plans so you can test real Bakong KHQR payments cheaply. Setting `BAKONG_MOCK_MODE=true` simulates `PAID` after 4 seconds without calling NBC.

---

## 5. Key Implementation Files

- **REST Controller:** `operational-services/a8s-billing-service/billing-application/src/main/java/co/istad/billing/application/rest/WorkspaceBillingFinOpsController.java`
- **FinOps Application Service:** `operational-services/a8s-billing-service/billing-domain/billing-application-service/src/main/java/co/istad/billing/service/WorkspaceBillingFinOpsServiceImpl.java`
- **Bakong KHQR Adapter:** `operational-services/a8s-billing-service/billing-infrastructure-payment/src/main/java/co/istad/billing/infrastructure/payment/adapter/BakongKhqrPaymentAdapter.java`
- **Service Config:** `config-repo/billing-service/billing-service.yml`
- **Gateway Route (`a8s-billing-finops-route`):** `config-repo/gateway-server/gateway-server.yml`
- **Cambodia Relay Guide:** `docs/BAKONG_CAMBODIA_RELAY_SETUP.md`
