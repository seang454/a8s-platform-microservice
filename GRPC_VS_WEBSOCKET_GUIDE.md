# gRPC vs. WebSocket Guide

## Quick Comparison

| Feature | **gRPC** | **WebSocket** |
| :--- | :--- | :--- |
| **Data Format** | Binary (**Protobuf** — small & very fast) | Text (**JSON**) or binary frames |
| **Protocol** | **HTTP/2** (multiplexes many streams on 1 connection) | Upgraded **HTTP/1.1** (1 raw message pipe) |
| **Browser Support** | Poor (needs a `gRPC-Web` proxy) | **Native** in every browser (`new WebSocket()`) |
| **Contract** | Strict `.proto` schema (auto-generates code) | Flexible / untyped (you define JSON yourself) |
| **Best For** | **Service ↔ Service** & **Agent ↔ Backend** | **Browser/Frontend ↔ Backend** |

---

## Where to Use WebSocket

Use WebSocket whenever a **web browser (React / Next.js / mobile web)** needs real-time updates:

* Live notifications (`a8s-notification-service`)
* Chat apps, live dashboards, real-time deployment logs in the browser
* Browser-based web terminal (`xterm.js` ↔ backend)

---

## Where to Use gRPC

Use gRPC for **backend-to-backend** or **agent-to-backend** communication (no browser involved):

* **Microservice ↔ Microservice** calls (`a8s-orchestrator` → `a8s-cluster`, `a8s-dbaas` → `a8s-cluster`)
* **In-cluster Agent ↔ Control Plane** at large scale (`a8s-agent` ↔ `a8s-cluster`)
* High-throughput internal streaming (metrics, log shipping, multi-stream `exec`/`watch` tunnels)

---

## Simple Rule of Thumb

* **Browser involved?** → **WebSocket**
* **Server-to-Server / Agent-to-Server at scale?** → **gRPC**

---

## Gateway, Tunnel & Load Balancer Architecture (When & Where to Use)

### 1. Spring Cloud Gateway (`gateway-server`)
* **Where:** In front of your **REST & WebSocket** microservices (`a8s-cluster` HTTP, `a8s-dbaas`, `a8s-workspace`, `a8s-notification-service`).
* **When to use:** For **user/browser HTTP requests** — JWT authentication, rate limiting, CORS, and routing `/api/v1/...` to backend services.

### 2. Cloudflare Tunnel (`cloudflared`)
* **Where:** Between your **local laptop / private server** and the **public internet**.
* **When to use:** Whenever your backend has **no public static IP** (like your dev laptop) or you want to expose `api.seang.shop` (HTTP) and `agent-grpc.seang.shop` (`h2c://` gRPC) safely with free HTTPS and DDoS protection.

### 3. Layer-4 (L4) Load Balancer *(e.g., AWS NLB, HAProxy TCP)*
* **Where:** In front of **public cloud servers / VMs** when you need raw TCP/gRPC forwarding.
* **When to use:** When you deploy `a8s-cluster` to a cloud provider (AWS/GCP) and want ultra-fast passthrough for **gRPC port `9091`** without opening or inspecting the HTTP/2 packets.

### 4. Envoy (HTTP/2 Layer-7 Load Balancer / Proxy)
* **Where:** At the **edge of a Kubernetes cluster** (or inside a service mesh like Istio).
* **When to use:** When you deploy `a8s-platform` itself **inside Kubernetes at large scale** and want **one** unified proxy that handles **REST, WebSocket, AND gRPC (HTTP/2)** together.

### Simple Summary
* **On your laptop / single server:** `Cloudflare Tunnel` → `gateway-server` (REST/WS) + `a8s-cluster:9091` (gRPC)
* **On cloud VMs / Kubernetes at scale:** `Envoy` or `L4 Load Balancer` → `gateway-server` (REST/WS) + `a8s-cluster:9091` (gRPC)
