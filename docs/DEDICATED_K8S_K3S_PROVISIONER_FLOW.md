# End-to-End Dedicated Kubernetes Provisioning Flow (`K3S` & `K8S` — `SINGLE` & `HYBRID`)

This document illustrates the complete lifecycle from a Customer (`a8s-frontend`) or Admin (`a8s-admin`) configuring a cluster all the way to a live, hardened, Auto-Bootstrapped, Argo CD-connected Kubernetes cluster.

---

## 1. End-to-End Architecture Flowchart (`K3S` vs `K8S` · `SINGLE` vs `HYBRID`)

```mermaid
flowchart TD
    USER["Customer (a8s-frontend :3000) or Admin (a8s-admin :3001)"]
    GW["gateway-server (:9999) + Eureka (:8761)\nJWT Validation & lb:// Service Routing"]

    subgraph STEP1["Phase 1: Interactive Configuration & Live Preview"]
        AVAIL["a8s-provisioner-service (:20277)\nGET /api/v1/provisioner/catalog/availability\nGrouped by Metro (HYBRID) & by Provider (SINGLE)"]
        CONFIG["User Selects:\n1. Engine: K3S (~2m) or K8S Kubespray (~15m)\n2. Topology: SINGLE or HYBRID (WireGuard)\n3. Security Profile: DEV / PRODUCTION_HA / ENTERPRISE\n4. Placement Strategy: Same Zone | Custom Split | Spread | Random"]
        PREVIEW["a8s-provisioner-service (:20277)\nPOST /api/v1/provisioner/clusters/plan-preview\nResolves VM table, WireGuard flag, warnings & price"]
    end

    subgraph STEP2["Phase 2: Payment & Cluster Registration"]
        KHQR["a8s-billing-service (:20270) <-> NBC Bakong API\nPOST /api/v1/billing/cluster-orders/khqr\nGenerates Bakong KHQR & polls payment-status every 3s"]
        K_BILL["Apache Kafka Topic: a8s.billing.events\nCLUSTER_ORDER_PAID / CLUSTER_ORDER_TERMINATED"]
        REG["a8s-cluster (:20260)\nPOST /api/v1/clusters/agent-token (SELL + autoBootstrap=true)\nGenerates clusterId & install-agent.yaml token URL"]
    end

    subgraph STEP3["Phase 3: Multi-Cloud & On-Premise Infrastructure (OpenTofu)"]
        PROV["a8s-provisioner-service (:20277)\nKubesprayPipelineProvisionerAdapter\nWindows Dev: DOCKER runner | K8s Prod: NATIVE pod\nInjects ~/.a8s/secrets.properties or K8s Secrets\nSaves AES-256-GCM Encrypted SSH Key in PostgreSQL"]

        TF["provision-cluster.sh — OpenTofu Apply\nLoops over 1+ Placements (Local / GCS / PG Locked Backend)"]
        P_CLOUD["Cloud Providers:\nGCP | AWS | DigitalOcean | Unlimited Future Clouds"]
        P_ONPREM["On-Premise Data Centers:\nProxmox VE | Bare-Metal / vSphere / KVM"]
        K_CLU["Apache Kafka Topic: a8s.cluster.events\nCLUSTER_PROVISIONED / FAILED / DESTROYED\n-> Billing Metering, Notifications & Audit Logs"]
    end

    subgraph STEP4["Phase 4: Network, Hardening & Cluster Install (Ansible)"]
        SSH["Generate per-cluster Inventories & Wait for SSH\n(ServerAliveInterval=30 keepalives)"]
        CIS["CIS OS Hardening (PRODUCTION_HA / ENTERPRISE)\nos-hardening.yml: Key-only SSH, sysctl, unattended-upgrades"]
        WG_DEC{"WireGuard Required?\n(HYBRID or Cross-Region)"}
        WG["Ansible WireGuard Full-Mesh (10.200.0.x)\nPost-Quantum PresharedKey + behind_nat Outbound Keepalive"]
        VPC["Native VPC / LAN Private IPs\n(Skips WireGuard)"]
        ENG_DEC{"Selected Engine?"}

        K3S["K3S (Ansible k3s_setup/site.yml)\n• Optional HAProxy+Keepalived VIP\n• k3s_master: --cluster-init, --secrets-encryption, 6h etcd S3 snapshots\n• k3s_worker: Zero-SPOF Localhost HAProxy (127.0.0.1:6443 -> all Masters)\n• --flannel-iface wg0 if HYBRID"]
        K8S["K8S (Ansible Kubespray cluster.yml)\n• Upstream kubeadm Kubernetes\n• kube_encrypt_secret_data=true\n• loadbalancer_apiserver_localhost=true (Zero-SPOF)\n• 6-hourly etcdctl snapshot cron (etcd-backup.yml)"]
    end

    subgraph STEP5["Phase 5: Zero-Touch Control Plane Handover"]
        AGENT["install-a8s-agent.yml on master01\nAuto-detects k3s.yaml or admin.conf -> kubectl apply a8s-agent"]
        WSS["a8s-agent -> gateway-server -> a8s-cluster\n(/api/v1/clusters/agent/ws — works even with 6443 closed!)"]
        BOOT["AgentWebSocketHandler receives AGENT_HELLO\nAuto-Bootstrap 1/4..3/4: Preflight -> Compat -> Namespaces, Ingress, Storage"]
        ARGO["Auto-Connect Argo CD Agent 4/4\nSigns mTLS Cert -> Deploys Spoke Agent -> Persists CONNECTED"]
        READY(["DONE: Cluster ACTIVE & Argo CD CONNECTED — Ready for App Deployments!"])
    end

    USER -->|"1. HTTPS REST"| GW
    GW -->|"2. HTTP lb://provisioner-service"| AVAIL --> CONFIG
    CONFIG -->|"3. HTTP lb://provisioner-service"| PREVIEW
    PREVIEW -->|"4a. HTTP lb://billing-service (Customer Pay)"| KHQR
    KHQR -->|"4b. Kafka Publish (CLUSTER_ORDER_PAID)"| K_BILL
    KHQR -->|"5a. Bakong PAID -> HTTP lb://a8s-cluster"| REG
    PREVIEW -->|"5b. Admin Direct -> HTTP lb://a8s-cluster"| REG
    REG -->|"6a. HTTP lb://provisioner-service"| PROV
    K_BILL -->|"6b. Kafka Consume (Async Trigger)"| PROV
    PROV -->|"7. Docker / Native Exec + Secret Env Injection"| TF
    TF -->|"8. OpenTofu HTTPS API"| P_CLOUD & P_ONPREM
    P_CLOUD & P_ONPREM -->|"9. Standard nodes[] JSON -> Ansible SSH :22"| SSH
    SSH -->|"10. Ansible SSH :22"| CIS --> WG_DEC
    WG_DEC -->|"Yes -> Ansible SSH :22"| WG --> ENG_DEC
    WG_DEC -->|"No"| VPC --> ENG_DEC
    ENG_DEC -->|"K3S -> Ansible SSH :22"| K3S --> AGENT
    ENG_DEC -->|"K8S -> Ansible SSH :22"| K8S --> AGENT
    PROV -->|"11. Kafka Publish (After Install)"| K_CLU
    AGENT -->|"12. Outbound WSS (lb:ws://a8s-cluster)"| WSS
    WSS -->|"13. Over WSS Tunnel"| BOOT
    BOOT -->|"14. Over WSS + mTLS Cert Sign"| ARGO --> READY
```

