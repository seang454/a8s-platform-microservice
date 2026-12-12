# Cloud & Infrastructure Comparison: Proxmox VE, Apache CloudStack, OpenStack, GCP/AWS & OpenTofu/Terraform

> [!IMPORTANT]
> **Who Installs What? (Public Cloud vs. Your Own Servers)**
> * **Public Cloud Providers (GCP, AWS, DigitalOcean, Azure):** **You install NONE of Proxmox / CloudStack / OpenStack.** The cloud provider already runs their own hypervisors and cloud control planes in their data centers—OpenTofu / A8S simply calls their API using your credentials.
> * **Your Own Physical / Bare-Metal Servers (or Local Data Center):** **You (or the local DC provider) install ONLY ONE of them**—never all three—depending on your scale and goals (**Proxmox VE** for your own servers/A8S pool, **Apache CloudStack** for a multi-tenant VPS business, or **OpenStack** for enterprise/telco scale).

> [!NOTE]
> **What does "Multi-Tenant" mean?**
> **Multi-tenant** means **one shared platform or set of physical servers safely serving many different customers ("tenants") at the same time**, where each customer is isolated from every other customer (like apartments in one building—shared structure, private locked doors):
> * **Separate Accounts & Permissions:** Customer A cannot see, access, or delete Customer B's VMs, clusters, or apps.
> * **Isolated Networks & Storage:** Each tenant gets their own private network/namespace, firewall rules, and disk space.
> * **Separate Quotas & Billing:** Each tenant has their own CPU/RAM/disk limits and monthly usage tracking.
> * *(Example in A8S: Multiple users deploying apps onto your **Shared Cluster Management** pool are **multi-tenant**, whereas a user buying a dedicated `SELL` cluster gets **single-tenant** isolation.)*

## 1. Side-by-Side Comparison: Proxmox VE vs. Apache CloudStack vs. OpenStack

| Feature | **Proxmox VE** | **Apache CloudStack** | **OpenStack** |
| :--- | :--- | :--- | :--- |
| **Type** | Hypervisor + Cluster Manager (KVM & LXC) | All-in-One IaaS Cloud Platform | Modular Enterprise IaaS Cloud OS |
| **Setup & Ops Difficulty** | **Easy** (15–30 min install, single UI) | **Medium** (management server + agents) | **Hard** (many separate services: Nova, Neutron, Keystone, Cinder, etc.) |
| **Multi-Tenant Self-Service** | Basic (users/pools, not a public cloud portal) | **Strong** (accounts, domains, quotas, billing-ready) | **Very Strong** (full multi-tenant projects/VPCs/quotas) |
| **Networking** | Linux Bridges / SDN / VLANs | Built-in **Virtual Router** (NAT, port forwarding, LB, VPC) | **Neutron SDN** (very flexible, complex) |
| **Storage** | ZFS, Ceph, LVM, NFS | Ceph, NFS, iSCSI, Local | **Cinder** (Ceph, iSCSI, SAN, etc.) + Swift |
| **Scale** | Small to medium clusters (1–100 nodes) | Medium to large clouds (10s–1,000s of hosts) | Very large / telco clouds (100s–10,000s of hosts) |
| **OpenTofu / Terraform** | Supported (`bpg/proxmox` — already in A8S) | Supported (`cloudstack/cloudstack`) | Supported (`terraform-provider-openstack`) |

### Which One Should You Pick?
* **Choose Proxmox VE** if you own your own physical servers in a rack/office/DC and want fast, simple VM provisioning with **A8S** (`a8s-provisioner-service` already has Proxmox support).
* **Choose Apache CloudStack** if you want to run a local VPS / public cloud business with built-in Virtual Routers, VPCs, and customer isolation without OpenStack's complexity.
* **Choose OpenStack** only if you have a dedicated cloud infrastructure team and need enterprise/telco-scale customizable SDN and multi-region IaaS.

---

## 2. How They Relate to OpenTofu / Terraform

They are **different layers that work together**, not competitors:

* **Proxmox VE / CloudStack / OpenStack / GCP / AWS** = **The Cloud / Hypervisor (the "Factory")**
  * Runs on physical servers, manages CPU/RAM/disks/networks, and actually **creates and hosts** the VMs.
* **OpenTofu / Terraform** = **The Infrastructure-as-Code Controller (the "Remote Control")**
  * Does **not** run VMs or own hardware. Instead, it calls the APIs of **GCP, AWS, Proxmox, CloudStack, or OpenStack** to create, scale, and destroy VMs consistently and track them in state (`tfstate`).

