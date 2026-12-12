# A8S Provisioner Service (`a8s-provisioner-service`)

On-demand, zero-idle-cost Kubernetes & VM provisioning engine supporting **unlimited Cloud Providers** (Hetzner, DigitalOcean, Vultr, AWS, GCP, Azure) and **On-Premise Data Centers** (Proxmox VE, VMware vSphere, KVM) via **Hexagonal Architecture (Ports & Adapters)** + **OpenTofu**.

---

## Architecture Diagram (Top-to-Bottom Flow)

```mermaid
flowchart TD
    subgraph UI["1. User Interfaces"]
        Admin["Admin Portal (a8s-admin)\nSetup Providers, Regions & Node Plans"]
        Client["Client Portal (a8s-frontend)\nPick Plan, Nodes, HA & Pay KHQR"]
    end

    subgraph CORE["2. Payment & Cluster Control Plane"]
        Billing["a8s-billing-service\nVerify Bakong KHQR / Prepaid Wallet\nHourly Pay-As-You-Go Metering"]
        Cluster["a8s-cluster\nCreate Cluster Record & Agent Token\nAuto-Bootstrap & Argo CD Connect"]
    end

    subgraph PROV["3. Infrastructure Provisioner (a8s-provisioner-service :20277)"]
        CoreSvc["Hexagonal Core\n(ClusterProvisioningService)"]
        DB[("PostgreSQL: db_a8s_provisioner\ninfra_providers | infra_regions\ncluster_node_plans | provisioned_clusters\nprovisioning_jobs")]
        Secrets["~/.a8s/secrets.properties\n(Cloud & Proxmox API Keys)"]
        Port["InfrastructureProvisionerPort\n(Hexagonal Output Port)"]
        Mock["MockAdapter\n(Free Local Dry-Run)"]
        Tofu["OpenTofuAdapter\n(tofu apply / scale / destroy)"]
    end

    subgraph INFRA["4. Real Infrastructure (Zero Idle Cost Until Paid)"]
        Cloud["Any Cloud Provider\n(Hetzner / DigitalOcean / Vultr / AWS)"]
        DC["Your Future Data Center\n(Proxmox VE / VMware / KVM)"]
        NewK8s["New Client K3s Cluster\n1. VM boots with cloud-init\n2. Installs K3s + a8s-agent\n3. Dials outbound WSS back to a8s-cluster\n4. Auto-Bootstraps -> Status: ACTIVE"]
    end

    Admin -->|"Manage Catalog"| CoreSvc
    Client -->|"Step 1: Checkout & Pay"| Billing
    Billing -->|"Step 2: Kafka CLUSTER_ORDER_PAID"| Cluster
    Cluster -->|"Step 3: Provision + install-agent.yaml URL"| CoreSvc

    CoreSvc --- DB
    CoreSvc -->|"Step 4: Route by driver_type"| Port
    Port --> Mock
    Port --> Tofu
    Secrets -.->|"Inject API Token"| Tofu

    Tofu -->|"Step 5a: Cloud .tf module"| Cloud
    Tofu -->|"Step 5b: On-Prem .tf module"| DC
    Cloud -->|"Step 6: VM Boots"| NewK8s
    DC -->|"Step 6: VM Boots"| NewK8s
```

---

## Reading It in 6 Simple Steps

1. **Client pays** via Bakong KHQR (or Prepaid Wallet for Hourly Pay-As-You-Go) in `a8s-frontend` -> `a8s-billing-service`. *(0 servers exist before this step!)*
2. **`a8s-billing-service`** publishes `CLUSTER_ORDER_PAID` to Kafka.
3. **`a8s-cluster`** creates the cluster record + unique `a8s-agent` install URL, and calls **`a8s-provisioner-service`**.
4. **`a8s-provisioner-service`** looks up the provider/region/plan in `db_a8s_provisioner`, injects the API token from `~/.a8s/secrets.properties`, and routes through `InfrastructureProvisionerPort` to either **`MockAdapter`** (free testing) or **`OpenTofuAdapter`** (real VMs).
5. **`OpenTofuAdapter`** runs `tofu apply` against the matching `.tf` module (Cloud or your own Proxmox Data Center).
6. **The new VM boots**, `cloud-init` installs **K3s + `a8s-agent`**, the agent dials home to `a8s-cluster` over WSS, and **Auto-Bootstrap + Argo CD** run automatically until the cluster is **`ACTIVE`**. *(On cancel or $0 wallet balance, `tofu destroy` deletes everything automatically!)*

