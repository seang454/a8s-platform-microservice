# Kubernetes Ingress & Gateway API Controllers — Detailed Deep-Dive Guide

> Controller-by-controller guide explaining **what each controller is**, **when/where to use it**, **why to choose it**, **when to avoid it**, and its **advantages & disadvantages**.

---

## 1. Traefik v3
- **What is it?** A modern, cloud-native reverse proxy and load balancer written in Go, built specifically for containers and Kubernetes.
- **When / Where to use it:** Self-managed Kubernetes clusters (GCP VMs, bare metal, k3s, on-prem) where you need **both HTTP/HTTPS apps and TCP databases** (PostgreSQL, MySQL, MongoDB, Redis, Cassandra) in one simple tool.
- **Why you should choose it:** One lightweight binary supports **all 3** routing models (`Ingress`, `IngressRoute`/`IngressRouteTCP`, and `Gateway API`), auto-discovers Kubernetes services, and requires zero reload downtime.
- **When to avoid it:** When you need a full enterprise API Management portal (developer portal, monetization, GraphQL federation) or a full East-West service mesh (automatic pod-to-pod mTLS everywhere).
- **Advantages:** Very easy to configure; native `IngressRouteTCP` for databases; low memory footprint; built-in dashboard & Prometheus metrics; zero-downtime dynamic config.
- **Disadvantages:** Slightly lower raw throughput at extreme scale (100k+ RPS per node) compared to C/C++ proxies (Envoy/HAProxy/NGINX); enterprise features (like Traefik Hub) are paid.

---

## 2. `ingress-nginx` (Kubernetes Community)
- **What is it?** The classic, community-maintained Kubernetes Ingress Controller built on open-source NGINX.
- **When / Where to use it:** Legacy Kubernetes clusters that already rely heavily on `nginx.ingress.kubernetes.io/*` annotations and haven't migrated yet.
- **Why you should choose it:** Huge amount of community tutorials/examples if you are maintaining an older cluster.
- **When to avoid it:** **Any brand-new cluster today.** The Kubernetes SIG Network team is retiring `ingress-nginx` in favor of Gateway API, and it does **not** support Gateway API or clean per-app TCP CRDs.
- **Advantages:** Battle-tested for years; massive community documentation; familiar NGINX behavior.
- **Disadvantages:** Being retired/deprecated; no Gateway API support; messy annotation sprawl; TCP routing requires editing a global ConfigMap; reloads NGINX workers on some config changes.

---

## 3. NGINX Ingress Controller (F5 / NGINX Inc.)
- **What is it?** F5's official, commercially backed NGINX Ingress Controller (separate codebase from `ingress-nginx`).
- **When / Where to use it:** Enterprises already paying for **NGINX Plus** / F5 App Protect WAF that want commercial SLA support on Kubernetes.
- **Why you should choose it:** Official F5 support, clean CRDs (`VirtualServer`, `TransportServer` for TCP/UDP), and zero-downtime dynamic reloads (in NGINX Plus).
- **When to avoid it:** If you want **Gateway API** (F5 recommends **NGINX Gateway Fabric** instead) or if you want full enterprise features for free (many advanced features require a paid NGINX Plus license).
- **Advantages:** High performance; commercial support & WAF (NGINX App Protect); clean `VirtualServer`/`TransportServer` CRDs.
- **Disadvantages:** Best features (live metrics, active health checks, JWT, dynamic reload) are locked behind paid NGINX Plus; no Gateway API support.

---