---

## 2. Step-by-Step Request & Inter-Service Communication Sequence (Steps 1 → 16)

```mermaid
sequenceDiagram
    actor User as Customer (a8s-frontend)
    participant GW as gateway-server (:9999 + Eureka)
    participant Billing as a8s-billing-service (:20270)
    participant Kafka as Apache Kafka Event Bus
    participant Cluster as a8s-cluster (:20260)
    participant Prov as a8s-provisioner-service (:20277)
    participant IaC as OpenTofu + Ansible Runner
    participant VMs as Cloud / On-Premise VMs

    User->>GW: 1. [HTTPS REST] GET /catalog/availability & POST /plan-preview
    GW->>Prov: [HTTP lb://provisioner-service] Forward with JWT
    Prov-->>User: Exact VM table, WireGuard flag, warnings & price

    User->>GW: 2. [HTTPS REST] POST /billing/cluster-orders/khqr
    GW->>Billing: [HTTP lb://billing-service] Create Bakong KHQR order
    Billing-->>User: Bakong KHQR QR Code + md5 + orderId
    loop Every 3 seconds until PAID
        User->>GW: [HTTPS REST] GET /billing/cluster-orders/payment-status?md5=...
        GW->>Billing: [HTTP lb://billing-service] Poll NBC Bakong API
        Billing-->>User: status: PENDING -> PAID
    end

    Billing->>Kafka: 3a. [Kafka Publish] Topic a8s.billing.events (CLUSTER_ORDER_PAID)
    Kafka->>Prov: 3b. [Kafka Consume] KafkaClusterOrderEventConsumer (async backup)

    User->>GW: 4. [HTTPS REST] POST /clusters/agent-token (planTierTag=SELL, autoBootstrap=true)
    GW->>Cluster: [HTTP lb://a8s-cluster] Register SELL cluster
    Cluster-->>User: clusterId + install-agent.yaml URL (with agent token)

    User->>GW: 5. [HTTPS REST] POST /provisioner/clusters/customer-provision
    GW->>Prov: [HTTP lb://provisioner-service] Launch provisioning job
    Prov-->>User: 202 ACCEPTED (status = PROVISIONING)

    Prov->>IaC: 6. [Process / Docker Exec] provision-cluster.sh (inject secrets + encrypted SSH key)
    IaC->>VMs: 7. [OpenTofu HTTPS API] tofu apply across Cloud & On-Premise placements
    VMs-->>IaC: Standardized nodes[] JSON (IPs, zones, behind_nat)
    IaC->>VMs: 8. [Ansible SSH :22] Wait for SSH + CIS OS Hardening (os-hardening.yml)

    opt WireGuard Required (HYBRID or Cross-Region)
        IaC->>VMs: 9. [Ansible SSH :22] Deploy & Verify WireGuard Full-Mesh (10.200.0.x + PSK)
    end

    alt Engine == K3S
        IaC->>VMs: 10A. [Ansible SSH :22] k3s_setup/site.yml (HA Masters + Localhost HAProxy LB Workers)
    else Engine == K8S
        IaC->>VMs: 10B. [Ansible SSH :22] Kubespray cluster.yml + 6h etcd-backup.yml
    end

    IaC->>VMs: 11. [Ansible SSH :22] install-a8s-agent.yml (kubectl apply a8s-agent)
    IaC-->>Prov: merged_nodes.json + AES-256 Encrypted SSH Key saved to PostgreSQL (RUNNING)

    Prov->>Kafka: 12. [Kafka Publish] Topic a8s.cluster.events (CLUSTER_PROVISIONED)
    Kafka-->>Billing: [Kafka Consume] Start Hourly PAYG Metering & Notify User

    VMs->>GW: 13. [Outbound WSS] /api/v1/clusters/agent/ws (AGENT_HELLO)
    GW->>Cluster: [WS lb:ws://a8s-cluster] Persistent Agent Tunnel (works with 6443 closed!)
    Cluster->>VMs: 14. [Over WSS Tunnel] Auto-Bootstrap 1/4..3/4 (Namespaces, Ingress, Storage, Telemetry)
    Cluster->>VMs: 15. [Over WSS + mTLS] Auto-Connect Argo CD Agent 4/4 (Sign cert + Spoke Agent)
    Cluster-->>User: 16. Cluster Status = ACTIVE & Argo CD = CONNECTED!
```