---

## End-to-End Lifecycle (Pay-As-You-Go & Auto-Destroy)

```mermaid
sequenceDiagram
    actor Client as Client (a8s-frontend)
    participant Billing as a8s-billing-service
    participant Cluster as a8s-cluster
    participant Prov as a8s-provisioner-service
    participant Infra as Cloud / Data Center (OpenTofu)
    participant K8s as New K3s Cluster (a8s-agent)

    Note over Client,Infra: Phase 1 - Zero Servers Running Until Paid
    Client->>Prov: Browse Providers, Regions & Node Plans (DB Catalog)
    Client->>Billing: Select Plan, Nodes, HA, Hourly/Monthly + Pay Bakong KHQR
    Billing-->>Client: Payment Confirmed (PAID)

    Note over Billing,K8s: Phase 2 - Automated Provisioning & Bootstrap
    Billing->>Cluster: Kafka: CLUSTER_ORDER_PAID
    Cluster->>Prov: POST /api/v1/provisioner/clusters (with install-agent.yaml URL)
    Prov->>Infra: tofu apply (cluster.tfvars.json + cloud-init)
    Infra-->>Prov: VMs Created (IDs & IPs saved to provisioned_clusters)
    Infra->>K8s: VM boots -> installs K3s -> installs a8s-agent
    K8s->>Cluster: a8s-agent connects via WSS
    Cluster->>K8s: Auto-Bootstrap + Auto-Connect Argo CD Agent
    Cluster-->>Client: Cluster Status = ACTIVE (Ready to Deploy)

    Note over Billing,Infra: Phase 3 - Pay-As-You-Go & Auto-Cleanup
    loop Every Hour (if billing_cycle = HOURLY)
        Billing->>Billing: Deduct (price_hourly_usd * node_count + ha_fee) from Wallet
    end
    Client->>Billing: Cancel Cluster (or Wallet reaches $0)
    Billing->>Cluster: Kafka: CLUSTER_ORDER_TERMINATED
    Cluster->>Prov: DELETE /api/v1/provisioner/clusters/{clusterId}
    Prov->>Infra: tofu destroy (Deletes all VMs, Disks, IPs -> $0 Idle Cost)
```

---

## Database Schema (`db_a8s_provisioner`)

| # | Table | Purpose |
| :--- | :--- | :--- |
| **1** | `infra_providers` | Registry for unlimited Cloud Providers (`CLOUD`) & On-Premise Data Centers (`ON_PREMISE_DC`), driver (`MOCK` / `OPENTOFU`), module path, secret ref, and `JSONB` `provider_config`. |
| **2** | `infra_regions` | Cloud regions or Data Center locations per provider (with `JSONB` `region_config`). |
| **3** | `cluster_node_plans` | Sellable node sizes (`vcpu`, `memory_gb`, `disk_gb`), provider instance mapping (`provider_instance_type`), cost vs monthly/hourly prices, and HA fees. |
| **4** | `provisioned_clusters` | Live provisioned cluster records linked to `cluster_id`, `order_id`, `workspace_id`, `billing_cycle` (`HOURLY`/`MONTHLY`), `last_billed_at`, OpenTofu workspace, and `JSONB` node IPs/IDs. |
| **5** | `provisioning_jobs` | Full audit & console logs for every `CREATE`, `SCALE`, `UPGRADE`, and `DESTROY` run. |