## 4. NGINX Gateway Fabric (F5)
- **What is it?** F5's modern, next-generation Kubernetes controller built **exclusively** for the official **Gateway API** using NGINX as the data plane.
- **When / Where to use it:** New Kubernetes clusters where the team loves NGINX performance and wants to standardize 100% on Kubernetes **Gateway API**.
- **Why you should choose it:** Clean, future-proof Gateway API implementation backed by F5/NGINX without legacy `Ingress` baggage.
- **When to avoid it:** If you still have existing Helm charts using standard `kind: Ingress` (it does **not** read `Ingress` resources) or need mature raw TCP database routing today.
- **Advantages:** Native Gateway API from day one; fast NGINX data plane; clean separation of admin (`Gateway`) vs developer (`HTTPRoute`) roles.
- **Disadvantages:** Does not support standard `Ingress`; newer ecosystem with fewer plugins/features than Traefik or Envoy Gateway.

---

## 5. Envoy Gateway
- **What is it?** The official CNCF reference implementation of **Kubernetes Gateway API**, powered by **Envoy Proxy** (C++).
- **When / Where to use it:** Modern, large-scale Kubernetes platforms standardizing on **Gateway API** that want Envoy's speed and advanced traffic policies without installing a full Istio service mesh.
- **Why you should choose it:** Backed by the CNCF & Envoy community; supports `HTTPRoute`, `TLSRoute`, `TCPRoute`, `GRPCRoute`, rate limiting, OIDC/JWT, and circuit breaking cleanly.
- **When to avoid it:** If you still depend on standard `kind: Ingress` YAMLs (it is Gateway-API-only) or want the simplest possible 1-container setup on small VMs.
- **Advantages:** Extremely high performance & low tail latency (Envoy C++); richest official Gateway API feature set; zero service-mesh overhead.
- **Disadvantages:** No standard `Ingress` support; slightly more moving parts (control plane + Envoy fleet) than a single Traefik binary.

---

## 6. Contour
- **What is it?** A lightweight CNCF Ingress & Gateway API controller powered by Envoy Proxy (originally created by VMware/Heptio).
- **When / Where to use it:** Multi-team clusters where you want Envoy performance and safe multi-tenant route delegation (`HTTPProxy`) without full service mesh complexity.
- **Why you should choose it:** Solves multi-team conflicts cleanly (Team A can't accidentally break Team B's domain) and supports `Ingress`, `HTTPProxy`, and `Gateway API`.
- **When to avoid it:** If you need heavy API Gateway plugins (WAF, OAuth2 portal, Lua/JS scripting) or complex TCP database routing.
- **Advantages:** Fast Envoy data plane; excellent multi-tenant `HTTPProxy` delegation; lightweight and stable.
- **Disadvantages:** Smaller community than Traefik/Envoy Gateway; fewer built-in auth/rate-limit plugins out of the box.

---

## 7. Istio
- **What is it?** The most widely adopted Kubernetes **Service Mesh** (powered by Envoy), which also includes an Ingress/Gateway API controller.
- **When / Where to use it:** Large microservice enterprises needing **East-West** (pod-to-pod) zero-trust **mTLS**, distributed tracing, fault injection, and complex canary rollouts across hundreds of services.
- **Why you should choose it:** Complete end-to-end security (automatic mTLS everywhere) and deep observability across both edge traffic and internal service-to-service traffic.
- **When to avoid it:** Small/medium clusters or when you only need North-South (external → cluster) ingress — Istio adds significant RAM/CPU overhead and operational complexity.
- **Advantages:** Gold-standard zero-trust mTLS; powerful traffic control (`VirtualService`, `DestinationRule`); supports `Ingress` + `Gateway API` + Ambient Mesh mode.
- **Disadvantages:** Steep learning curve; higher memory/CPU cost; overkill if you just need an edge ingress/DB proxy.

---

