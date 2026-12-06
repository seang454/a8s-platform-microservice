# Kubernetes Traffic Routing: Service, Ingress, Gateway API & Controllers

> Quick reference covering the Kubernetes traffic-routing YAML standards, how Controllers work, and a full comparison of Ingress & Gateway API controllers.

---

## 1. Core Concepts: Rules (YAML) vs Engine (Controller)

| Layer | What it is | Examples |
| :--- | :--- | :--- |
| **`Service`** (`v1`) | Built-in Kubernetes L4 (TCP/UDP) exposure | `ClusterIP` (internal), `NodePort` (`30000-32767`), `LoadBalancer` (Cloud LB / MetalLB) |
| **Standard `Ingress`** (`networking.k8s.io/v1`) | Official Kubernetes L7 (**HTTP/HTTPS only**) YAML standard | `kind: Ingress` with `ingressClassName: traefik` |
| **Gateway API** (`gateway.networking.k8s.io/v1`) | Official next-gen Kubernetes **L4 + L7** YAML standard (replaces `Ingress`) | `GatewayClass`, `Gateway`, `HTTPRoute`, `TLSRoute`, `TCPRoute`, `UDPRoute` |
| **Vendor CRDs** | Controller-specific custom YAML resources | Traefik `IngressRoute` / `IngressRouteTCP`, Istio `VirtualService`, F5 `VirtualServer` |
| **Controller** | The running Pod / proxy engine that watches the YAMLs above and routes live traffic | **Traefik v3**, Envoy Gateway, NGINX Gateway Fabric, Cilium, Istio, Kong, HAProxy |

> **Key rule:** `Ingress` and `Gateway API` are **only YAML specifications** — by themselves they do nothing until a **Controller** Pod is running in the cluster to read them and route traffic.

---

## 2. Example: Standard `Service` + `Ingress`

```yaml
apiVersion: v1
kind: Service
metadata:
  name: my-app-svc
  namespace: default
spec:
  type: ClusterIP
  selector:
    app: my-app
  ports:
    - name: http
      port: 8080
      targetPort: 8080
---
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: my-app
  namespace: default
spec:
  ingressClassName: traefik
  rules:
    - host: app.seang.shop
      http:
        paths:
          - path: /
            pathType: Prefix
            backend:
              service:
                name: my-app-svc
                port:
                  number: 8080
```

---

## 3. `ingress-nginx` vs `NGINX Ingress Controller`

| Feature | **`ingress-nginx`** (Community) | **`NGINX Ingress Controller`** (F5 / NGINX Inc.) |
| :--- | :--- | :--- |
| **Maintainer** | Kubernetes SIG Network (`kubernetes/ingress-nginx`) | F5 / NGINX Inc. (`nginxinc/kubernetes-ingress`) |
| **License / Cost** | 100% Free & Open Source | Open Source + Paid **NGINX Plus** Enterprise version |
| **Annotations prefix** | `nginx.ingress.kubernetes.io/...` | `nginx.org/...` *(different & incompatible)* |
| **Custom CRDs** | None (annotations + ConfigMaps) | `VirtualServer`, `TransportServer` |
| **Gateway API** | ❌ No | ❌ Separate project (**NGINX Gateway Fabric**) |
| **Status** | Being retired in favor of Gateway API | Actively maintained by F5 |

---

## 4. Full Landscape of Kubernetes Ingress & Gateway API Controllers

| Controller | Proxy Engine | Standard `Ingress` | **Gateway API** | Own CRDs | Notes |
| :--- | :--- | :---: | :---: | :--- | :--- |
| **Traefik v3** *(A8S)* | Traefik (Go) | ✅ | ✅ | `IngressRoute`, `IngressRouteTCP`, `Middleware` | All-in-one, lightweight, great for HTTP + DB TCP on VMs |
| **`ingress-nginx`** | NGINX | ✅ | ❌ | None | Community K8s project (being retired) |
| **NGINX Ingress Controller** | NGINX / NGINX Plus | ✅ | ❌ | `VirtualServer`, `TransportServer` | F5/NGINX commercial-backed |
| **NGINX Gateway Fabric** | NGINX | ❌ | ✅ | None | F5's Gateway API successor to NGINX Ingress |
| **Envoy Gateway** | Envoy (C++) | ❌ | ✅ | `BackendTrafficPolicy`, `SecurityPolicy` | CNCF reference Gateway API implementation |
| **Contour** | Envoy | ✅ | ✅ | `HTTPProxy` | Lightweight Envoy controller (VMware/CNCF) |
| **Istio** | Envoy | ✅ | ✅ | `Gateway`, `VirtualService` | Full Service Mesh + Gateway |
| **Cilium** | eBPF + Envoy | ✅ | ✅ | `CiliumEnvoyConfig` | CNI networking + Ingress/Gateway built-in |
| **HAProxy Ingress** | HAProxy (C) | ✅ | ✅ *(partial)* | `Global`, `Backend` | Very fast L4/L7 proxy |
| **Kong** | NGINX/OpenResty | ✅ | ✅ | `KongPlugin`, `KongIngress` | API Gateway focused (auth, rate-limit plugins) |
| **APISIX** | NGINX/OpenResty | ✅ | ✅ | `ApisixRoute` | Apache API Gateway + Ingress |
| **Emissary / Ambassador** | Envoy | ✅ | ✅ | `Mapping` | API Gateway on Envoy |
| **GCP GCLB / GKE Gateway** | Google Cloud LB | ✅ | ✅ | `GCPBackendPolicy` | Managed GCP Cloud LB (paid per LB) |
| **AWS Load Balancer Controller** | AWS ALB / NLB | ✅ | ❌ *(separate Lattice/ALB)* | `TargetGroupBinding` | Managed AWS LB (paid per LB) |
| **Azure AGIC** | Azure App Gateway | ✅ | ❌ | None | Managed Azure LB (paid per LB) |

