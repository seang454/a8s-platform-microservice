# Enterprise GCP-VM Edge Architecture (Cloudflare + HA Traefik DaemonSet)

> **Goal:** Run a production-grade, High-Availability Kubernetes ingress & database TCP edge layer on **GCP VMs** with **\$0 GCP Cloud Load Balancer cost** and **no MetalLB/VRRP issues**, supporting Monolithic/Microservice HTTP(S) apps, Single & HA Databases, and private Admin UIs.

---

## 1. Architecture Overview

```mermaid
flowchart TD
    Users["Internet Users (HTTP/HTTPS)"] --> CF_HTTP["Cloudflare Orange Cloud\n(WAF + DDoS + Auto Failover)"]
    DBClients["External DB Clients (TCP + TLS/SNI)"] --> CF_DNS["Cloudflare Grey Cloud (DNS-Only, TTL 60s)\n+ TCP Health-Check Failover"]

    CF_HTTP -->|"Static IP 1 (:80/:443)"| N1
    CF_HTTP -->|"Static IP 2 (:80/:443)"| N2
    CF_DNS -->|"Static IP 1 (:15432/:13306/:17017/:16379/:19042)"| N1
    CF_DNS -->|"Static IP 2 (:15432/:13306/:17017/:16379/:19042)"| N2

    subgraph IngressTier["Dedicated Ingress VMs (label: node-role=ingress)"]
        N1["Ingress VM 1\nTraefik DaemonSet Pod 1\n(hostPort 80/443 + DB TCP ports)"]
        N2["Ingress VM 2\nTraefik DaemonSet Pod 2\n(hostPort 80/443 + DB TCP ports)"]
    end

    CM["cert-manager (Cloudflare DNS-01)\nWildcard TLS Secrets (*.seang.shop)"] -.->|"Shared K8s TLS Secrets"| N1
    CM -.->|"Shared K8s TLS Secrets"| N2

    N1 --> Apps["Worker VMs (3+ VMs, Private Only)\nMonolithic / Microservices (Ingress)\nSingle & HA Databases (IngressRouteTCP)"]
    N2 --> Apps
```

---

## 2. Why This Architecture Works Best on GCP VMs

1. **No MetalLB / Keepalived ARP Issues:** GCP VPC blocks L2 ARP/VRRP virtual IPs natively. Using 2 Static External IPs on 2 Ingress VMs with Cloudflare in front avoids virtual IPs altogether.
2. **\$0 GCP Load Balancer Cost:** No GCP External Network/Application Load Balancer is required.
3. **True High Availability (No Single Point of Failure):** If Ingress VM 1 crashes or reboots for maintenance, Ingress VM 2 keeps serving traffic seamlessly.
4. **Unified HTTP + Database TCP Edge:** A single Traefik `DaemonSet` with both `--providers.kubernetesingress=true` and `--providers.kubernetescrd=true` handles:
   - **Monolithic & Microservices** → standard Kubernetes `Ingress` (`ingressClassName: traefik`) on `:80 / :443`
   - **Single DB & HA DB Clusters** → Traefik `IngressRouteTCP` (TLS SNI routing) on dedicated TCP ports (`15432`, `13306`, `17017`, `16379`, `19042`, `11521`, `11433`)
   - Replaces single-pod `external-haproxy` with HA Traefik across both ingress VMs.
5. **Clean Resource Isolation:** Pinning Traefik to `node-role=ingress` VMs keeps stateful worker VMs dedicated to databases, Kafka, Longhorn, and backend microservices.

---

## 3. Solving the 6 Key Production Gotchas

| Problem | Enterprise Fix |
| :--- | :--- |
| **1. `hostPort` RollingUpdate deadlock** | Run Traefik as a **`DaemonSet`** (not `Deployment`) with `rollingUpdate.maxUnavailable: 1` pinned to `node-role=ingress`. Upgrades roll 1 VM at a time with zero `Pending` deadlocks and scale automatically if you add a 3rd ingress VM. |
| **2. Cloudflare Orange Cloud does not proxy DB TCP** | Split DNS cleanly:<br>• **Apps (`*.apps.seang.shop`):** Cloudflare **Orange Cloud (Proxied)** → WAF, DDoS protection, automatic HTTP failover.<br>• **Databases (`*.db.seang.shop`):** Cloudflare **Grey Cloud (DNS-Only, TTL 60s)** with A records for both Ingress VM Static IPs + Traefik `IngressRouteTCP` (mandatory TLS/SNI). Use multi-host connection strings (`edge1,edge2`) for sub-second app failover, plus an automated TCP health-check DNS updater (or Cloudflare Load Balancing Pool) to remove a dead VM's IP within ~30s for GUI tools like DBeaver. |
| **3. Unified HTTP + TCP** | Enable both `--providers.kubernetesingress=true` and `--providers.kubernetescrd=true` in one Traefik `DaemonSet`. |
| **4. TLS across 2+ Ingress VMs** | Use **`cert-manager` + Cloudflare DNS-01** to issue wildcard certs (`*.seang.shop`, `*.db.seang.shop`) stored in Kubernetes Secrets — all Traefik pods share the exact same certificate with zero HTTP-01 challenge conflicts. |
| **5. Unlabeled / 1-node imported clusters** | In `a8s-cluster` Stage 1 bootstrap: detect whether any node has `node-role=ingress`. If yes, pin the Traefik `DaemonSet` to `node-role=ingress`; if no, schedule on all ready nodes so 1-node test clusters never hang `Pending`. |
| **6. Admin UIs (Argo CD, Longhorn, Grafana)** | Keep off public ports — access via **`a8s-agent` local port-forward proxy** or **Cloudflare Tunnel (`cloudflared`)**. |

