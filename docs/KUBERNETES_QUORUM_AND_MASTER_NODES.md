# Kubernetes Quorum & Master Node Architecture (K3s & K8s)

> A simple guide to how **etcd Raft Quorum**, **odd vs. even Master counts**, and **A8S Smart Odd-etcd Protection** work across both **K3s** (`k3s_setup`) and **K8s** (**Kubespray**) in **Single-Cloud** and **Hybrid Multi-Cloud / On-Premise** clusters.

---

## 1. What Is Quorum? (Simple Explanation)

Think of **Quorum** like a **majority vote in a committee**: before any decision is approved, **more than half** of the voting members must agree.

Inside a Kubernetes cluster:
- **Master (Control-Plane) nodes** run **`etcd`** — the cluster's brain/database (stores Pods, Deployments, Secrets, ConfigMaps, and IPs).
- **Worker nodes** run your applications. **Workers do NOT vote** and can be any count (`0, 1, 2, 4, 10...`).
- **Quorum** is the **minimum number of `etcd` voting Masters** that must stay alive and connected to elect a leader and save cluster changes (`kubectl apply`, scaling, Argo CD syncs, self-healing).

> If a cluster loses quorum, **existing apps on Worker nodes keep serving traffic**, while control-plane writes pause safely until enough voting Masters reconnect — preventing conflicting cluster states (**split-brain**).

---

## 2. How to Calculate Quorum (4 Simple Steps)

Given **$N$** voting `etcd` Master nodes:

1. Take the number of voting Masters ($N$). *(Ignore Worker nodes.)*
2. **Divide by 2** and **round down** (drop `.5`).
3. **Add 1** → **Minimum Quorum** required to commit writes.
4. **Subtract** ($N - \text{Quorum}$) → **Fault Tolerance** (max voting Masters that can fail safely).

$$\text{Minimum Quorum} = \lfloor N / 2 \rfloor + 1, \qquad \text{Fault Tolerance} = N - \text{Quorum}$$

### Quorum & A8S Node Layout Reference Table (`1–7` Masters)

| Selected Masters ($N$) | A8S Auto-`etcd` Layout | Minimum Quorum | Max `etcd` Voters Lost | Split-Brain Safe? | Provision Allowed? | Recommended Use |
| :-: | :--- | :-: | :-: | :-: | :-: | :--- |
| **1** | `1 etcd` | `1 / 1` | **0** | N/A (Single) | ✅ Yes | Dev / Sandbox (lowest cost) |
| **2** | `1 etcd + 1 API` (`master02` stateless) | `1 / 1` | **0** | ✅ Yes (no `1 vs 1` tie) | ✅ Yes | Extra API capacity (use `3` for HA) |
| **3** | `3 etcd` | `2 / 3` | **1** | ✅ Yes | ✅ Yes | **Production HA / Enterprise (Recommended)** |
| **4** | `3 etcd + 1 API` (`master04` stateless) | `2 / 3` | **1** | ✅ Yes (no `2 vs 2` tie) | ✅ Yes | High API load (use `5` for 2-node HA) |
| **5** | `5 etcd` | `3 / 5` | **2** | ✅ Yes | ✅ Yes | **Ultra-HA / Multi-Region / Multi-Cloud** |
| **6** | `5 etcd + 1 API` (`master06` stateless) | `3 / 5` | **2** | ✅ Yes (no `3 vs 3` tie) | ✅ Yes | Ultra-HA + extra API capacity |
| **7** | `7 etcd` | `4 / 7` | **3** | ✅ Yes | ✅ Yes | Maximum `etcd` resilience |

---

## 3. Why Odd Numbers (`1, 3, 5, 7`) Are Recommended for `etcd`

1. **Breaks `50/50` network ties:** With 4 `etcd` voters, a network split can divide them **2 vs 2** (a tie — neither side reaches quorum `3`, so writes freeze). With 3 voters, any split is **2 vs 1**, so the majority side always keeps running.
2. **No wasted fault tolerance:** Adding a 2nd, 4th, or 6th `etcd` voter never increases how many failures `etcd` can survive (`1` and `2` both tolerate `0`; `3` and `4` both tolerate `1`; `5` and `6` both tolerate `2`).
3. **Faster writes & lower failure risk:** Fewer voting nodes means fewer network ACKs per write (`2` ACKs for 3 voters vs `3` ACKs for 4 voters).

---

## 4. How A8S Handles Even Master Counts (`2, 4, 6`) — Zero Extra VMs, Zero Wasted Resources

A8S **never blocks** a user from creating a cluster with an even Master count — and **never creates extra VMs or adds hidden costs**.

Instead, A8S automatically applies the industry-standard **Odd `etcd` + Stateless Control-Plane** pattern across the exact VMs the user paid for:

```mermaid
flowchart LR
    subgraph CLIENTS["Traffic & Management"]
        U["kubectl / CI-CD / Argo CD / a8s-agent"]
        W1["worker01 (HAProxy 127.0.0.1:6443)"]
        W2["worker02 (HAProxy 127.0.0.1:6443)"]
    end

    subgraph CP["4 Paid Master VMs (0 Extra VMs Created)"]
        direction TB
        subgraph ETCD["Odd etcd Raft Quorum (3 Voters -> 2/3 Quorum, Survives 1 Loss)"]
            M1["master01: API + Scheduler + Controller + etcd #1"]
            M2["master02: API + Scheduler + Controller + etcd #2"]
            M3["master03: API + Scheduler + Controller + etcd #3"]
        end
        M4["master04: Stateless Control-Plane (API + Scheduler + Controller, No etcd Vote)"]
    end

    U --> M1 & M2 & M3 & M4
    W1 --> M1 & M2 & M3 & M4
    W2 --> M1 & M2 & M3 & M4
    M4 -. "Reads / Writes State" .-> ETCD
```

### What Does the Extra Stateless Master (`master04`) Actually Do?

| Capability | `master01..03` (`etcd` + Control-Plane) | `master04` (Stateless Control-Plane) |
| :--- | :---: | :---: |
| **Serve Kubernetes API (`6443`)** (`kubectl`, Argo CD, `a8s-agent`, Workers) | ✅ Yes | ✅ **Yes** (adds API throughput) |
| **Worker Local HAProxy Target** (`127.0.0.1:6443` zero-SPOF LB) | ✅ Yes | ✅ **Yes** (absorbs failover traffic) |
| **Hot-Standby `kube-scheduler`** (Pod placement) | ✅ Yes | ✅ **Yes** (auto-failover leader) |
| **Hot-Standby `kube-controller-manager`** (self-healing / scaling) | ✅ Yes | ✅ **Yes** (auto-failover leader) |
| **Run Pods / Add-ons** (`kubelet` + `containerd`) | ✅ Yes | ✅ **Yes** (more free CPU/disk without etcd I/O) |
| **Vote in `etcd` Raft Quorum** | ✅ Yes (`3` voters → `2/3`) | ❌ **No** (prevents `2 vs 2` split-brain tie) |

- **Simple Analogy (Bank):** `master01..03` are **3 Vault Managers** (hold safe keys + serve customers, so votes never tie). `master04` is an **extra Front-Desk Teller** (speeds up customer requests using the same 3-manager vault, with zero tie risk).
- **100% Resource Utilization:** The user does **not** lose any paid vCPU, RAM, or disk — `master04` actively serves traffic 24/7, and if `master04` crashes, `etcd` stays `3 / 3` healthy with zero quorum impact. *(For pure application capacity instead of extra API capacity, users can also pick `3 Masters + 3 Workers`.)*

---

## 5. Identical Support for BOTH `K3s` and `K8s` (Kubespray)

This pattern is an official Kubernetes best practice (used by **Kubespray**, **Rancher K3s/RKE2**, **AWS EKS**, **GCP GKE**, and **Azure AKS**) and works identically in A8S for both engines across **Single-Cloud** and **Hybrid WireGuard** clusters:

| Master VM (4-Master Example) | **`K3s` (`k3s_setup`)** | **`K8s` (Kubespray `v2.26.0`)** |
| :--- | :--- | :--- |
| **`master01`** | `k3s server --cluster-init` (`etcd` voter #1 + Control-Plane) | In `[kube_control_plane]` **and** `[etcd]` |
| **`master02`** | `k3s server --server https://master01:6443` (`etcd` voter #2) | In `[kube_control_plane]` **and** `[etcd]` |
| **`master03`** | `k3s server --server https://master01:6443` (`etcd` voter #3) | In `[kube_control_plane]` **and** `[etcd]` |
| **`master04`** | `k3s server --server https://master01:6443 --disable-etcd` | In `[kube_control_plane]` **only** (omitted from `[etcd]`) |

Because Kubespray's `[etcd]` group stays strictly odd (`1, 3, 5, 7`), Kubespray's built-in `preinstall` safety check passes automatically without disabling safety assertions.

---

## 6. Codebase Implementation Reference

- **IaC Inventory & Smart Odd-`etcd` Guard:** `core-services/a8s-provisioner-service/infra-kubespray/k8s_infrastructure/scripts/provision-cluster.sh`
- **K3s Sequential Voting Join + `--disable-etcd`:** `core-services/a8s-provisioner-service/infra-kubespray/k3s_setup/roles/k3s_master/tasks/main.yml`
- **Worker Zero-SPOF HAProxy (`127.0.0.1:6443` across all Masters):** `core-services/a8s-provisioner-service/infra-kubespray/k3s_setup/roles/k3s_worker/tasks/main.yml`
- **Backend Live `QuorumInfo` & Tests:**
  - `core-services/a8s-provisioner-service/provisioner-domain/provisioner-domain-core/src/main/java/co/istad/provisioner/domain/model/PlacementPlanPreview.java`
  - `core-services/a8s-provisioner-service/provisioner-domain/provisioner-application-service/src/main/java/co/istad/provisioner/service/PlacementPlannerService.java`
  - `core-services/a8s-provisioner-service/provisioner-domain/provisioner-application-service/src/test/java/co/istad/provisioner/service/PlacementPlannerServiceTest.java`
- **Real-Time Quorum UI Cards (`1–7` Masters, Non-Blocking):**
  - `a8s-admin`: `src/components/admin-provisioner/ClusterPlacementWizardModal.tsx`
  - `a8s-frontend`: `src/components/clusters/BuyClusterModal.tsx`