---

## 5. Why A8S Uses Traefik v3
For **self-managed GCP VMs with \$0 Cloud LB cost**, **Traefik v3** sits in the sweet spot:
- **1 single lightweight binary/Pod** (`DaemonSet` on Ingress VMs)
- Supports **all 3** YAML models simultaneously:
  1. Standard `Ingress` (`--providers.kubernetesingress=true`) for Monolithic & Microservice apps
  2. Traefik CRDs (`--providers.kubernetescrd=true`) for Database TCP/SNI (`IngressRouteTCP`)
  3. Kubernetes Gateway API (`--providers.kubernetesgateway=true`) whenever you want to adopt `HTTPRoute` / `TCPRoute`


---

## 6. Complete Controller-by-Controller Guide & CRD Reference

### 1. Traefik v3 (`traefik.io/v1alpha1`)
- **What is it?** A modern, cloud-native reverse proxy and load balancer written in Go, built specifically for containers and Kubernetes.
- **When / Where to use it:** Self-managed Kubernetes clusters (GCP VMs, bare metal, k3s, on-prem) where you need **both HTTP/HTTPS apps and TCP databases** (PostgreSQL, MySQL, MongoDB, Redis, Cassandra) in one simple tool.
- **Why you should choose it:**
  - **All-in-one simplicity:** One lightweight binary handles **standard `Ingress`**, **Traefik CRDs (`IngressRoute` / `IngressRouteTCP`)**, **and Kubernetes Gateway API** — so you never need to maintain two different proxies for web apps and databases.
  - **First-class Database TCP routing:** Exposing PostgreSQL, MySQL, MongoDB, Redis, or Cassandra with TLS SNI (`IngressRouteTCP`) is clean, declarative YAML per database — no fragile global ConfigMaps.
  - **Zero-downtime dynamic discovery:** Traefik watches Kubernetes natively and applies new routes or TLS certs in milliseconds without restarting workers or dropping active connections.
- **When to avoid it:**
  - **You need a full API Management platform:** If you want a public developer portal, API key billing/monetization, or complex GraphQL federation out of the box, Traefik open-source is too minimal — use **Kong** or **APISIX** instead.
  - **You need automatic pod-to-pod (East-West) mTLS everywhere:** Traefik handles edge (North-South) traffic, not a full service mesh — use **Istio** or **Cilium** for automatic internal mTLS across hundreds of microservices.
  - **Ultra-extreme single-node throughput (100k+ RPS per node):** Because Traefik is written in Go (garbage-collected), C/C++ proxies like **Envoy** or **HAProxy** squeeze out lower p99 tail latency at massive scale.
- **Advantages:** Very easy to configure; native `IngressRouteTCP` for databases; low memory footprint; built-in dashboard & Prometheus metrics; zero-downtime dynamic config.
- **Disadvantages:** Slightly lower raw throughput at extreme scale (100k+ RPS per node) compared to C/C++ proxies (Envoy/HAProxy/NGINX); enterprise features (like Traefik Hub) are paid.
- **Available CRDs:**
  - **`IngressRoute`**: Defines HTTP/HTTPS routing rules (domain, path, headers, TLS, and middlewares) to Kubernetes Services.
  - **`IngressRouteTCP`**: Defines raw TCP and TLS passthrough / SNI routing (used for databases like PostgreSQL, MySQL, MongoDB, Redis, Cassandra, or SSH).
  - **`IngressRouteUDP`**: Defines UDP routing rules (e.g., DNS, syslog, gaming, or streaming protocols).
  - **`Middleware`**: Modifies HTTP requests/responses before they hit your app (rate limiting, Basic/JWT auth, CORS headers, path stripping, HTTP→HTTPS redirect, IP allowlisting).
  - **`MiddlewareTCP`**: Applies rules to TCP connections (IP allowlisting, limiting concurrent connections).
  - **`TLSOption`**: Configures TLS security parameters (minimum TLS version like TLS 1.3, allowed cipher suites, and client mTLS verification).
  - **`TLSStore`**: Defines default TLS certificates (e.g., a fallback wildcard cert when no specific cert matches).
  - **`TraefikService`**: Advanced backend routing such as weighted load balancing (canary releases like 90% v1 / 10% v2) and traffic mirroring.
  - **`ServersTransport`**: Configures how Traefik connects to backend HTTP pods (timeouts, self-signed backend certs, mTLS to pods).
  - **`ServersTransportTCP`**: Configures how Traefik connects to backend TCP pods (dial timeout, backend TLS/SNI settings).

### 2. `ingress-nginx` (Kubernetes Community)
- **What is it?** The classic, community-maintained Kubernetes Ingress Controller built on open-source NGINX.
- **When / Where to use it:** Legacy Kubernetes clusters that already rely heavily on `nginx.ingress.kubernetes.io/*` annotations and haven't migrated yet.
- **Why you should choose it:**
  - **Maintaining an existing legacy cluster:** If you already have hundreds of `Ingress` manifests packed with `nginx.ingress.kubernetes.io/*` annotations, keeping it temporarily avoids an immediate risky rewrite.
  - **Massive historical knowledge base:** Almost every Kubernetes tutorial from 2018–2024 uses it, making it easy to look up legacy troubleshooting answers while planning your migration to **Traefik v3** or **Gateway API**.
- **When to avoid it:**
  - **Any brand-new cluster today:** Kubernetes SIG Network is officially retiring `ingress-nginx` in favor of Gateway API, so starting a new platform on it creates immediate migration debt.
  - **You need Gateway API or clean Database TCP routing:** It does **not** support Gateway API, and exposing TCP databases requires editing a single fragile global `ConfigMap` instead of clean per-app CRDs like Traefik's `IngressRouteTCP`.
  - **You want clean, readable YAML:** Complex rules quickly turn into 15+ messy `nginx.ingress.kubernetes.io/*` annotations that are easy to misconfigure.