```mermaid
flowchart LR
    A8S["1. A8S Provisioner (Spring Boot)"] -->|"Generates cluster-spec.json"| Tofu["2. OpenTofu (IaC Controller)"]
    Tofu -->|"GCP Provider API"| GCP["3a. Google Cloud"]
    Tofu -->|"AWS Provider API"| AWS["3b. AWS"]
    Tofu -->|"Proxmox Provider API"| PVE["3c. Proxmox VE / CloudStack / OpenStack"]
    GCP & AWS & PVE -->|"VMs Ready (SSH)"| Ansible["4. Ansible / K3s / Kubespray"]
    Ansible -->|"Installs Kubernetes + a8s-agent"| K8s["5. Live K8s Cluster"]
```

**In short:**
* **Proxmox / CloudStack / OpenStack / AWS / GCP** = *Where* the VMs live and run.
* **OpenTofu / Terraform** = *The single unified tool* A8S uses to talk to all of them using one workflow (`tofu apply` / `tofu destroy`).

---

## 3. Detailed Capabilities, When to Use & When to Avoid

### 1. Proxmox VE *(On-Premise Hypervisor)*
* **Capabilities:**
  * Runs **KVM VMs** (full Linux/Windows OS) and **LXC containers** (lightweight OS containers).
  * Multi-node clustering with **HA failover** and **live migration** across physical hosts.
  * Built-in storage (**ZFS, Ceph, NFS, LVM**), VM snapshots, and **Proxmox Backup Server** integration.
  * Linux bridges, **VLANs**, and **SDN** (VXLAN/EVPN).
* **When to Use (and Why):**
  * You own **1–50 physical servers** (office, lab, or local data center) and want to spin up VMs quickly with **A8S** (`bpg/proxmox` OpenTofu provider).
  * **Why:** Fastest to install (15–30 min), low RAM/CPU overhead, and no complex cloud control plane to maintain.
* **When to Avoid (and Why):**
  * You want to sell **public multi-tenant VPS/VPC self-service** directly to thousands of untrusted external customers.
  * **Why:** Proxmox has no built-in per-customer Virtual Router, billing/quota portal, or AWS-style VPC isolation out of the box.

> **Note (Key Terms & Abbreviations):**
> * **KVM** (*Kernel-based Virtual Machine*) — Linux virtualization that runs full isolated VMs.
> * **LXC** (*Linux Containers*) — Lightweight OS-level containers sharing the host Linux kernel.
> * **HA** (*High Availability*) — Automatic failover that restarts VMs on another host if one server dies.
> * **ZFS / Ceph / NFS / LVM** — Storage systems: **ZFS** (resilient local file/volume system), **Ceph** (distributed cluster storage), **NFS** (*Network File System*), **LVM** (*Logical Volume Manager*).
> * **VLAN** (*Virtual Local Area Network*) — Isolates network traffic on the same physical switch.
> * **SDN** (*Software-Defined Networking*) / **VXLAN** / **EVPN** — Virtual overlay networks managed in software across multiple servers.

### 2. Apache CloudStack *(Lightweight Multi-Tenant Cloud)*
* **Capabilities:**
  * Full **self-service IaaS** with domains, accounts, projects, and per-tenant CPU/RAM/IP/disk quotas.
  * Automatic **Virtual Router (VR)** per isolated network: **DHCP, DNS, Source NAT, Firewall, Port Forwarding (`2222–2224`), and Load Balancing**.
  * **CloudStack Kubernetes Service (CKS)**, VM templates, snapshots, and block volumes.
* **When to Use (and Why):**
  * You are a **local ISP, hosting company, or university** building a public/private VPS & cloud platform on your own hardware.
  * **Why:** Gives you AWS-like multi-tenant VPCs, Virtual Routers, and billing hooks with much simpler setup and maintenance than OpenStack.
* **When to Avoid (and Why):**
  * You only have **1–3 servers** for internal/A8S use, **or** you have zero physical hardware.
  * **Why:** Running a CloudStack Management Server + System VMs (SSVM, CPVM, Virtual Routers) adds operational overhead that Proxmox avoids at small scale.

> **Note (Key Terms & Abbreviations):**
> * **IaaS** (*Infrastructure as a Service*) — Renting virtual compute, network, and storage via API/dashboard.
> * **VPS** (*Virtual Private Server*) / **VPC** (*Virtual Private Cloud*) — Isolated virtual server / isolated private cloud network.
> * **VR** (*Virtual Router*) — A CloudStack router VM that manages **DHCP** (auto IP assignment), **DNS** (domain resolution), **Source NAT / SNAT** (outbound internet for private VMs), and **DNAT / Port Forwarding** (mapping public ports like `2222–2224` to internal port `22`).
> * **CKS** (*CloudStack Kubernetes Service*) — CloudStack's built-in managed Kubernetes feature.
> * **ISO** — Bootable OS disc image file; **SSVM** (*Secondary Storage VM*) & **CPVM** (*Console Proxy VM*) — CloudStack's internal helper VMs for templates and web console access.

