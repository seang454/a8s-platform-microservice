# Microservice Communication Types Guide

## Quick Comparison Table

| Category | Type | Direction / Style | Data Format | Best Used For |
| :--- | :--- | :--- | :--- | :--- |
| **Synchronous** | **REST / HTTP** | Request → Reply | JSON (Text) | Browser ↔ Backend CRUD, simple Service ↔ Service |
| **Synchronous** | **gRPC** | Request → Reply & Streaming | Protobuf (Binary) | High-speed Service ↔ Service, Agent ↔ Backend tunnels |
| **Synchronous** | **GraphQL** | Query → Exact Fields | JSON (Text) | Complex Frontend / Mobile dashboards (BFF) |
| **Real-Time** | **WebSocket** | Two-way persistent pipe | JSON / Binary | Browser ↔ Backend (notifications, chat, web terminal) |
| **Real-Time** | **SSE** | One-way stream (Server → Browser) | Text stream | AI text streaming, live CI/CD build logs |
| **Asynchronous** | **Message Brokers** | Fire-and-forget (Pub/Sub) | JSON / Avro / Bytes | CQRS sync, Sagas, audit logs, emails (`Kafka`, `RabbitMQ`) |

---

## Detailed Breakdown

### 1. REST / HTTP (`@HttpExchange`, `RestClient`, `WebClient`)
* **What is it?** Standard Request → Response over HTTP using human-readable JSON (`GET`, `POST`, `PUT`, `DELETE`).
* **When & Where to use:**
  * **Where:** Between **Browser/Mobile ↔ API Gateway** (`gateway-server`), and between **Service ↔ Service** (e.g., `pipeline-service` → `account-service`, `admin-bff` → microservices).
  * **When:** Standard CRUD actions (login, create workspace, list clusters, update settings) and public APIs.
* **Advantages:**
  * Universal — works everywhere (browsers, mobile apps, curl, Postman, every language).
  * Human-readable JSON makes debugging and testing very easy.
  * Built-in HTTP caching, status codes, and great Spring Boot tooling (`@HttpExchange`).
* **Disadvantages:**
  * Slower and larger payloads than binary Protobuf (JSON text parsing overhead).
  * Not ideal for real-time server-push or streaming without polling.
  * Can cause over-fetching (returning 30 fields when UI only needs 2) or under-fetching.