---

## Configuration Checklist

1. **Create PostgreSQL Database (once on existing volume):**
   ```powershell
   docker exec pg-itp-micro-db psql -U itpusr -d postgres -c "CREATE DATABASE db_a8s_provisioner WITH OWNER = itpusr ENCODING = 'UTF8';"
   ```
2. **Add Provider API Tokens to `C:\Users\M\.a8s\secrets.properties`:**
   ```properties
   HCLOUD_TOKEN=your_hetzner_api_token
   DIGITALOCEAN_TOKEN=your_digitalocean_token
   PROXMOX_VE_API_TOKEN=root@pam!a8s=xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx
   ```
3. **Install OpenTofu (only needed for `driverType = OPENTOFU`; `MOCK` needs nothing):**
   ```powershell
   winget install OpenTofu.Tofu
   ```
4. **Service Config:** `config-repo/provisioner-service/provisioner-service.yml` (Port **`20277`**).
5. **REST Endpoints:**
   - `GET/POST /api/v1/provisioner/providers`
   - `GET/POST /api/v1/provisioner/providers/{providerId}/regions`
   - `GET/POST /api/v1/provisioner/plans`
   - `GET/POST /api/v1/provisioner/clusters`
   - `PATCH /api/v1/provisioner/clusters/{clusterId}/scale`
   - `DELETE /api/v1/provisioner/clusters/{clusterId}`
   - `GET /api/v1/provisioner/clusters/{clusterId}/jobs`

---

## How the Data Bridge Works (DB -> OpenTofu -> `cloud-init` -> `a8s-agent`)

### Hop 1: Database Rows -> `cluster.tfvars.json` (in Java)

In `ClusterProvisioningServiceImpl.java`, `buildInputVars()` reads the 3 catalog tables (`infra_providers`, `infra_regions`, `cluster_node_plans`) + the client's order (`clusterName`, `nodeCount`, `agentManifestUrl`), and `OpenTofuInfrastructureProvisionerAdapter.java` writes them to a JSON file **`cluster.tfvars.json`**:

> **Note:** Both Terraform and OpenTofu natively support `.tfvars` and `.tfvars.json` identically. We use `.tfvars.json` because Java can serialize a `Map` directly with Jackson (`ObjectMapper`) with zero escaping issues.

```json
{
  "cluster_id": "45b2f137-81e1-4a14-8de5-da9ecb751222",
  "cluster_name": "shop-prod",
  "region_code": "sin",
  "instance_type": "cpx31",
  "vcpu": 4,
  "memory_gb": 8,
  "disk_gb": 160,
  "node_count": 2,
  "k8s_version": "v1.34.3+k3s1",
  "agent_manifest_url": "https://app.seang.shop/api/v1/clusters/install-agent.yaml?token=a8s_agt_9f2a..."
}
```

### Hop 2: Java -> OpenTofu CLI (`ProcessBuilder`) — Step-by-Step

Here is exactly how Java safely passes your API key and runs OpenTofu without ever saving real secrets in PostgreSQL:

1. **Database only stores the secret's *name* (not the real key):**
   - In `infra_providers`, `credentials_secret_ref` is just a label like `"HCLOUD_TOKEN"` (or `"PROXMOX_VE_API_TOKEN"`).
2. **Real secret lives in `C:\Users\M\.a8s\secrets.properties`:**
   ```properties
   HCLOUD_TOKEN=abc123_real_hetzner_token
   ```
   When Spring Boot starts, `application.yml` (`optional:file:${user.home}/.a8s/secrets.properties`) automatically loads this file into Spring's `Environment`.
3. **Java injects the secret into the `tofu` process (`ProcessBuilder.environment()`):**
   - Java looks up `environment.getProperty("HCLOUD_TOKEN")` -> gets `"abc123_real_hetzner_token"`.
   - Java calls `pb.environment().put("HCLOUD_TOKEN", secretValue)` before launching `tofu`.
   - This is the exact same thing as opening a terminal and running `$env:HCLOUD_TOKEN="abc123..."` right before `tofu apply` — except it only exists in memory for that single command.