### 3. OpenStack *(Enterprise Modular Cloud)*
* **Capabilities:**
  * Full **hyperscale-style IaaS**: **Nova** (VMs), **Neutron** (programmable SDN/VPCs/floating IPs), **Cinder** (block storage), **Swift** (S3 object storage), **Glance** (images), **Keystone** (IAM), **Magnum** (K8s).
  * Supports massive multi-region, multi-rack deployments with fine-grained hardware/network customization.
* **When to Use (and Why):**
  * You are a **telecom, bank, or large enterprise** with a dedicated **platform/cloud engineering team** managing 50–1,000+ physical servers.
  * **Why:** Unmatched flexibility for custom SDN, compliance, and multi-tenant isolation at large scale.
* **When to Avoid (and Why):**
  * Small teams, startups, or university/SME projects without dedicated OpenStack admins.
  * **Why:** Upgrades and debugging across dozens of interconnected services (RabbitMQ, MariaDB, Nova, Neutron, Keystone, etc.) are notoriously complex and time-consuming.

> **Note (Key Terms & Abbreviations):**
> * **Nova / Neutron / Cinder / Swift / Glance / Keystone / Horizon / Magnum** — OpenStack's separate microservices for Compute, Networking, Block Storage, Object Storage, Images, Identity, Dashboard, and Kubernetes.
> * **EBS** (*Elastic Block Store*) — Virtual hard disk attached to a VM; **S3** (*Simple Storage Service*) — HTTP object/file storage (buckets).
> * **IAM** (*Identity and Access Management*) — Users, roles, tokens, and permissions.
> * **SME** (*Small and Medium Enterprise*) — Smaller companies without a dedicated infrastructure team.

### 4. GCP / AWS *(Public Clouds)*
* **Capabilities:**
  * Instant global **VMs** (Compute Engine / EC2), **VPCs & Cloud NAT**, **Cloud Load Balancers**, **Object Storage (GCS / S3)**, **Managed Databases**, and **Managed K8s (GKE / EKS)**.
  * Pay-as-you-go hourly/monthly billing with **99.99% SLA** and global regions.
* **When to Use (and Why):**
  * You want **zero hardware management**, fast global scaling, and instant provisioning for customer clusters in **A8S** (`gcp` / `aws` OpenTofu modules).
  * **Why:** Customers can provision a cluster in any region in minutes without you buying physical servers upfront.
* **When to Avoid (and Why):**
  * High-bandwidth / always-on workloads where **egress bandwidth or static IP/NAT costs** exceed your budget, or **data residency / local Cambodia latency** requires servers inside Cambodia (e.g., for NBC Bakong API).
  * **Why:** Cloud egress, NAT gateways, and idle VMs are expensive long-term compared to owned hardware in a local DC.

> **Note (Key Terms & Abbreviations):**
> * **GCP** (*Google Cloud Platform*) / **AWS** (*Amazon Web Services*) — Global public cloud providers.
> * **EC2** (*Elastic Compute Cloud*) — AWS's virtual machine service; **GCS** (*Google Cloud Storage*) — GCP's object storage.
> * **GKE / EKS** — Managed Kubernetes services on GCP (*Google Kubernetes Engine*) and AWS (*Elastic Kubernetes Service*).
> * **NAT** (*Network Address Translation*) — Lets private-IP VMs reach the internet outbound without a public IP.
> * **Egress** — Outbound network traffic leaving a cloud data center (usually billed per GB).
> * **SLA** (*Service Level Agreement*) — Uptime guarantee (e.g., 99.99%).

### 5. OpenTofu / Terraform *(IaC Controller — "Remote Control")*
* **Capabilities:**
  * Declarative `.tf` blueprints for **GCP, AWS, Proxmox, CloudStack, OpenStack, Cloudflare, etc.**
  * **`tofu plan`:** Previews every change before applying.
  * **`tofu apply` / `destroy`:** Creates, scales, and cleanly deletes VMs, disks, IPs, and firewalls in dependency order.
  * **`tfstate`:** Tracks exact resource IDs so updates never leak orphaned VMs.
* **When to Use (and Why):**
  * Whenever you need **repeatable, automated, multi-cloud infrastructure** (like `a8s-provisioner-service` creating/scaling/destroying customer Kubernetes clusters).
  * **Why:** One unified workflow controls every cloud/hypervisor safely and prevents manual configuration drift.
* **When to Avoid (and Why):**
  * For **inside-OS configuration** (installing K3s/K8s packages, editing `/etc/ssh/sshd_config`, deploying Kubernetes YAML/Helm charts) or quick 1-off experiments.
  * **Why:** OpenTofu manages **infrastructure** (VMs, networks, disks)—use **Ansible / Kubespray** for OS/K8s setup and **Argo CD** for app deployments.