## 8. Cilium
- **What is it?** An eBPF-based Kubernetes **CNI** (cluster networking layer) that also includes a built-in Ingress Controller, Gateway API Controller, and L4 Load Balancer.
- **When / Where to use it:** Modern clusters built from scratch where you want **networking + firewall + kube-proxy replacement + Ingress/Gateway API** unified into one ultra-fast eBPF stack.
- **Why you should choose it:** Incredible network performance (bypasses iptables using Linux kernel eBPF), built-in L7 observability (Hubble), and built-in L2/BGP LoadBalancer IP pools.
- **When to avoid it:** When you cannot change your cluster's CNI (e.g., an already-running cluster using Calico/Flannel) or when you are on older Linux kernels that don't support modern eBPF features.
- **Advantages:** Blazing-fast kernel-level eBPF networking; replaces `kube-proxy`, MetalLB, and Ingress Controller in one tool; deep Hubble traffic visualization.
- **Disadvantages:** Tightly coupled to your cluster CNI (harder to swap later); requires newer Linux kernels; more complex to debug when eBPF rules block traffic.

---

## 9. HAProxy Ingress
- **What is it?** A Kubernetes Ingress Controller powered by **HAProxy** (C), famous for ultra-fast, rock-solid L4/L7 load balancing.
- **When / Where to use it:** High-throughput, latency-sensitive production workloads (e.g., high-volume HTTP/TCP traffic, financial APIs) where raw connection speed and tiny CPU/RAM usage matter most.
- **Why you should choose it:** Industry-leading connection handling, minimal memory footprint, and battle-tested TCP/HTTP load balancing.
- **When to avoid it:** If you need a rich plugin ecosystem (OIDC, API keys, Wasm) or full Gateway API maturity.
- **Advantages:** Extremely fast and memory-efficient; rock-solid TCP & HTTP load balancing; detailed HAProxy stats page.
- **Disadvantages:** Gateway API support is still maturing; fewer modern cloud-native middlewares/plugins than Traefik or Kong.

---

## 10. Kong
- **What is it?** A full-featured **API Gateway** (built on NGINX/OpenResty) that also runs as a Kubernetes Ingress & Gateway API controller.
- **When / Where to use it:** Public API platforms where you need **API keys, OAuth2/OIDC, per-consumer rate limiting, request/response transformation, monetization, and developer portals**.
- **Why you should choose it:** Massive plugin ecosystem (`KongPlugin`) and strong consumer/tenant API management (`KongConsumer`) right at the Kubernetes edge.
- **When to avoid it:** If you only need simple reverse proxying or database TCP routing — Kong is heavier than Traefik for basic ingress.
- **Advantages:** Best-in-class API Gateway plugin ecosystem; supports `Ingress`, `Gateway API`, and `TCPIngress`; works DB-less in Kubernetes.
- **Disadvantages:** Heavier footprint than Traefik; many advanced enterprise plugins (OIDC, advanced rate limiting) require paid Kong Enterprise.

---

## 11. Apache APISIX
- **What is it?** An open-source, high-performance **API Gateway** (Apache Software Foundation, built on NGINX/OpenResty) with a Kubernetes Ingress & Gateway API controller.
- **When / Where to use it:** Teams that want **Kong-level API Gateway features** (auth, rate limiting, canary, observability, Lua/Go/Python plugins) **100% open source** without paying for Enterprise tiers.
- **Why you should choose it:** Very fast dynamic routing (radix-tree router), 80+ free built-in plugins, and zero-downtime reloads.
- **When to avoid it:** If you prefer a dead-simple, zero-extra-component ingress controller (traditional APISIX used `etcd`, though standalone/DB-less mode is now supported).
- **Advantages:** Rich free plugin ecosystem (no paywall on key plugins); high performance; supports HTTP, TCP, UDP, and gRPC.
- **Disadvantages:** Slightly steeper setup/learning curve than Traefik; smaller Western enterprise adoption than Kong/Envoy.

---

