# OpenTofu `providers/` vs `modules/` & Provisioning Call Flow

## 1. `providers/` vs `modules/` in `k8s_infrastructure`

### `providers/` = The Entry Point (`main()` / Controller)
Folders: `aws`, `baremetal`, `digitalocean`, `gcp`, `proxmox`
* **What it does:** This is the directory where `provision-cluster.sh` runs `tofu init` and `tofu apply`.
* **Responsibilities:**
  * Configures the **cloud provider plugin & credentials** (e.g. `provider "google"`, `provider "aws"`).
  * Configures the **`tfstate` backend** (local, GCS, or PostgreSQL).
  * Receives variables from `cluster-spec.json`, **calls a module** from `modules/`, and outputs the final `nodes` list (IPs, roles, SSH users) for Ansible.

### `modules/` = Reusable Building Blocks (Functions / Classes)
Folders: `aws-kubespray-workers`, `digitalocean-kubespray-cluster`, `gcp-disk-resizer`, `gcp-kubespray-cluster`
* **What it does:** Holds the reusable `.tf` resource templates (creating VMs, firewalls, Cloud NAT, static IPs, and disks) **without** hardcoding provider credentials or state backends.
* **Responsibilities:**
  * Takes inputs (node names, machine types, `public_ip_nodes`, SSH key) and creates the actual cloud resources.
  * Keeps your code DRY—multiple stacks or environments can call the same module (e.g. `providers/gcp/main.tf` calls `../../modules/gcp-kubespray-cluster`).

---

## 2. How They Call Each Other (End-to-End Flow)

```mermaid
flowchart TB
    Java["1. KubesprayPipelineProvisionerAdapter.java (Writes cluster-spec.json)"]
    Script["2. provision-cluster.sh (Loops placements, enters providers/<provider>/)"]
    Prov["3. providers/gcp/main.tf (Configures provider + tfstate, calls module)"]
    Mod["4. modules/gcp-kubespray-cluster/main.tf (Creates VMs, IPs, NAT, Firewalls)"]
    Out["5. tofu output -json nodes -> merged_nodes.json + Ansible hosts.yaml"]
    Ans["6. Ansible (CIS Hardening -> WireGuard -> K3s / Kubespray -> a8s-agent)"]

    Java -->|"Runs Docker / WSL / K8s Job"| Script
    Script -->|"cd providers/gcp && tofu apply"| Prov
    Prov -->|"source = '../../modules/gcp-kubespray-cluster'"| Mod
    Mod -->|"Returns node IPs & roles"| Prov
    Prov -->|"Outputs JSON"| Out
    Out -->|"SSH / ProxyJump"| Ans
```

### Step-by-Step Breakdown
1. **`KubesprayPipelineProvisionerAdapter.java`** writes `cluster-spec.json` and launches `a8s-kubespray-runner` running `provision-cluster.sh`.
2. **`provision-cluster.sh`** reads `providerCode` from `cluster-spec.json`, enters `k8s_infrastructure/providers/<provider>/`, and runs `tofu init` + `tofu apply`.
3. **`providers/<provider>/main.tf`** authenticates the cloud plugin (`google`, `aws`, etc.) and calls `../../modules/<module-name>` via a `module` block.
4. **`modules/<module-name>/main.tf`** creates the actual VMs, disks, firewalls, and NAT, and returns `nodes` back to `providers/<provider>/outputs.tf`.
5. **`provision-cluster.sh`** captures `tofu output -json nodes`, generates `merged_nodes.json` + Ansible `hosts.yaml`, and runs **Ansible** (`k3s_setup` or `ansible_kubespray_k8s`) + `a8s-agent` installation.

---

## 3. Sample Code & Explanation (GCP Example)