> **Note (Key Terms & Abbreviations):**
> * **IaC** (*Infrastructure as Code*) — Defining servers, networks, and firewalls in version-controlled code files (`.tf`) instead of clicking manually in a UI.
> * **`tfstate`** (*Terraform/OpenTofu State*) — The JSON state file that maps your `.tf` code to real cloud resource IDs.
> * **Configuration Drift** — When manual UI changes make the real infrastructure differ from your code.
> * **Ansible / Kubespray** — Automation tools that SSH into VMs to configure the **OS** (*Operating System*) and install **K3s / K8s** (*Kubernetes*).
> * **Argo CD** — GitOps continuous delivery tool that syncs application manifests into Kubernetes.

---

## 4. Why Each Concept Is Needed & What Happens Without It

### 1. Proxmox VE Terms
* **KVM / LXC (Virtualization):**
  * **Why needed:** Lets one physical server safely run many isolated OSes/clusters without them interfering with each other.
  * **If not used:** Everything runs on one shared OS—one crashed app, port conflict, or security breach can take down the entire server.
* **HA (High Availability):**
  * **Why needed:** Automatically restarts VMs on a healthy physical host if a server's power supply, disk, or motherboard fails.
  * **If not used:** If one physical machine goes down, every VM and Kubernetes node on it stays offline until a human manually fixes or moves it.
* **ZFS / Ceph / NFS (Resilient & Shared Storage):**
  * **Why needed:** **ZFS** prevents silent disk corruption and gives instant snapshots; **Ceph/NFS** shares storage across multiple hosts so HA can move VMs.
  * **If not used:** A single failed hard drive destroys your VMs permanently, and HA cannot restart a VM on another server because its disk is trapped on the dead server.
* **VLAN / SDN (Network Isolation):**
  * **Why needed:** Separates management, storage, and tenant/cluster traffic on the same physical cables.
  * **If not used:** All VMs sit in one flat network—anyone on one VM can sniff or attack other VMs' internal traffic.

### 2. Apache CloudStack Terms
* **VPC & Virtual Router (VR):**
  * **Why needed:** Gives each customer/cluster its own isolated private network with automatic **DHCP** (IPs), **DNS**, **SNAT** (outbound internet), and **Firewall**.
  * **If not used:** You would have to manually configure Linux `iptables`/routers for every customer and give every single VM a scarce, expensive public IP.
* **DNAT / Port Forwarding (`2222–2224` -> `:22`):**
  * **Why needed:** Lets admins SSH into multiple private VMs using **1 shared public IP**.
  * **If not used:** You either pay for a separate public IP for every node, or private worker nodes are unreachable directly from outside.
* **SSVM / CPVM (System VMs):**
  * **Why needed:** **SSVM** downloads/serves ISO & VM templates; **CPVM** powers the browser VNC console.
  * **If not used:** Users can't upload/boot OS templates or open a recovery console in the web UI.

### 3. OpenStack Terms
* **Nova / Neutron / Cinder / Swift (Separated Services):**
  * **Why needed:** Splits compute, networking, block disks, and object storage so each layer can scale independently across hundreds of racks.
  * **If not used:** At massive scale, a single monolithic controller becomes a bottleneck and cannot handle thousands of concurrent VMs/networks.
* **Keystone (IAM):**
  * **Why needed:** Centralizes tokens, roles, and project isolation so Tenant A can never view or delete Tenant B's VMs.
  * **If not used:** Every service would need separate passwords and there would be no secure multi-tenant access control.

### 4. GCP / AWS Terms
* **Cloud NAT (Network Address Translation):**
  * **Why needed:** Allows private-IP Kubernetes workers (no public IP) to download OS updates and pull Docker/container images (`docker.io`, `ghcr.io`) securely.
  * **If not used:** Private worker nodes have **no internet access**, so `apt update` and container image pulls fail (`ImagePullBackOff`).
* **Egress & SLA Awareness:**
  * **Why needed:** Understanding **egress** avoids surprise cloud bandwidth bills; **SLA** guarantees uptime for production apps.
  * **If not used:** High-traffic apps or unoptimized cross-region traffic can cause unexpected monthly cloud bills.

### 5. OpenTofu / Terraform Terms
* **IaC (`.tf` files instead of manual UI clicks):**
  * **Why needed:** Makes cluster creation repeatable, version-controlled, and automated (essential for `a8s-provisioner-service`).
  * **If not used:** You have to click through cloud consoles manually for every customer—slow, error-prone, and impossible to scale.
* **`tfstate` (State File):**
  * **Why needed:** Maps your code to exact cloud resource IDs so `scale` only adds/removes the changed nodes and `destroy` deletes everything cleanly.
  * **If not used:** The platform wouldn't know which VMs, disks, or firewalls belong to a cluster—leaving behind **orphaned VMs and disks that keep charging you money**.
* **Configuration Drift Prevention:**
  * **Why needed:** Keeps real cloud resources matching your code.
  * **If not used:** Manual hotfixes in the cloud console silently break future automated `scale` or `destroy` runs.