* **Avoid using in:**
  * Continuous real-time updates (don't poll REST every 1 second — use WebSocket or SSE).
  * Heavy multi-stream agent tunnels across firewalls (use gRPC).
  * Long-running background workflows where the caller shouldn't wait (use Kafka).
* **Ecosystem:** Spring Web / WebFlux, `@HttpExchange` (`HttpServiceProxyFactory`), `RestClient`, `WebClient`, OpenFeign, OpenAPI / Swagger, Postman.

---

### 2. gRPC
* **What is it?** High-speed binary RPC protocol using **Protobuf** (`.proto` contracts) over **HTTP/2**, supporting unary calls and streaming.
* **4 gRPC Call Types:**
  1. **Unary:** 1 request → 1 response *(a normal "one-to-one" call, just like REST or a regular Java method — e.g., `GetClusterRequest(id)` → `ClusterResponse`)*
  2. **Server Streaming:** 1 request → stream of many responses *(e.g., live pod logs)*
  3. **Client Streaming:** stream of many requests → 1 response *(e.g., uploading file chunks/metrics)*
  4. **Bidirectional Streaming:** stream of many requests ↔ stream of many responses *(e.g., `a8s-agent` ↔ `a8s-cluster` tunnel)*
* **When & Where to use:**
  * **Where:** Strictly **Backend ↔ Backend** or **In-Cluster Agent ↔ Control Plane** (e.g., `a8s-agent` ↔ `a8s-cluster:9091`, or high-throughput internal calls like `orchestrator` ↔ `cluster`).
  * **When:** High-traffic microservice calls, low-latency internal APIs, polyglot services, and persistent agent tunnels.
  * **What "Polyglot" means:** Multiple programming languages in one system (e.g., `a8s-cluster` in **Java**, an AI service in **Python**, an agent/CLI in **Go**, a BFF in **TypeScript**). With gRPC, you write **one `.proto` file**, and `protoc` auto-generates matching client/server code for Java, Python, Go, Rust, etc. so every language talks using the exact same contract.
* **Advantages:**
  * Very fast and lightweight (compact binary Protobuf instead of text JSON).
  * HTTP/2 multiplexing — hundreds of parallel requests/streams share 1 TCP connection cleanly.
  * Strict `.proto` contract auto-generates client and server code with zero manual DTO drift.
  * Native support for unary, client-streaming, server-streaming, and bidirectional streaming.
* **Disadvantages:**
  * Not human-readable on the wire (harder to inspect than JSON without gRPC tools).
  * Requires `.proto` build setup and HTTP/2 end-to-end (some older proxies/Quick Tunnels need `h2c` config).
  * Browsers cannot call raw gRPC directly without a `gRPC-Web` / Envoy proxy.
* **Avoid using in:**
  * **Direct Browser/Frontend ↔ Backend** calls (use REST, GraphQL, WebSocket, or SSE).
  * Simple public third-party APIs where external users expect standard REST + JSON.
* **Ecosystem:** `io.grpc` (`grpc-netty`, `grpc-protobuf`), Spring gRPC, `protoc`, Envoy Proxy, Buf, Postman gRPC.

---

### 3. GraphQL
* **What is it?** A query language over HTTP where the client asks for **only the exact JSON fields it needs** in a single request.
* **When & Where to use:**
  * **Where:** Between **Frontend / Mobile App ↔ BFF (Backend-for-Frontend)** or an API aggregation layer.
  * **When:** Complex UI dashboards that combine data from many services/tables in one screen, or mobile apps saving bandwidth.
* **Advantages:**
  * Eliminates over-fetching and under-fetching — 1 request returns the exact shape the UI wants.
  * Strongly typed schema gives frontend developers auto-complete and clear API docs.
  * Great for aggregating multiple microservices behind a single BFF endpoint.
* **Disadvantages:**
  * Harder to HTTP-cache than REST `GET` endpoints.
  * Risk of heavy nested queries (N+1 database query problem) if resolvers aren't optimized with DataLoaders.
  * Overkill for simple CRUD microservices.
* **Avoid using in:**
  * **Internal Service ↔ Service** communication (use REST `@HttpExchange` or gRPC).
  * File uploads/downloads or simple 1-to-1 CRUD APIs.
* **Ecosystem:** Spring for GraphQL, Netflix DGS, Apollo Client/Server, GraphiQL.

---

### 4. WebSocket
* **What is it?** A persistent, **two-way** real-time connection (`ws://` / `wss://`) upgraded from HTTP.
* **When & Where to use:**
  * **Where:** Between **Browser/Frontend ↔ Backend** (e.g., React/Next.js ↔ `a8s-notification-service` or `a8s-terminal-console-service`).
  * **When:** Live notifications, interactive web terminals (`kubectl exec` via `xterm.js`), live chat, collaborative editing, real-time dashboards.
* **Advantages:**
  * Native in every web browser (`new WebSocket(...)`) with very low latency.
  * True full-duplex (two-way): both client and server can push messages anytime.
* **Disadvantages:**
  * Stateful connections consume server memory and require sticky sessions or Redis/broker fan-out when scaling to multiple backend pods.
  * No built-in auto-reconnect or message retry guarantees (you must implement heartbeat/reconnect).
  * Can be tricky through strict corporate proxies compared to standard HTTP.
* **Avoid using in:**
  * Normal CRUD / form submissions (use REST).
  * One-way server-to-browser text streams like AI responses or build logs (SSE is simpler).
  * High-scale server-to-server / agent-to-server tunnels (gRPC is cleaner and multiplexed).
* **Ecosystem:** Spring WebSocket (`TextWebSocketHandler`), STOMP / SockJS, Socket.IO, native browser `WebSocket`, `xterm.js`.

---

### 5. SSE (Server-Sent Events)
* **What is it?** A **one-way** live stream (**Server → Browser**) over plain HTTP (`Content-Type: text/event-stream`).
* **When & Where to use:**
  * **Where:** Between **Backend → Browser/Frontend** over standard HTTP/HTTPS.
  * **When:** AI Copilot token-by-token streaming (`a8s-ai-copilot-service`), live CI/CD build logs, cluster bootstrap logs, live status/progress bars.
* **Advantages:**
  * Very simple — works over standard HTTP/HTTPS with no WebSocket protocol upgrade.
  * Native browser `EventSource` API includes **automatic reconnection** out of the box.
  * Friendly with regular HTTP proxies, gateways, and CDNs.
* **Disadvantages:**
  * **One-way only** (Server → Client); client cannot stream data back over the same connection.
  * Primarily text/UTF-8 only (not for binary payloads).
  * Over HTTP/1.1, browsers limit max concurrent connections per domain (~6 tabs).
* **Avoid using in:**
  * Interactive two-way features like chat rooms or `kubectl exec` terminals (use WebSocket).
  * Binary streaming or service-to-service communication (use gRPC or Kafka).
* **Ecosystem:** Spring `SseEmitter` / WebFlux `Flux<ServerSentEvent>`, native browser `EventSource` API.

---

### 6. Message Brokers (`Kafka`, `RabbitMQ`, `NATS`)
* **What is it?** **Asynchronous** event-driven messaging: Producer publishes an event to a topic/queue and moves on; Consumers process it independently later.
* **When & Where to use:**
  * **Where:** Between **Backend Services** (`a8s-cluster` / `a8s-dbaas` / `a8s-workspace` → **Kafka** → `notification-service` / `audit-service` / `query-service`).
  * **When:** CQRS Command → Query synchronization, Saga workflows, audit logging, email/notification fan-out, and buffering traffic spikes.
* **Advantages:**
  * **Loose coupling:** Producer doesn't care if `notification-service` or `audit-service` is temporarily down or slow.
  * **High durability & replayability:** Kafka stores events on disk so consumers can retry or replay missed events.
  * **Easy fan-out:** One published event can trigger many independent services at once.
* **Disadvantages:**
  * **Eventual consistency:** Data is not updated instantaneously across services (slight delay).
  * Harder to debug and trace end-to-end compared to synchronous REST/gRPC calls.
  * Requires running and maintaining broker infrastructure (Kafka/Zookeeper/KRaft or RabbitMQ) plus Dead Letter Queue handling.
* **Avoid using in:**
  * Immediate user-facing queries or validations where the user needs an instant yes/no response (e.g., login, checking if a name is valid — use REST or gRPC).
  * Direct Browser ↔ Backend communication (browsers don't connect directly to Kafka).
* **Ecosystem:** Apache Kafka, Spring Kafka, Spring Cloud Stream, RabbitMQ, NATS, Axon Framework, Debezium (CDC).

---

## Golden Rule of Thumb
* **Browser → Backend (normal actions):** REST (`HTTP`) or GraphQL
* **Browser ↔ Backend (real-time):** WebSocket (2-way) or SSE (1-way)
* **Service ↔ Service (instant reply):** `@HttpExchange` (REST) or **gRPC**
* **Service → Many Services (async events):** **Kafka** / RabbitMQ