- **Advantages:** Battle-tested for years; massive community documentation; familiar NGINX behavior.
- **Disadvantages:** Being retired/deprecated; no Gateway API support; messy annotation sprawl; TCP routing requires editing a global ConfigMap; reloads NGINX workers on some config changes.
- **Available CRDs:**
  - **No custom CRDs.** Only uses standard Kubernetes `Ingress` (`networking.k8s.io/v1`) plus annotations (`nginx.ingress.kubernetes.io/...`) and global `ConfigMap`s.

### 3. NGINX Ingress Controller (F5 / NGINX Inc., `k8s.nginx.org/v1`)
- **What is it?** F5's official, commercially backed NGINX Ingress Controller (separate codebase from `ingress-nginx`).
- **When / Where to use it:** Enterprises already paying for **NGINX Plus** / F5 App Protect WAF that want commercial SLA support on Kubernetes.
- **Why you should choose it:**
  - **Commercial enterprise SLA & WAF:** If your company already pays for **NGINX Plus** or **F5 App Protect WAF**, you get official 24/7 vendor support and enterprise compliance out of the box.
  - **Clean CRDs beyond standard `Ingress`:** `VirtualServer`, `VirtualServerRoute`, and `TransportServer` let teams split large routes safely and expose TCP/UDP services cleanly without messy annotations.
  - **Proven NGINX performance:** Ideal for teams whose ops engineers already know NGINX tuning inside and out.
- **When to avoid it:**
  - **You want Kubernetes Gateway API:** This controller does **not** support Gateway API — F5 built **NGINX Gateway Fabric** separately for that.
  - **You don't want to pay for NGINX Plus:** Many of its best production features (live metrics dashboard, zero-downtime dynamic reloads, active health checks, JWT validation, WAF) are locked behind the paid NGINX Plus license.
  - **You want 100% open-source parity:** On the free version, you miss key enterprise features that **Traefik** or **Envoy Gateway** give you for free.
- **Advantages:** High performance; commercial support & WAF (NGINX App Protect); clean `VirtualServer`/`TransportServer` CRDs.
- **Disadvantages:** Best features (live metrics, active health checks, JWT, dynamic reload) are locked behind paid NGINX Plus; no Gateway API support.
- **Available CRDs:**
  - **`VirtualServer`**: Replacement for standard `Ingress` supporting traffic splitting, canary routing, error pages, and advanced HTTP routing.
  - **`VirtualServerRoute`**: Splits a large `VirtualServer` into smaller sub-routes managed by different teams/namespaces.
  - **`TransportServer`**: Handles raw TCP, UDP, and TLS passthrough routing (used for databases and non-HTTP services).
  - **`Policy`**: Reusable security and traffic policies (JWT auth, rate limiting, IP access control, WAF, OIDC) attached to `VirtualServer`s.
  - **`GlobalConfiguration`**: Defines cluster-wide TCP/UDP listeners (ports) that `TransportServer` resources can bind to.

### 4. NGINX Gateway Fabric (F5, `gateway.nginx.org/v1alpha1` / `v1alpha2`)
- **What is it?** F5's modern, next-generation Kubernetes controller built **exclusively** for the official **Gateway API** using NGINX as the data plane.
- **When / Where to use it:** New Kubernetes clusters where the team loves NGINX performance and wants to standardize 100% on Kubernetes **Gateway API**.
- **Why you should choose it:**
  - **Future-proof NGINX on Gateway API:** If your team loves NGINX's speed and familiarity but wants to start fresh on the official **Kubernetes Gateway API** instead of legacy `Ingress`, this is F5's official successor.
  - **Clean role separation:** Platform admins manage `Gateway` (ports, TLS) while app developers manage `HTTPRoute` independently without stepping on each other.
  - **No legacy annotation clutter:** Replaces dozens of fragile annotations with structured, validated Gateway API YAMLs.
- **When to avoid it:**
  - **You still have existing Helm charts using `kind: Ingress`:** It does **not** read standard `Ingress` YAMLs at all — every existing app chart must be rewritten to `HTTPRoute`.
  - **You need mature raw TCP database routing today:** Its TCP/UDP routing and middleware ecosystem is still much newer and smaller than **Traefik v3** or **Envoy Gateway**.
  - **You need rich built-in auth/rate-limit plugins:** You will often end up writing raw `SnippetsFilter` NGINX configs compared to Traefik's built-in `Middleware`s.
- **Advantages:** Native Gateway API from day one; fast NGINX data plane; clean separation of admin (`Gateway`) vs developer (`HTTPRoute`) roles.
- **Disadvantages:** Does not support standard `Ingress`; newer ecosystem with fewer plugins/features than Traefik or Envoy Gateway.
- **Available CRDs:** *(Uses official Gateway API CRDs plus these extension CRDs)*
  - **`NginxProxy`**: Global NGINX data-plane settings (telemetry, IP family, logging, rewrite rules).
  - **`NginxGateway`**: Control-plane configuration (controller logging level, metrics).
  - **`ClientSettingsPolicy`**: Controls client connection behavior (max upload body size, keepalive timeouts).
  - **`ObservabilityPolicy`**: Configures OpenTelemetry tracing for specific routes.
  - **`UpstreamSettingsPolicy`**: Tunes how NGINX connects to backend pods (keepalive pools, DNS resolution).
  - **`SnippetsFilter`**: Injects raw custom NGINX config snippets into a route when needed.