* **Ansible / Kubespray + Argo CD (Separate from OpenTofu):**
  * **Why needed:** OpenTofu builds the **VMs/networks**; **Ansible/Kubespray** installs **K3s/K8s + `a8s-agent`**; **Argo CD** deploys and syncs **apps**.
  * **If not used:** Trying to do OS setup and app deployments inside OpenTofu scripts is fragile, hard to debug, and breaks idempotency (re-running safely).

---

## 5. Architecture Diagrams

### How OpenTofu Controls Any Cloud / Server via API (VM, Network, Storage)

```mermaid
sequenceDiagram
    participant A8S as A8S Provisioner (Spring Boot)
    participant Tofu as OpenTofu Engine + Provider Plugin
    participant State as terraform.tfstate
    participant API as Cloud / Hypervisor API Endpoint

    A8S->>Tofu: Run tofu apply (cluster-spec.json + credentials)
    Tofu->>State: Read current state
    Tofu->>API: 1. Create Network / VPC / Subnet / Firewall / NAT
    API-->>Tofu: Network & Firewall IDs
    Tofu->>API: 2. Create Disks / Block Storage / Volumes
    API-->>Tofu: Volume IDs
    Tofu->>API: 3. Create VMs (Attach Network + Disks + SSH Key)
    API-->>Tofu: VM IDs + Private/Public IPs
    Tofu->>State: 4. Save all resource IDs in tfstate
    Tofu-->>A8S: Return nodes & IPs -> Run Ansible / K3s / Kubespray
```

### 1. Proxmox VE Architecture *(OpenTofu -> Proxmox -> Physical Server)*

```mermaid
flowchart TB
    subgraph IaC["OpenTofu / Terraform Layer (A8S Provisioner)"]
        Tofu1["OpenTofu Engine + bpg/proxmox Provider"]
        State1["tfstate (Tracks VM IDs & Disks)"] <--> Tofu1
    end

    Tofu1 -->|"HTTPS API :8006/api2/json"| PVE["Proxmox VE Control Plane (pvedaemon + HA Manager)"]

    subgraph Host1["Physical Server 1 (Debian + Linux Kernel)"]
        PVE -->|"1. QEMU / KVM & LXC"| VM1["Create & Run VMs / Containers"]
        PVE -->|"2. iproute2 / vmbr / OVS"| Net1["Create Linux Bridges, VLANs & SDN"]
        PVE -->|"3. zfs / lvcreate / rbd"| Store1["Allocate Disks (ZFS, LVM, Ceph)"]
    end

    Store1 --> Disks1["Physical NVMe / SSD / Ceph Pool"]
    Net1 --> NIC1["Physical NICs (eth0 / bond0)"]
    VM1 -.->|"SSH -> Ansible / K3s / Kubespray"| K8s1["Live K8s Cluster"]
```

### 2. Apache CloudStack Architecture *(OpenTofu -> CloudStack -> Physical Server)*

```mermaid
flowchart TB
    subgraph IaC2["OpenTofu / Terraform Layer"]
        Tofu2["OpenTofu Engine + cloudstack/cloudstack Provider"]
        State2["tfstate (Tracks VPCs, VR & VMs)"] <--> Tofu2
    end

    Tofu2 -->|"HTTPS API /client/api"| Mgmt["CloudStack Management Server + MySQL DB"]
    Mgmt -->|"Deploy Templates & Console"| SysVMs["System VMs (SSVM + CPVM)"]

    subgraph HostCS["Physical Hypervisor Host (CloudStack Agent)"]
        Agent["CloudStack Agent"]
        Agent -->|"1. libvirt / QEMU-KVM"| VMsCS["Create Customer Master & Worker VMs"]
        Agent -->|"2. OVS / Bridge + VR iptables"| VR["Create Virtual Router (VPC, DHCP, SNAT, DNAT :2222-2224)"]
        Agent -->|"3. Storage Driver"| VolCS["Attach Volumes (Ceph / NFS / iSCSI)"]
    end

    Mgmt -->|"JSON Commands (TCP 8250)"| Agent
    VMsCS -.->|"DNAT :2222-2224 -> Ansible / K8s"| K8s2["Live K8s Cluster"]
```

### 3. OpenStack Architecture *(OpenTofu -> OpenStack -> Physical Servers)*