---

## 3. Scale & Destroy Lifecycle (Zero Downtime & Zero Idle Cost)

- **Scale Up / Scale Down:** `PATCH /api/v1/provisioner/clusters/{id}/scale` restores the encrypted SSH key from PostgreSQL, runs **`drain-nodes.yml`** (`kubectl cordon` + `drain` honoring PodDisruptionBudgets) on removed nodes, updates OpenTofu, and runs `k3s_setup/site.yml` or Kubespray `scale.yml`.
- **Destroy:** Deleting the cluster from `/clusters` or clicking **Destroy VM** in `a8s-admin` runs `tofu destroy -auto-approve` across every cloud & on-premise placement in that cluster's workspace, immediately removing all VMs, disks, static IPs, and firewall rules (**$0 idle cost**).


---

## 4. Inter-Service Communication Map (Numbered Start → Finish: Steps 1 to 12)

Follow the numbered arrows **1 → 12** from top to bottom to see the exact order in which every service talks to the next:

```mermaid
flowchart TD
    START(["START: Customer (a8s-frontend :3000) or Admin (a8s-admin :3001)"])

    GW["gateway-server (:9999)\nJWT Auth + Rate Limit + Eureka (:8761) lb://"]

    PROV["a8s-provisioner-service (:20277)\nCatalog, PlacementPlanner & IaC Runner"]
    BILL["a8s-billing-service (:20270)\nBakong KHQR Checkout & PAYG Metering"]
    BAKONG["NBC Bakong KHQR API"]
    T_BILL["Kafka Topic: a8s.billing.events\nCLUSTER_ORDER_PAID / TERMINATED"]

    CLU["a8s-cluster (:20260)\nAgent Hub, Auto-Bootstrap & Argo CD"]

    CLOUD["Cloud & On-Premise APIs\n(GCP, AWS, DO, Proxmox, Bare-Metal)"]
    TARGET["Provisioned K3s / K8s Cluster\n(VMs + WireGuard + a8s-agent + argocd-agent)"]

    T_CLU["Kafka Topic: a8s.cluster.events\nCLUSTER_PROVISIONED / FAILED / DESTROYED"]
    DOWN["Downstream Consumers\n(Billing Metering, Notifications, Audit Logs)"]

    ARGO["Central Argo CD Hub"]
    DONE(["DONE: Cluster ACTIVE & Argo CD CONNECTED — Ready for App Deployments!"])

    START -->|"1. HTTPS REST"| GW
    GW -->|"2. HTTP lb:// (GET /availability & POST /plan-preview)"| PROV
    GW -->|"3. HTTP lb:// (POST /billing/cluster-orders/khqr)"| BILL
    BILL -->|"4. HTTPS (Generate KHQR & Poll until PAID)"| BAKONG
    BILL -->|"5a. Kafka Publish (CLUSTER_ORDER_PAID)"| T_BILL
    GW -->|"5b. HTTP lb:// (POST /clusters/agent-token -> clusterId + token)"| CLU
    T_BILL -->|"6a. Kafka Consume (Async Trigger)"| PROV
    GW -->|"6b. HTTP lb:// (POST /provisioner/clusters/customer-provision)"| PROV

    PROV -->|"7. OpenTofu API (Create VMs, Static IPs & Firewalls)"| CLOUD
    CLOUD -->|"8. Boots Ubuntu VMs"| TARGET
    PROV -->|"9. Ansible over SSH (CIS Hardening -> WireGuard -> K3S/K8S -> a8s-agent)"| TARGET

    PROV -->|"10. Kafka Publish (CLUSTER_PROVISIONED)"| T_CLU
    T_CLU -->|"10b. Kafka Consume (Start Hourly Billing & Notify User)"| DOWN

    TARGET -->|"11. Outbound WSS via Gateway (AGENT_HELLO -> Auto-Bootstrap 1/4..3/4)"| CLU
    CLU -->|"12a. Auto-Connect Argo CD 4/4 (Sign mTLS Cert)"| ARGO
    TARGET -->|"12b. Outbound mTLS (argocd-agent sync)"| ARGO
    ARGO --> DONE
```