### 5. Envoy Gateway (`gateway.envoyproxy.io/v1alpha1`)
- **What is it?** The official CNCF reference implementation of **Kubernetes Gateway API**, powered by **Envoy Proxy** (C++).
- **When / Where to use it:** Modern, large-scale Kubernetes platforms standardizing on **Gateway API** that want Envoy's speed and advanced traffic policies without installing a full Istio service mesh.
- **Why you should choose it:**
  - **Official CNCF Gateway API gold standard:** Built directly by the Envoy & CNCF community to implement **Gateway API** (`HTTPRoute`, `TLSRoute`, `TCPRoute`, `GRPCRoute`) with maximum spec compliance.
  - **Envoy C++ performance without Istio complexity:** You get Envoy's ultra-fast throughput, circuit breaking, retries, OIDC/JWT, and rate limiting **without** installing a full service mesh.
  - **Enterprise traffic policies:** Built-in `SecurityPolicy` and `BackendTrafficPolicy` CRDs cover almost every production edge requirement cleanly.
- **When to avoid it:**
  - **You have existing `kind: Ingress` Helm charts you don't want to rewrite:** Envoy Gateway is **Gateway-API-only** and ignores standard `Ingress` resources completely.
  - **You want the simplest possible footprint on small VMs:** Envoy Gateway runs a separate control-plane deployment plus managed Envoy proxy fleets, which uses more memory and moving parts than a single Traefik binary.
  - **Your team is new to Kubernetes networking:** Envoy's concepts (`BackendTrafficPolicy`, `ClientTrafficPolicy`, `SecurityPolicy`, `EnvoyProxy`) have a steeper learning curve than Traefik.
- **Advantages:** Extremely high performance & low tail latency (Envoy C++); richest official Gateway API feature set; zero service-mesh overhead.
- **Disadvantages:** No standard `Ingress` support; slightly more moving parts (control plane + Envoy fleet) than a single Traefik binary.
- **Available CRDs:** *(Uses official Gateway API CRDs plus these Envoy extension CRDs)*
  - **`EnvoyProxy`**: Customizes how Envoy proxy pods are deployed (replicas, DaemonSet vs Deployment, resources, bootstrap config).
  - **`BackendTrafficPolicy`**: Controls traffic to backends (rate limiting, retries, timeouts, circuit breaking, load-balancing algorithm, compression).
  - **`ClientTrafficPolicy`**: Controls incoming client connections (TLS settings, HTTP/2 & HTTP/3, client IP detection, buffer limits).
  - **`SecurityPolicy`**: Handles authentication & authorization (JWT, OIDC, Basic Auth, API keys, CORS, IP allow/deny, external auth).
  - **`BackendTLSPolicy`**: Configures TLS when Envoy connects to backend pods.
  - **`EnvoyPatchPolicy`**: Advanced JSON patch to modify raw Envoy xDS config directly.
  - **`EnvoyExtensionPolicy`**: Attaches WebAssembly (Wasm) plugins or Lua filters to routes.
  - **`Backend`**: Lets Envoy route to external IPs, hostnames, or Unix sockets outside Kubernetes Services.

### 6. Contour (`projectcontour.io/v1`)
- **What is it?** A lightweight CNCF Ingress & Gateway API controller powered by Envoy Proxy (originally created by VMware/Heptio).
- **When / Where to use it:** Multi-team clusters where you want Envoy performance and safe multi-tenant route delegation (`HTTPProxy`) without full service mesh complexity.
- **Why you should choose it:**
  - **Safe multi-team delegation (`HTTPProxy`):** Platform admins own the root domain (`seang.shop`) and safely delegate paths (`/shop`, `/billing`) to separate team namespaces — Team A can never accidentally break Team B's routes.
  - **Lightweight Envoy speed:** Gives you Envoy's fast C++ data plane and zero-downtime reloads with a much smaller operational footprint than Istio.
  - **Smooth migration path:** Supports standard `Ingress`, `HTTPProxy`, and `Gateway API` simultaneously.
- **When to avoid it:**
  - **You need rich API Gateway plugins out of the box:** Contour intentionally stays minimal — it does not ship built-in OAuth2/OIDC, API key management, or advanced WAF plugins (you have to build/connect an external gRPC `ExtensionService`).
  - **You need heavy Database TCP routing:** While it supports TLS passthrough, it is less convenient for multi-port raw database exposure than **Traefik** or **HAProxy**.
  - **You want the largest community momentum:** Most new Envoy-based investment in CNCF is moving toward **Envoy Gateway**.
- **Advantages:** Fast Envoy data plane; excellent multi-tenant `HTTPProxy` delegation; lightweight and stable.
- **Disadvantages:** Smaller community than Traefik/Envoy Gateway; fewer built-in auth/rate-limit plugins out of the box.
- **Available CRDs:**
  - **`HTTPProxy`**: Contour's replacement for `Ingress` supporting multi-team delegation (`include`), canary weights, retries, timeouts, and TCP passthrough.
  - **`TLSCertificateDelegation`**: Safely lets a `TLS Secret` in one namespace (like `cert-manager`) be used by `HTTPProxy` resources in other namespaces.
  - **`ExtensionService`**: Connects external gRPC services (like an external auth server) to Envoy.
  - **`ContourConfiguration` / `ContourDeployment`**: Configures Contour controller and Envoy deployment settings declaratively.

### 7. Istio (`networking.istio.io/v1`, `security.istio.io/v1`, `telemetry.istio.io/v1`)
- **What is it?** The most widely adopted Kubernetes **Service Mesh** (powered by Envoy), which also includes an Ingress/Gateway API controller.
- **When / Where to use it:** Large microservice enterprises needing **East-West** (pod-to-pod) zero-trust **mTLS**, distributed tracing, fault injection, and complex canary rollouts across hundreds of services.
- **Why you should choose it:**
  - **Automatic zero-trust mTLS everywhere:** Encrypts and authenticates **every** pod-to-pod call inside your cluster automatically — ideal for banking, healthcare, or strict compliance environments.
  - **Deep microservice traffic control & observability:** Gives you end-to-end distributed tracing, golden metrics, fault injection, and fine-grained canary rollouts across hundreds of internal microservices.
  - **Unified North-South + East-West control:** One policy model (`VirtualService`, `AuthorizationPolicy`) governs both external edge traffic and internal service-to-service traffic.