### 1. `providers/gcp/main.tf` — Entry Point (Auth + Calls Module)
```hcl
# Authenticates using GOOGLE_APPLICATION_CREDENTIALS & GOOGLE_PROJECT
provider "google" {
  project = try(var.provider_config.project_id, null)
  region  = replace(var.region_code, "/-[a-z]$/", "")
}

# Calls the reusable module and passes inputs from cluster-spec.json
module "gcp_cluster" {
  source = "../../modules/gcp-kubespray-cluster"

  cluster_name        = local.safe_cluster
  control_plane_count = var.control_plane_count
  worker_count        = var.worker_count
  public_ip_nodes     = var.public_ip_nodes
  ssh_user            = var.ssh_user
  ssh_public_key      = var.ssh_public_key
}
```
* **What it does:** Connects to Google Cloud and passes your cluster's settings into `modules/gcp-kubespray-cluster`.

### 2. `modules/gcp-kubespray-cluster/main.tf` — Reusable Module (Creates Real Resources)
```hcl
# 1. Public IP only for nodes listed in public_ip_nodes (default: master01)
resource "google_compute_address" "this" {
  for_each = {
    for name, node in local.active_nodes_by_name : name => node
    if length(var.public_ip_nodes) == 0 || contains(var.public_ip_nodes, name)
  }
  name   = "${each.value.instance_name}-ip"
  region = each.value.region
}

# 2. Cloud NAT so private-IP nodes (e.g. worker01) can pull images outbound
resource "google_compute_router_nat" "nat" {
  for_each = toset(local.private_only_regions)
  name     = "${var.instance_name_prefix}-nat-${each.value}"
  router   = google_compute_router.nat[each.value].name
  region   = each.value
  nat_ip_allocate_option             = "AUTO_ONLY"
  source_subnetwork_ip_ranges_to_nat = "ALL_SUBNETWORKS_ALL_IP_RANGES"
}

# 3. Creates each Master & Worker VM
resource "google_compute_instance" "this" {
  for_each = local.active_nodes_by_name
  # ...
}
```
* **What it does:** Creates the actual GCP static IPs, Cloud NAT, firewalls, and Compute Engine VMs.

### 3. `providers/gcp/outputs.tf` — Returns `nodes` JSON to `provision-cluster.sh`
```hcl
output "nodes" {
  value = concat(
    [
      for idx, node in module.gcp_cluster.control_plane_nodes : {
        name       = format("master%02d", var.control_plane_index_offset + idx + 1)
        role       = "control_plane"
        public_ip  = node.public_ip
        private_ip = node.private_ip
        ssh_user   = var.ssh_user
      }
    ],
    # ... worker_nodes ...
  )
}
```
* **What it does:** Collects the created VMs' IPs from `module.gcp_cluster` so `provision-cluster.sh` can run `tofu output -json nodes` and hand them to Ansible.

---

## 4. How Variables Are Passed Into a Module

It works just like **passing arguments to a function or class constructor**:

```text
cluster-spec.json (from Java)
  │  (via tofu apply -var-file=...)
  ▼
providers/gcp/variables.tf      ──► receives values as var.control_plane_count, var.public_ip_nodes, etc.
  │
  ▼
providers/gcp/main.tf           ──► calls module "gcp_cluster" { ... } and passes arguments:
  │                                  left side  = module's parameter name
  │                                  right side = value from providers/gcp
  ▼
modules/gcp-kubespray-cluster/variables.tf  ──► declares variable "cluster_name", variable "worker_count", etc.
  │
  ▼
modules/gcp-kubespray-cluster/main.tf       ──► uses them as var.cluster_name, var.public_ip_nodes, etc.
```

* **Left side** (e.g. `cluster_name =`) must match a `variable "..."` declared inside **`modules/gcp-kubespray-cluster/variables.tf`**.
* **Right side** (e.g. `= local.safe_cluster` or `= var.worker_count`) is the value from **`providers/gcp`** (`var.*` comes from `provision-cluster.sh` / `cluster-spec.json`, and `local.*` is computed in `providers/gcp/main.tf`).