### Chronological Step-by-Step Protocol Reference

| Step | Protocol | Caller / Producer | Target / Consumer | Operation |
| :-: | :--- | :--- | :--- | :--- |
| **1** | **HTTPS REST** | `a8s-frontend` / `a8s-admin` | `gateway-server` (`:9999`) | User opens Wizard; Gateway validates JWT & discovers services via Eureka (`:8761`). |
| **2** | **HTTP (`lb://`)** | `gateway-server` | `a8s-provisioner-service` (`:20277`) | `GET /catalog/availability` & `POST /plan-preview` (4 strategies + live price). |
| **3–4** | **HTTP + HTTPS** | `gateway-server` → `a8s-billing-service` | `NBC Bakong API` | `POST /billing/cluster-orders/khqr` generates KHQR; polls `payment-status` until `PAID`. |
| **5a** | **Kafka (`a8s.billing.events`)** | `a8s-billing-service` | `a8s-provisioner-service` | Publishes `CLUSTER_ORDER_PAID` (or `CLUSTER_ORDER_TERMINATED` on cancel). |
| **5b** | **HTTP (`lb://`)** | `gateway-server` | `a8s-cluster` (`:20260`) | Registers `SELL` cluster (`autoBootstrap=true`) → returns `clusterId` + `install-agent.yaml` URL. |
| **6** | **HTTP / Kafka** | `gateway-server` / `a8s.billing.events` | `a8s-provisioner-service` | Starts async provisioning job (saves AES-256 encrypted SSH key in PostgreSQL). |
| **7–8** | **OpenTofu API** | `a8s-provisioner-service` | Cloud / On-Premise APIs | Creates VMs, static IPs & firewalls across 1 (`SINGLE`) or 2+ (`HYBRID`) placements. |
| **9** | **Ansible (SSH)** | `a8s-provisioner-service` | Provisioned VMs | Runs CIS Hardening → WireGuard (`HYBRID` + PSK) → `K3S` (`k3s_setup`) or `K8S` (`Kubespray`) → `install-a8s-agent.yml`. |
| **10** | **Kafka (`a8s.cluster.events`)** | `a8s-provisioner-service` | Billing, Notifications, Audit | Broadcasts `CLUSTER_PROVISIONED` (or `CLUSTER_FAILED` / `CLUSTER_DESTROYED`). |
| **11** | **Outbound `WSS`** | `a8s-agent` (on cluster) | `gateway-server` → `a8s-cluster` | Sends `AGENT_HELLO` → `a8s-cluster` automatically runs Bootstrap `[1/4..3/4]` (works even with Private API `6443` closed!). |
| **12** | **mTLS (`argocd-agent`)** | `a8s-cluster` + Spoke Cluster | Central Argo CD Hub | `[4/4]` Signs mTLS cert, deploys `argocd-agent`, marks cluster **`ACTIVE` & `CONNECTED`**. |