- **When to avoid it:**
  - **You only need edge ingress (external → cluster):** Installing Istio just to route web apps or databases is like buying a commercial airplane to drive to the grocery store — massive overkill.
  - **You have limited VM RAM/CPU:** Sidecar proxies (or ztunnel/waypoint proxies) + `istiod` add noticeable memory, CPU, and network debugging overhead on small 3–5 VM clusters.
  - **Small team without dedicated SREs:** Debugging broken mTLS certs, `VirtualService` vs `DestinationRule` mismatches, and Istio upgrades takes real operational expertise.
- **Advantages:** Gold-standard zero-trust mTLS; powerful traffic control (`VirtualService`, `DestinationRule`); supports `Ingress` + `Gateway API` + Ambient Mesh mode.
- **Disadvantages:** Steep learning curve; higher memory/CPU cost; overkill if you just need an edge ingress/DB proxy.
- **Available CRDs:**
  - **`Gateway`**: Configures edge load-balancer ports, hosts, and TLS certificates.
  - **`VirtualService`**: Defines HTTP/TCP routing rules (canary splits, retries, timeouts, fault injection, header rewrites).
  - **`DestinationRule`**: Defines backend subsets (e.g., `v1` vs `v2`), load-balancing policies, connection pools, circuit breaking, and mTLS.
  - **`ServiceEntry`**: Registers external services (external APIs or databases outside K8s) into the Istio mesh.
  - **`WorkloadEntry` / `WorkloadGroup`**: Registers non-Kubernetes VMs so they participate in the mesh like pods.
  - **`Sidecar`**: Limits which services a pod's Envoy sidecar needs to know about (reduces memory usage).
  - **`EnvoyFilter`**: Low-level escape hatch to customize raw Envoy proxy configuration.
  - **`PeerAuthentication`**: Enforces mTLS (`STRICT` / `PERMISSIVE`) between services.
  - **`RequestAuthentication`**: Validates end-user JWT tokens.
  - **`AuthorizationPolicy`**: Fine-grained L4/L7 access control (who can call which path/method).
  - **`Telemetry`**: Configures metrics, access logs, and distributed tracing.
  - **`WasmPlugin`**: Runs WebAssembly extensions inside Envoy proxies.

### 8. Cilium (`cilium.io/v2`)
- **What is it?** An eBPF-based Kubernetes **CNI** (cluster networking layer) that also includes a built-in Ingress Controller, Gateway API Controller, and L4 Load Balancer.
- **When / Where to use it:** Modern clusters built from scratch where you want **networking + firewall + kube-proxy replacement + Ingress/Gateway API** unified into one ultra-fast eBPF stack.
- **Why you should choose it:**
  - **Kernel-level eBPF speed:** Bypasses slow Linux `iptables` rules completely, giving you the fastest possible cluster networking and lowest latency at scale.
  - **One unified networking stack:** Replaces your CNI, `kube-proxy`, MetalLB (`CiliumLoadBalancerIPPool`), network firewall (`CiliumNetworkPolicy`), and Ingress/Gateway API controller with a single platform.
  - **Built-in Hubble visibility:** Real-time UI showing every DNS query, HTTP call, and dropped packet across your entire cluster.
- **When to avoid it:**
  - **You already have a running cluster with another CNI (Calico/Flannel):** Switching CNIs on a live cluster is risky and usually requires rebuilding the cluster from scratch.
  - **You are on older Linux kernels:** Cilium's best eBPF features require modern Linux kernels (5.10+ / 5.15+).
  - **You want your Ingress layer decoupled from cluster networking:** If you want to upgrade or swap your edge proxy independently of your cluster CNI, keep them separate (e.g., Calico + Traefik).
- **Advantages:** Blazing-fast kernel-level eBPF networking; replaces `kube-proxy`, MetalLB, and Ingress Controller in one tool; deep Hubble traffic visualization.
- **Disadvantages:** Tightly coupled to your cluster CNI (harder to swap later); requires newer Linux kernels; more complex to debug when eBPF rules block traffic.
- **Available CRDs:**
  - **`CiliumNetworkPolicy` / `CiliumClusterwideNetworkPolicy`**: eBPF-powered L3/L4/L7 firewall rules (control traffic by pod label, DNS name, HTTP path, Kafka topic, etc.).
  - **`CiliumEnvoyConfig` / `CiliumClusterwideEnvoyConfig`**: Advanced L7 Envoy routing, traffic splitting, retries, and custom filters.
  - **`CiliumLoadBalancerIPPool`**: Defines IP address pools for `LoadBalancer` Services (replaces MetalLB).
  - **`CiliumL2AnnouncementPolicy` / `CiliumBGPClusterConfig`**: Advertises Service IPs over L2 ARP or BGP.
  - **`CiliumEgressGatewayPolicy`**: Routes outbound pod traffic through specific egress gateway nodes with fixed IPs.

### 9. HAProxy Ingress (`ingress.v1.haproxy.org`)
- **What is it?** A Kubernetes Ingress Controller powered by **HAProxy** (C), famous for ultra-fast, rock-solid L4/L7 load balancing.
- **When / Where to use it:** High-throughput, latency-sensitive production workloads (e.g., high-volume HTTP/TCP traffic, financial APIs) where raw connection speed and tiny CPU/RAM usage matter most.
- **Why you should choose it:**
  - **Extreme connection efficiency:** Written in C and engineered for decades to handle hundreds of thousands of concurrent TCP/HTTP connections with very little CPU and RAM.
  - **Rock-solid L4 & L7 load balancing:** Trusted by high-traffic financial and e-commerce platforms for predictable latency and advanced health checking.
  - **Clean TCP proxying (`TCP` CRD):** Handles raw TCP routing cleanly without the overhead of a full API Gateway or service mesh.