```mermaid
flowchart TB
    subgraph IaC3["OpenTofu / Terraform Layer"]
        Tofu3["OpenTofu Engine + terraform-provider-openstack"]
        State3["tfstate (Tracks Instances, Ports & Volumes)"] <--> Tofu3
    end

    Tofu3 -->|"Keystone :5000/v3 Auth + REST APIs"| Control

    subgraph Control["OpenStack Control Plane (RabbitMQ + MariaDB)"]
        Keystone["Keystone (IAM & Tokens)"]
        Nova["Nova API & Scheduler"]
        Neutron["Neutron Server (SDN)"]
        Cinder["Cinder API (Block Storage)"]
        Glance["Glance (OS Images)"]
    end

    subgraph ComputeHost["Compute Server (KVM)"]
        NovaCompute["nova-compute -> libvirt / QEMU-KVM (Create VMs)"]
        NeutronAgent["neutron-agent -> OVS / iptables / Namespaces (VPC, Floating IP)"]
    end

    subgraph StorageServer["Storage Server"]
        CinderVol["cinder-volume -> Ceph / LVM / SAN (Create Disks)"]
    end

    Nova --> NovaCompute
    Neutron --> NeutronAgent
    Cinder --> CinderVol
    NovaCompute -.->|"SSH -> Ansible / Kubespray"| K8s3["Live K8s Cluster"]
```

### 4. GCP / AWS Architecture *(OpenTofu -> Cloud Control Plane -> Data Center)*

```mermaid
flowchart LR
    subgraph IaC4["OpenTofu / Terraform Layer (A8S Provisioner)"]
        Tofu4["OpenTofu + google / aws Provider"]
        State4["tfstate (Tracks VMs, IPs, NAT & Firewalls)"] <--> Tofu4
    end

    Tofu4 -->|"Cloud REST API"| CloudAPI["GCP / AWS Control Plane"]

    subgraph DC["Cloud Data Center Hardware (Nitro / Borg / Andromeda SDN)"]
        CloudAPI -->|"1. Virtualize VPC, NAT & Firewalls"| NetCloud["VPC + Cloud NAT + Firewall Rules"]
        CloudAPI -->|"2. Allocate Persistent Disk / EBS"| DiskCloud["SSD / Balanced Block Disks"]
        CloudAPI -->|"3. Boot Compute Engine / EC2 VMs"| VPC
    end

    subgraph VPC["Customer Cluster VPC"]
        Edge["master01 Public Edge / Bastion (Public IP + Traefik)"]
        Worker["worker01+ (Private IP Only)"]
        Edge -->|"CNI Pod Network (80/443)"| Worker
        Edge -.->|"SSH ProxyJump (-J)"| Worker
    end

    Edge -.->|"Ansible / K3s / Kubespray + a8s-agent"| K8s4["Managed K8s + Argo CD"]
```

### 5. OpenTofu / Terraform Architecture *(IaC Controller in A8S)*

```mermaid
flowchart LR
    Prov["A8S Provisioner (Spring Boot)"] -->|"Writes cluster-spec.json"| Tofu["OpenTofu Engine"]
    Code[".tf Modules (gcp, aws, proxmox)"] --> Tofu
    State["terraform.tfstate (Tracks Resource IDs)"] <--> Tofu

    Tofu -->|"Provider APIs"| Cloud["GCP / AWS / Proxmox / CloudStack / OpenStack"]
    Cloud -->|"VMs + IPs Ready"| Ansible["Ansible / K3s / Kubespray"]
    Ansible -->|"Installs K8s + a8s-agent"| K8s["Managed K8s Cluster + Argo CD"]
```

---

## 6. What Is Built-In vs. Underlying / External?

### 1. Proxmox VE
* **Built-in (comes out of the box in the Proxmox ISO):**
  * **KVM / QEMU** & **LXC** (virtualization)
  * **HA Manager** (cluster failover)
  * **ZFS** & **LVM** (local storage)
  * **Ceph** (built-in cluster storage installer & UI)
  * **Linux Bridges / VLAN / SDN** (networking)
* **External / Separate:**
  * **NFS** (connects to an external NAS server)
  * **Proxmox Backup Server (PBS)** (usually a separate backup machine)

### 2. Apache CloudStack
* **Built-in to CloudStack:**
  * **Virtual Router (VR)** (auto-deployed by CloudStack for DHCP, DNS, SNAT, DNAT `:2222–2224`, Firewall)
  * **System VMs (`SSVM` & `CPVM`)** (template & web console VMs)
  * **CKS** (CloudStack Kubernetes Service)
  * **CloudStack Agent** + multi-tenant accounts/quotas
* **Underlying / External (installed on hosts or storage servers):**
  * **Hypervisor:** KVM (`libvirt` / `QEMU`), VMware, or XCP-ng
  * **Storage:** Ceph, NFS, or iSCSI

### 3. OpenStack
* **Built-in OpenStack Core Services (part of OpenStack itself):**
  * **Nova**, **Neutron**, **Cinder**, **Swift**, **Glance**, **Keystone**, **Horizon** (and **Magnum** as an optional add-on)
* **Underlying / External (required by OpenStack to run):**
  * **Hypervisor & Network:** KVM (`libvirt` / `QEMU`), Open vSwitch (`OVS`), `iptables`
  * **Control-Plane Dependencies:** MariaDB, RabbitMQ
  * **Storage:** Ceph, LVM, or enterprise SAN

---