## 12. Emissary-ingress (Ambassador)
- **What is it?** A CNCF **API Gateway & Ingress Controller** built on Envoy Proxy, focused on developer self-service.
- **When / Where to use it:** Microservice teams that want Envoy speed plus easy declarative `Mapping` CRDs and pluggable external Auth/RateLimit services.
- **Why you should choose it:** Developer-friendly CRDs (`Mapping`, `TCPMapping`), easy gRPC/WebSocket support, and strong Envoy foundation.
- **When to avoid it:** If you want a pure, minimal Gateway API controller (Envoy Gateway is now the cleaner CNCF standard) or want to avoid paid Edge Stack upsells.
- **Advantages:** Powered by Envoy; clean `Mapping` model for microservices; built-in external auth/rate-limit hooks.
- **Disadvantages:** Many advanced features (SSO, WAF, Developer Portal) are gated behind commercial Ambassador Edge Stack; momentum has shifted toward Envoy Gateway.

---

## 13. GCP GCLB / GKE Gateway Controller
- **What is it?** Google Cloud's managed Ingress & Gateway API controller that automatically provisions real **Google Cloud Load Balancers** outside your cluster.
- **When / Where to use it:** Production **GKE** clusters where you have cloud budget and want Google's global Anycast IPs, **Cloud Armor (WAF/DDoS)**, and **Cloud CDN** integrated natively.
- **Why you should choose it:** Global Anycast routing (traffic enters Google's edge nearest the user), zero proxy pods to manage inside your cluster, and native Google-managed TLS certs.
- **When to avoid it:** **Self-managed VMs (non-GKE)** or cost-sensitive projects — every GCP Load Balancer + forwarding rule + egress traffic costs real monthly money.
- **Advantages:** Global Anycast performance; native Cloud Armor WAF & Cloud CDN; fully managed by Google.
- **Disadvantages:** Paid per Load Balancer; GCP vendor lock-in; slow config propagation (1–3 minutes per change); primarily designed for GKE.

---

## 14. AWS Load Balancer Controller
- **What is it?** AWS's official Kubernetes controller that provisions **AWS Application Load Balancers (ALB)** for `Ingress` and **Network Load Balancers (NLB)** for `LoadBalancer` Services.
- **When / Where to use it:** **EKS** (or AWS-hosted Kubernetes) clusters that want native AWS ACM TLS certificates, AWS WAF, Cognito auth, and direct Pod-IP routing.
- **Why you should choose it:** Deep AWS integration (ACM free certs, WAF, IAM, Shield DDoS) and direct Pod IP targeting without extra node hops.
- **When to avoid it:** Outside AWS, or when you have many apps and want to avoid paying for multiple ALBs/NLBs.
- **Advantages:** Native AWS security & ACM certs; fully managed scaling; high reliability.
- **Disadvantages:** AWS-only lock-in; monthly ALB/NLB + LCU costs; no built-in Gateway API (AWS uses separate VPC Lattice controller).

---

## 15. Azure AGIC (Application Gateway Ingress Controller)
- **What is it?** Microsoft Azure's controller that connects AKS directly to **Azure Application Gateway** (L7 Load Balancer + WAF).
- **When / Where to use it:** **AKS** clusters in enterprise Azure environments that mandate Azure WAF, Azure Private Link, and centralized Azure networking.
- **Why you should choose it:** Eliminates an extra proxy hop inside AKS and integrates directly with Azure WAF and Key Vault.
- **When to avoid it:** Outside Azure, or when you need fast config updates, Gateway API, or low cost (Application Gateway is expensive and slower to update).
- **Advantages:** Native Azure WAF & Key Vault integration; managed by Azure.
- **Disadvantages:** Azure-only lock-in; high monthly cost; slow reconciliation when many Ingress rules change; no Gateway API (Microsoft is moving toward **Application Gateway for Containers**).

---

## Summary Recommendation for A8S on GCP VMs
- **Best overall fit:** **Traefik v3** — \$0 Cloud LB cost, runs cleanly as a `DaemonSet` on self-managed GCP VMs, and handles **standard `Ingress`** (Monolithic/Microservices) + **`IngressRouteTCP`** (Databases) + **Gateway API** in one lightweight controller.