- **When to avoid it:**
  - **You want modern Kubernetes Gateway API:** HAProxy's Gateway API support is still partial/maturing compared to **Traefik v3** or **Envoy Gateway**.
  - **You need cloud-native middlewares/plugins (OIDC, JWT, Wasm, API keys):** HAProxy focuses on pure L4/L7 proxying and lacks the rich middleware ecosystem of **Traefik**, **Kong**, or **APISIX**.
  - **Your team prefers pure Kubernetes-native UX:** Configuring advanced features often still feels like writing traditional HAProxy config snippets.
- **Advantages:** Extremely fast and memory-efficient; rock-solid TCP & HTTP load balancing; detailed HAProxy stats page.
- **Disadvantages:** Gateway API support is still maturing; fewer modern cloud-native middlewares/plugins than Traefik or Kong.
- **Available CRDs:**
  - **`Global`**: Configures HAProxy's global section (max connections, logging, SSL defaults, tuning).
  - **`Defaults`**: Configures default timeouts and retry behavior for all frontends/backends.
  - **`Backend`**: Customizes backend server settings (health checks, sticky sessions, timeouts, balance algorithm).
  - **`TCP`**: Defines raw TCP proxying rules (port → Kubernetes Service) without using ConfigMaps.
  - **`PatternFiles`**: Manages HAProxy ACL / map files declaratively.

### 10. Kong (`configuration.konghq.com/v1`)
- **What is it?** A full-featured **API Gateway** (built on NGINX/OpenResty) that also runs as a Kubernetes Ingress & Gateway API controller.
- **When / Where to use it:** Public API platforms where you need **API keys, OAuth2/OIDC, per-consumer rate limiting, request/response transformation, monetization, and developer portals**.
- **Why you should choose it:**
  - **Best-in-class API Gateway plugin ecosystem:** Attach OAuth2, JWT, API keys, per-customer rate limiting, request/response transforms, and bot detection to any route in seconds using `KongPlugin`.
  - **Built-in API consumer management:** `KongConsumer` and `KongConsumerGroup` let you manage external API partners, quotas, and credentials natively in Kubernetes.
  - **Works DB-less on Kubernetes:** Runs purely from Kubernetes CRDs without needing an external PostgreSQL database for Kong itself.
- **When to avoid it:**
  - **You only need simple app ingress or DB TCP routing:** Kong is a heavy API Gateway — using it just to route HTTP apps or PostgreSQL adds unnecessary complexity and RAM usage compared to **Traefik**.
  - **You want advanced plugins for free:** Key enterprise plugins (OIDC, OpenID Connect, advanced rate limiting, Vault secrets, Canary) are locked behind paid **Kong Enterprise**.
  - **You want minimal moving parts:** Managing `KongPlugin`, `KongConsumer`, and `KongIngress` resources is extra overhead if you don't actually need API consumer management.
- **Advantages:** Best-in-class API Gateway plugin ecosystem; supports `Ingress`, `Gateway API`, and `TCPIngress`; works DB-less in Kubernetes.
- **Disadvantages:** Heavier footprint than Traefik; many advanced enterprise plugins (OIDC, advanced rate limiting) require paid Kong Enterprise.
- **Available CRDs:**
  - **`KongPlugin` / `KongClusterPlugin`**: Attaches API Gateway plugins (rate limiting, JWT/OAuth2, API keys, CORS, request/response transformers, bot detection) to routes or services.
  - **`KongConsumer` / `KongConsumerGroup`**: Represents API users/clients and groups for authentication and per-user rate limits.
  - **`KongIngress`**: Extends standard `Ingress` with proxy timeouts, retries, and load-balancing settings.
  - **`TCPIngress`**: Routes raw TCP/TLS traffic (e.g., databases, Redis, gRPC) to Kubernetes Services.
  - **`UDPIngress`**: Routes raw UDP traffic to Kubernetes Services.
  - **`KongUpstreamPolicy`**: Configures backend health checks, circuit breaking, and load-balancing algorithms.
  - **`KongVault`**: Connects Kong to secret vaults (HashiCorp Vault, AWS Secrets Manager, GCP Secret Manager).

### 11. Apache APISIX (`apisix.apache.org/v2`)
- **What is it?** An open-source, high-performance **API Gateway** (Apache Software Foundation, built on NGINX/OpenResty) with a Kubernetes Ingress & Gateway API controller.
- **When / Where to use it:** Teams that want **Kong-level API Gateway features** (auth, rate limiting, canary, observability, Lua/Go/Python plugins) **100% open source** without paying for Enterprise tiers.
- **Why you should choose it:**
  - **Full API Gateway power, 100% open source:** Gives you 80+ built-in plugins (OIDC, JWT, rate limiting, canary, traffic split, observability) completely free — no paywall on key enterprise plugins.
  - **Ultra-fast dynamic routing:** Uses a radix-tree router with zero-downtime hot reloads, handling huge numbers of routes with minimal latency.
  - **Multi-protocol flexibility:** Supports HTTP, HTTPS, gRPC, WebSocket, TCP, and UDP from one gateway.
- **When to avoid it:**
  - **You want the simplest possible ingress controller:** APISIX is a full API Gateway with more configuration concepts (`ApisixRoute`, `ApisixUpstream`, `ApisixPluginConfig`, `ApisixConsumer`) than a lightweight proxy like **Traefik**.
  - **You don't want to manage extra state/architecture:** Older/full setups rely on `etcd` (though standalone DB-less mode now exists), adding operational overhead if you don't need 80+ API Gateway plugins.
  - **You want the broadest Western enterprise community:** Its English community and third-party ecosystem are smaller than Traefik, Envoy, or Kong.