## 7. Step-by-Step Setup Guide & Why Each Step Is Required

### Option A: Proxmox VE + A8S *(Recommended for 1–50 Physical Servers)*

1. **Install Proxmox VE on your physical server(s)**
   * Flash the Proxmox VE ISO to USB, boot the server, and set a static management IP (e.g. `192.168.1.10/24`).
   * **Why:** Replaces the bare-metal OS with a Debian + KVM/LXC hypervisor and exposes the web UI/API on port `8006`.
2. **Configure Storage (`ZFS` / `LVM-thin` / `Ceph`) & Linux Bridge (`vmbr0`)**
   * During install (or in **Datacenter → Storage / Network**), set up `local-lvm` or `ZFS` for VM disks and `vmbr0` bridged to your physical NIC (`eth0`/`eno1`).
   * **Why:** OpenTofu needs a storage pool to place VM disks and a bridge (`vmbr0`) to give VMs network/internet access.
3. **Create a Cloud-Init Ubuntu VM Template (e.g., VM ID `9000`)**
   * Download Ubuntu Cloud Image (`.img`), import it into a VM, attach `cloudinit` drive, and convert it to a **Template**.
   * **Why:** Cloning a Cloud-Init template takes ~15 seconds and automatically injects your **SSH key**, **IP**, and **`ubuntu` user**—whereas installing from an `.iso` takes manual clicking.
4. **Create a Proxmox API Token (`Datacenter → Permissions → API Tokens`)**
   * Create a user/token (e.g. `a8s@pve!provisioner`) with `Administrator` (or VM/Storage/Network) privileges.
   * **Why:** OpenTofu (`bpg/proxmox`) uses this token over `https://<proxmox-ip>:8006/api2/json` instead of your root password.
5. **Connect to A8S (`secrets.properties` + Infra Catalog)**
   * Set `PROXMOX_VE_ENDPOINT=https://<proxmox-ip>:8006` and `PROXMOX_VE_API_TOKEN=<token>` in `a8s-provisioner-service`, then enable **Proxmox** in **Infra Catalog**.
   * **Why:** Allows A8S customers/admins to provision K3s/K8s clusters on your physical hardware automatically.

### Option B: Apache CloudStack *(For Multi-Tenant VPS / Cloud Business)*

1. **Prepare Management Server + MySQL/MariaDB**
   * Install `cloudstack-management` and MySQL on a dedicated controller VM/server, then initialize the database (`cloudstack-setup-databases`).
   * **Why:** Stores all tenant accounts, quotas, IP pools, and VPC topologies.
2. **Prepare Hypervisor Host(s) (`cloudstack-agent` + KVM + Bridge)**
   * On each physical compute host, install `qemu-kvm`, `libvirt`, configure Linux bridge `cloudbr0`/`cloudbr1`, and install `cloudstack-agent`.
   * **Why:** The Management Server sends commands to `cloudstack-agent` (port `8250`) to actually boot VMs and wire virtual networks.
3. **Configure Primary & Secondary Storage (`NFS` / `Ceph`)**
   * Mount Primary Storage (for running VM disks) and Secondary Storage (for OS templates/ISOs, seeded with the CloudStack System VM template).
   * **Why:** System VMs (`SSVM` & `CPVM`) must boot from Secondary Storage before CloudStack can download templates or open consoles.
4. **Run the Zone Setup Wizard in CloudStack UI**
   * Define **Zone → Pod → Cluster → Host → Primary/Secondary Storage → Public & Guest IP Ranges**.
   * **Why:** Tells CloudStack which physical servers and public IP blocks belong to each data center zone.
5. **Generate API Key & Secret Key for OpenTofu**
   * In CloudStack UI (**Accounts → Users → Generate Keys**), copy `API Key` + `Secret Key` for OpenTofu (`cloudstack/cloudstack` at `https://<host>/client/api`).
   * **Why:** Lets OpenTofu create isolated VPCs, Virtual Routers, port-forwarding rules (`2222–2224`), and VMs automatically.

### Option C: OpenStack *(Enterprise Scale — via `Kolla-Ansible`)*

1. **Prepare a Deployment Host + Target Nodes (Ubuntu/Rocky)**
   * Set up passwordless SSH from a control node to your Controller, Compute, and Storage nodes, and install **Kolla-Ansible** + Docker.
   * **Why:** Installing Nova, Neutron, Keystone, Cinder, RabbitMQ, and MariaDB manually is error-prone; Kolla-Ansible deploys each service cleanly in containers.
2. **Configure `/etc/kolla/globals.yml` & `multinode` Inventory**
   * Set `kolla_base_distro`, `network_interface` (management), `neutron_external_interface` (public/provider NIC), `enable_cinder: "yes"`, and `kolla_internal_vip_address`.
   * **Why:** Maps which physical servers run the Control Plane vs. KVM Compute vs. Cinder Storage, and which NIC carries tenant/public traffic.