---

## 5. Why the Entire Flow Is Zero-Touch Automated

The whole system runs end-to-end without manual human intervention because **each layer hands off automatically to the next over the right communication protocol**:

1. **HTTP / REST (`gateway-server` + Eureka `lb://`) — Instant UI Handshake**
   - Handles real-time user interaction: fetching available metros/zones, previewing the exact VM placement & price, generating Bakong KHQR, and registering the cluster.
2. **Apache Kafka (`a8s.billing.events` & `a8s.cluster.events`) — Event-Driven Triggers**
   - Decouples microservices so when one stage finishes (`CLUSTER_ORDER_PAID`, `CLUSTER_PROVISIONED`, `CLUSTER_DESTROYED`), downstream services wake up automatically for provisioning, hourly PAYG billing metering, notifications, and audit logs.
3. **Cloud / Proxmox APIs (OpenTofu) + SSH (Ansible) — Machine-to-Machine Infrastructure**
   - Converts the JSON placement spec into real VMs, firewalls, WireGuard mesh, CIS OS hardening, `K3s` / `K8s`, and installs `a8s-agent` without anyone touching a terminal.
4. **Outbound WebSocket (`WSS`: `a8s-agent` → `a8s-cluster`) + `mTLS` (Argo CD) — Self-Registering Control Plane**
   - The second the new cluster comes alive, `a8s-agent` phones home (`AGENT_HELLO`) over outbound `WSS` (even when port `6443` is closed in Enterprise Private API mode), automatically triggering **Auto-Bootstrap** (`[1/4..3/4]`) and **Auto-Connect Argo CD** (`[4/4]`).

> **Summary:** HTTP starts the order → Kafka coordinates services → OpenTofu & Ansible build the cluster → Outbound `WSS` + `mTLS` completes onboarding automatically.