- **Advantages:** Rich free plugin ecosystem (no paywall on key plugins); high performance; supports HTTP, TCP, UDP, and gRPC.
- **Disadvantages:** Slightly steeper setup/learning curve than Traefik; smaller Western enterprise adoption than Kong/Envoy.
- **Available CRDs:**
  - **`ApisixRoute`**: Defines HTTP, TCP, and UDP routing rules plus attached APISIX plugins.
  - **`ApisixUpstream`**: Configures backend load balancing, retries, timeouts, health checks, and mTLS.
  - **`ApisixTls`**: Maps TLS certificate Secrets to hostnames (SNI).
  - **`ApisixConsumer`**: Defines API clients with credentials (key-auth, JWT, basic-auth, HMAC).
  - **`ApisixPluginConfig`**: Reusable bundle of plugins shared across multiple `ApisixRoute`s.
  - **`ApisixGlobalRule`**: Runs a plugin (like global logging or IP blocking) on every incoming request.
  - **`ApisixClusterConfig`**: Cluster-wide controller & observability settings (Prometheus, SkyWalking).

### 12. Emissary-ingress / Ambassador (`getambassador.io/v3alpha1`)
- **What is it?** A CNCF **API Gateway & Ingress Controller** built on Envoy Proxy, focused on developer self-service.
- **When / Where to use it:** Microservice teams that want Envoy speed plus easy declarative `Mapping` CRDs and pluggable external Auth/RateLimit services.
- **Why you should choose it:**
  - **Developer self-service (`Mapping` CRD):** App developers can easily publish their own microservice routes, canary weights, and CORS rules right alongside their Deployment YAML.
  - **Pluggable custom Auth & Rate Limiting:** Built-in `AuthService` and `RateLimitService` CRDs make it straightforward to plug in your own custom auth/quota microservice.
  - **Envoy-powered performance:** Strong native support for gRPC, WebSockets, and HTTP/2.
- **When to avoid it:**
  - **You are starting a new Envoy-based Gateway API cluster:** CNCF ecosystem momentum has shifted strongly toward **Envoy Gateway**, which is cleaner and vendor-neutral.
  - **You want advanced security features for free:** SSO/OIDC, WAF, and the Developer Portal require upgrading to paid commercial **Ambassador Edge Stack**.
  - **You want minimal CRDs:** Having to manage `Listener`, `Host`, `Mapping`, and `TLSContext` separately can feel verbose compared to Traefik or Gateway API.
- **Advantages:** Powered by Envoy; clean `Mapping` model for microservices; built-in external auth/rate-limit hooks.
- **Disadvantages:** Many advanced features (SSO, WAF, Developer Portal) are gated behind commercial Ambassador Edge Stack; momentum has shifted toward Envoy Gateway.
- **Available CRDs:**
  - **`Listener`**: Configures which ports and protocols (HTTP, HTTPS, TCP) Emissary listens on.
  - **`Host`**: Binds a domain name and TLS certificate to a `Listener`.
  - **`Mapping`**: Maps HTTP URLs/prefixes/headers to backend Kubernetes Services (supports canary weights, rewrites, CORS).
  - **`TCPMapping`**: Maps raw TCP ports / TLS SNI hostnames to backend Services.
  - **`TLSContext`**: Advanced TLS settings (mTLS, minimum TLS version, cipher suites).
  - **`AuthService` / `RateLimitService` / `LogService`**: Plugs in external authentication, rate-limiting, or access-logging microservices.
  - **`Module`**: Global Emissary configuration overrides.

### 13. GCP GCLB / GKE Gateway (`networking.gke.io/v1`)
- **What is it?** Google Cloud's managed Ingress & Gateway API controller that automatically provisions real **Google Cloud Load Balancers** outside your cluster.
- **When / Where to use it:** Production **GKE** clusters where you have cloud budget and want Google's global Anycast IPs, **Cloud Armor (WAF/DDoS)**, and **Cloud CDN** integrated natively.
- **Why you should choose it:**
  - **Global Google Anycast edge:** Users enter Google's private fiber network at the edge closest to them (lowest global latency) before reaching your GKE cluster.
  - **Zero in-cluster proxy maintenance:** Google manages, scales, and patches the load balancers outside your cluster — no proxy pods consuming your node CPU/RAM.
  - **Turnkey Google Cloud security:** One-line integration with **Cloud Armor (WAF/DDoS)**, **Cloud CDN**, **Identity-Aware Proxy (IAP)**, and Google-managed SSL certificates.
- **When to avoid it:**
  - **Self-managed VMs (non-GKE) or multi-cloud clusters:** It is built specifically for **GKE** and locks you into Google Cloud's proprietary Load Balancer APIs.
  - **Cost-sensitive projects (\$0 LB budget):** Every GCP Load Balancer + forwarding rule + data processing adds recurring monthly cloud bills (unlike self-hosted Traefik on VMs).
  - **You need instant config updates:** Changes to GCP Load Balancers take 1–3 minutes to propagate globally, whereas in-cluster proxies like **Traefik** update in milliseconds.
- **Advantages:** Global Anycast performance; native Cloud Armor WAF & Cloud CDN; fully managed by Google.
- **Disadvantages:** Paid per Load Balancer; GCP vendor lock-in; slow config propagation (1–3 minutes per change); primarily designed for GKE.
- **Available CRDs:**
  - **`ManagedCertificate`**: Automatically provisions Google-managed SSL certificates for your domains.
  - **`FrontendConfig`**: Configures HTTP→HTTPS redirects, SSL policies, and TLS settings on the GCP Load Balancer.
  - **`BackendConfig`** *(Ingress)* / **`GCPBackendPolicy`** *(Gateway API)*: Configures Cloud Armor (WAF), Cloud CDN, IAP, session affinity, health checks, and timeouts.
  - **`GCPGatewayPolicy`**: Configures SSL policies and regional/global settings on GKE Gateways.
  - **`HealthCheckPolicy`**: Customizes GCP Load Balancer health checks for Gateway API backends.