3. **Bootstrap, Precheck & Deploy (`kolla-ansible bootstrap-servers && prechecks && deploy`)**
   * Kolla installs Docker, pulls OpenStack service images, starts MariaDB/RabbitMQ, and deploys Keystone, Nova, Neutron, Glance, and Horizon.
   * **Why:** Verifies ports, disks, and VIPs before bringing up the full cloud control plane.
4. **Post-Deploy (`kolla-ansible post-deploy` + `init-runonce`)**
   * Generates `/etc/kolla/admin-openrc.sh` (Keystone URL `:5000/v3` + credentials), uploads an Ubuntu/Cirros image to Glance, and creates the initial external network & flavors.
   * **Why:** OpenTofu (`terraform-provider-openstack`) reads those `OS_AUTH_URL` / `OS_USERNAME` / `OS_PASSWORD` variables to authenticate with Keystone and provision VMs, floating IPs, and Cinder disks.

---

## 8. How Public Clouds (AWS, GCP, Azure, DigitalOcean) Control Their Servers

Public clouds (**AWS, GCP, Azure, DigitalOcean**) built their own **custom control planes and hypervisor stacks in-house** instead of using Proxmox, CloudStack, or OpenStack—though they still use the same core building blocks (**KVM/Hyper-V**, **SDN**, and **distributed storage**):

1. **AWS (Amazon Web Services)**
   * **Hypervisor & Hardware:** **AWS Nitro System** — custom Nitro hardware cards offload VPC networking, EBS storage, and security from the CPU, paired with a lightweight **KVM-based Nitro Hypervisor**.
   * **Control Plane:** Amazon's proprietary EC2, VPC, EBS, and IAM services.

2. **GCP (Google Cloud Platform)**
   * **Hypervisor & Scheduler:** Google's **Borg** cluster manager (the ancestor of Kubernetes) schedules Compute Engine VMs onto **KVM**.
   * **Network & Storage:** **Andromeda SDN** (custom VPCs, Cloud NAT, firewalls) + **Colossus** distributed storage (Persistent Disk & GCS).

3. **Microsoft Azure**
   * **Hypervisor & Hardware:** Customized **Hyper-V** + **FPGA SmartNICs** for virtual networking.
   * **Control Plane:** **Azure Fabric Controller** & **Azure Resource Manager (ARM)**.

4. **DigitalOcean**
   * **Hypervisor & Control Plane:** Standard **Linux QEMU/KVM** managed by DigitalOcean's own custom **Go** control-plane services and SDN/Ceph storage.

**In short:** They replaced the *management layer* (Proxmox / CloudStack / OpenStack) with their own proprietary software, and expose it to you and **OpenTofu** through their public **Cloud REST APIs**.

> [!NOTE]
> **Where does AWS Nitro sit compared to Proxmox VE, CloudStack, and OpenStack?**
> * **Per-Server Layer (runs on each physical server):** **AWS Nitro System** (Nitro Hypervisor + Nitro VPC/EBS/Security cards) does the same per-server job as **Linux + QEMU/KVM + `libvirt` + OVS/Linux Bridge** under Proxmox, CloudStack, or OpenStack.
> * **Data-Center Control Plane Layer (manages thousands of servers, tenants, quotas, APIs):** **AWS EC2 / VPC / EBS / IAM** (talking to Nitro on every host) is the equivalent of **Apache CloudStack** or **OpenStack** (Nova/Neutron/Cinder/Keystone), while **Proxmox VE** bundles a lightweight cluster manager together with KVM/storage.

---

## 9. Technologies & Programming Languages Behind Each Tool

1. **Proxmox VE**
   * **Control Plane & API:** **Perl** (`pvedaemon`, `pveproxy`) + **Rust** (newer components like Proxmox Backup Server)
   * **Web UI:** **JavaScript (ExtJS)**
   * **OS & Virtualization:** **Debian Linux**, **C** (**QEMU/KVM**, **LXC**), **ZFS**, **Ceph**

2. **Apache CloudStack**
   * **Management Server & Agent:** **Java** (Spring framework)
   * **Database:** **MySQL / MariaDB**
   * **Web UI:** **Vue.js**
   * **Virtual Router:** **Debian Linux + Python** (`iptables`, `dnsmasq`, `haproxy`)

3. **OpenStack**
   * **All Core Services (Nova, Neutron, Cinder, Keystone, Glance, Swift):** **Python**
   * **Web UI (Horizon):** **Python (Django)**
   * **Messaging & Database:** **RabbitMQ** + **MariaDB / MySQL**

4. **OpenTofu / Terraform**
   * **Core Engine & All Provider Plugins:** **Go (Golang)** (communicating with plugins over **gRPC**)

5. **Kubernetes / K3s**
   * **Control Plane, Kubelet, `etcd`, `containerd`:** **Go (Golang)**