---

## 4. Cloudflare Mode & GCP Firewall Matrix

| Traffic Type | Cloudflare Mode | GCP Firewall Rule (on Ingress VMs) | Notes |
| :--- | :--- | :--- | :--- |
| **Web Apps (`*.apps.seang.shop`)** | **Orange Cloud (Proxied)** | Allow TCP **`80, 443`** from **Cloudflare IP ranges only** (`https://www.cloudflare.com/ips-v4`) | Blocks attackers from hitting your VM Static IPs directly and bypassing Cloudflare WAF/DDoS. |
| **Admin UIs (Argo CD, Longhorn, Grafana)** | **Cloudflare Tunnel (`cloudflared`)** or **`a8s-agent` port-forward** | **Zero inbound ports open** | `cloudflared` / `a8s-agent` dial outbound from inside the cluster. |
| **External Databases (`*.db.seang.shop`)** | **Grey Cloud (DNS-Only, TTL 60s)** | Allow TCP **`15432, 13306, 17017, 16379, 19042`** from allowed client CIDRs (or `0.0.0.0/0` with mandatory TLS) | Cloudflare Free/Pro cannot proxy raw DB TCP; Traefik routes by TLS SNI (`HostSNI`). |

---

## 5. Recommended 5-VM GCP Layout

| VMs | K8s Node Label | Public IP | Workloads |
| :--- | :--- | :--- | :--- |
| **VM 1 & VM 2** | `node-role=ingress` | Static External IP 1 & IP 2 | Traefik `DaemonSet` (`80/443` + DB TCP ports), lightweight stateless pods |
| **VM 3, VM 4, VM 5** | `node-role=workload` | **None (Private VPC only)** | CloudNativePG, MySQL, MongoDB, Redis, Cassandra, Longhorn, Kafka, Microservices |

### Label Ingress Nodes
```bash
kubectl label node <vm1-name> node-role=ingress
kubectl label node <vm2-name> node-role=ingress
```

---

## 6. Reference Traefik Entrypoints (Unified HTTP + DB TCP)

| Entrypoint | Port (`hostPort`) | Protocol | Used By |
| :--- | :--- | :--- | :--- |
| `web` | `80` | HTTP | Redirect to HTTPS / standard `Ingress` |
| `websecure` | `443` | HTTPS | Monolithic & Microservice `Ingress` / `IngressRoute` |
| `pgsql` | `15432` | TCP (TLS SNI) | PostgreSQL (`IngressRouteTCP`) |
| `mysql` | `13306` | TCP (TLS SNI) | MySQL (`IngressRouteTCP`) |
| `mongodb` | `17017` | TCP (TLS SNI) | MongoDB (`IngressRouteTCP`) |
| `redis` | `16379` | TCP (TLS SNI) | Redis (`IngressRouteTCP`) |
| `cassandra` | `19042` | TCP (TLS SNI) | Cassandra (`IngressRouteTCP`) |
| `oracle` | `11521` | TCP (TLS SNI) | Oracle (`IngressRouteTCP`) |
| `mssql` | `11433` | TCP (TLS SNI) | SQL Server (`IngressRouteTCP`) |

---

## 7. Next Implementation Steps in A8S
1. Update `a8s-cluster` (`Fabric8ClusterBootstrapAdapter.ensureTraefikIngressController`) to deploy Traefik as a `DaemonSet` with CRDs (`IngressRoute`, `IngressRouteTCP`), `--providers.kubernetescrd=true`, DB TCP entrypoints, and automatic `node-role=ingress` detection.
2. Update `blueprints/workloads/monolithic/helm/app-template/values.yaml` and `blueprints/workloads/microservice/helm/app-template/values.yaml` to default `ingress.className: "traefik"`.
3. Install `cert-manager` with a Cloudflare DNS-01 `ClusterIssuer` for wildcard TLS certificates.