### 14. AWS Load Balancer Controller (`elbv2.k8s.aws/v1beta1`)
- **What is it?** AWS's official Kubernetes controller that provisions **AWS Application Load Balancers (ALB)** for `Ingress` and **Network Load Balancers (NLB)** for `LoadBalancer` Services.
- **When / Where to use it:** **EKS** (or AWS-hosted Kubernetes) clusters that want native AWS ACM TLS certificates, AWS WAF, Cognito auth, and direct Pod-IP routing.
- **Why you should choose it:**
  - **Deep native AWS integration:** Seamless support for free **AWS ACM** TLS certificates, **AWS WAF**, **AWS Shield (DDoS)**, and Cognito authentication.
  - **Direct Pod-IP routing (`ip` target mode):** Traffic flows straight from the AWS ALB/NLB to your Pod IP without extra `NodePort` hops across nodes.
  - **Fully managed AWS scaling:** AWS automatically scales the ALB/NLB during sudden traffic spikes with zero proxy tuning inside EKS.
- **When to avoid it:**
  - **Outside AWS (e.g., GCP VMs, bare metal, on-prem):** It only works on AWS infrastructure.
  - **You have many apps and want to keep costs low:** Each ALB/NLB incurs monthly hourly + LCU charges (unless you carefully share one ALB via `IngressGroup`).
  - **You want standard Kubernetes Gateway API:** AWS Load Balancer Controller does not implement Gateway API natively (AWS uses a separate VPC Lattice controller).
- **Advantages:** Native AWS security & ACM certs; fully managed scaling; high reliability.
- **Disadvantages:** AWS-only lock-in; monthly ALB/NLB + LCU costs; no built-in Gateway API (AWS uses separate VPC Lattice controller).
- **Available CRDs:**
  - **`TargetGroupBinding`**: Connects an existing AWS ALB/NLB Target Group directly to a Kubernetes `Service`.
  - **`IngressClassParams`**: Configures shared AWS ALB settings (`internet-facing` vs `internal`, IP type, security groups, tags).

### 15. Azure AGIC (Application Gateway Ingress Controller)
- **What is it?** Microsoft Azure's controller that connects AKS directly to **Azure Application Gateway** (L7 Load Balancer + WAF).
- **When / Where to use it:** **AKS** clusters in enterprise Azure environments that mandate Azure WAF, Azure Private Link, and centralized Azure networking.
- **Why you should choose it:**
  - **Direct Pod routing (no extra hop):** Connects Azure Application Gateway directly to AKS Pod IPs on Azure CNI, removing the need for an in-cluster proxy layer.
  - **Enterprise Azure compliance:** Native integration with **Azure WAF**, **Azure Key Vault** (for TLS certs), and **Azure Private Link** required by many corporate Azure security teams.
  - **Centralized Azure networking:** Lets cloud network teams manage edge security in Azure Portal/ARM while Kubernetes manages backend routes.
- **When to avoid it:**
  - **Outside Azure (GCP, AWS, bare metal):** Strictly Azure/AKS only.
  - **High-churn clusters or tight budgets:** Azure Application Gateway is relatively expensive per month and slow to reconcile when many `Ingress` rules change frequently.
  - **You want Gateway API:** AGIC does not support Gateway API (Microsoft recommends migrating to **Application Gateway for Containers** instead).
- **Advantages:** Native Azure WAF & Key Vault integration; managed by Azure.
- **Disadvantages:** Azure-only lock-in; high monthly cost; slow reconciliation when many Ingress rules change; no Gateway API (Microsoft is moving toward **Application Gateway for Containers**).
- **Available CRDs:**
  - Uses standard Kubernetes `Ingress` with `appgw.ingress.kubernetes.io/...` annotations.
  - **`AzureIngressProhibitedTarget`** *(optional)*: Tells AGIC to ignore specific hostnames/paths so they can be managed manually in Azure Portal.

---

### Note: Official Kubernetes Built-in Ingress Resources *(Not a controller & not CRDs — built into Kubernetes)*
> Unlike Gateway API, standard Ingress resources are **built into Kubernetes** (`networking.k8s.io/v1`) out of the box (no CRD installation required) and are shared across all Ingress-compatible controllers from #1–#15 (**Traefik v3, `ingress-nginx`, NGINX Ingress, Contour, Istio, Cilium, HAProxy, Kong, APISIX, Emissary, GCP GCLB, AWS ALB, Azure AGIC**).

- **`Ingress`**: Defines HTTP/HTTPS routing rules (host, path, TLS Secret, and target Kubernetes `Service`).
- **`IngressClass`**: Registers which controller (e.g., `traefik`, `nginx`) handles `Ingress` resources whose `spec.ingressClassName` matches it.

---

### Note: Official Kubernetes Gateway API CRDs *(Not a controller — shared across all Gateway API controllers)*
> These CRDs belong to the official Kubernetes Gateway API specification (`gateway.networking.k8s.io`), **not** to any single controller. They are shared across all Gateway API-compatible controllers from #1–#15 (**Traefik v3, NGINX Gateway Fabric, Envoy Gateway, Contour, Istio, Cilium, HAProxy, Kong, APISIX, Emissary, GKE Gateway**).
- **`GatewayClass`**: Names which controller (e.g., `traefik`, `envoy-gateway`, `nginx`) manages a class of Gateways.
- **`Gateway`**: Represents the edge proxy instance, its listening ports, and TLS certificates.
- **`HTTPRoute`**: Routes HTTP/HTTPS traffic (hosts, paths, headers, canary weights, redirects).
- **`TLSRoute`**: Routes TLS traffic by SNI hostname without decrypting (TLS passthrough).
- **`TCPRoute`**: Routes raw TCP traffic by port to backend Services.
- **`UDPRoute`**: Routes raw UDP traffic by port to backend Services.
- **`GRPCRoute`**: Routes gRPC traffic by service name and method name.
- **`ReferenceGrant`**: Safely allows a Route in one namespace to forward traffic to a Service or TLS Secret in another namespace.