4. **Java runs OpenTofu inside the provider's `.tf` folder:**
   ```bash
   cd infra-modules/hetzner-k3s
   tofu apply -auto-approve -var-file=cluster.tfvars.json
   ```
   OpenTofu automatically combines 3 things:
   - **Authentication:** reads `HCLOUD_TOKEN` from the process environment (every provider plugin reads its standard env var automatically: Hetzner -> `HCLOUD_TOKEN`, DigitalOcean -> `DIGITALOCEAN_TOKEN`, Proxmox -> `PROXMOX_VE_API_TOKEN`).
   - **Customer inputs:** reads `cluster.tfvars.json` (`cluster_name`, `node_count`, `region_code`, `agent_manifest_url`).
   - **Blueprint:** executes `main.tf` in `infra-modules/hetzner-k3s/` to call the Cloud/Proxmox API and create the VMs.

### Hop 3: Inside `tofu apply` (`main.tf` -> Cloud / Proxmox API)

OpenTofu does **not** edit `main.tf` on disk — it substitutes the JSON values **in memory** and calls the Cloud/Proxmox REST API for you:

#### 1. OpenTofu reads `main.tf` (placeholders)
```hcl
resource "hcloud_server" "k3s_master" {
  name        = "${var.cluster_name}-node-1"
  server_type = var.instance_type
  location    = var.region_code
  image       = "ubuntu-24.04"
  user_data   = "..." # uses var.k8s_version & var.agent_manifest_url
}
```

#### 2. OpenTofu replaces `var.*` in memory using `cluster.tfvars.json`
- `var.cluster_name` -> `"shop-prod"`
- `var.instance_type` -> `"cpx31"`
- `var.region_code` -> `"sin"`
- `var.k8s_version` -> `"v1.34.3+k3s1"`
- `var.agent_manifest_url` -> `"https://app.seang.shop/api/v1/clusters/install-agent.yaml?token=a8s_agt_9f2a..."`

#### 3. OpenTofu's provider plugin sends the real HTTPS `POST` to Hetzner (or Proxmox)
```http
POST https://api.hetzner.cloud/v1/servers
Authorization: Bearer <HCLOUD_TOKEN from environment>
Content-Type: application/json

{
  "name": "shop-prod-node-1",
  "server_type": "cpx31",
  "location": "sin",
  "image": "ubuntu-24.04",
  "user_data": "#cloud-config\nruncmd:\n  - curl -sfL https://get.k3s.io | INSTALL_K3S_VERSION=\"v1.34.3+k3s1\" sh -s - server\n  - until kubectl get nodes; do sleep 3; done\n  - kubectl apply -f \"https://app.seang.shop/api/v1/clusters/install-agent.yaml?token=a8s_agt_9f2a...\""
}
```

#### 4. Hetzner creates the VM & OpenTofu saves the VM ID into workspace `cluster-45b2f137-...`
Hetzner replies with `{ "id": 5819201, "public_net": { "ipv4": "188.166.x.x" } }`. OpenTofu saves that VM ID in workspace `cluster-45b2f137-...` so when you later run `tofu destroy`, OpenTofu automatically sends `DELETE https://api.hetzner.cloud/v1/servers/5819201`!

### What Happens Next (Zero Manual Steps)
Ubuntu boots -> Linux's built-in `cloud-init` daemon automatically executes `runcmd` -> installs **K3s** -> runs `kubectl apply -f "${var.agent_manifest_url}"` -> **`a8s-agent` starts and connects back to `a8s-cluster` via WSS!**

**Complete chain:** `DB Rows -> cluster.tfvars.json -> tofu apply -> Cloud/Proxmox POST API (user_data) -> cloud-init -> K3s + a8s-agent -> WSS back to a8s-cluster`.
