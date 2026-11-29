# A8S Platform: Reactive vs. Imperative (JPA) Architectural Guide

This guide establishes the official architectural standards for the **A8S Multi-Module Cloud Platform**. It details where to apply **Pure Reactive (WebFlux + Netty)**, **CQRS Hybrid (WebFlux + R2DBC + Liquibase)**, and **Enterprise Imperative (Spring MVC + JPA + Java 21 Virtual Threads)** across all 23 microservices and their internal Hexagonal submodules.

---

## 1. High-Level Architectural Classification

```mermaid
flowchart TD
    Clients["Clients (Next.js User Portal :3000 / Next.js Admin Dashboard :3001 / CLI)"]

    subgraph Tier1["1. Pure Reactive Edge & BFF Layer (Spring WebFlux + Netty)"]
        Gateway["gateway-server (Port: 9999)<br/>• Non-blocking routing<br/>• Reactive Redis Rate Limiting"]
        FrontBFF["front-bff (Port: 9990)<br/>• OAuth2 Token Relay<br/>• Reverse Proxy to Next.js :3000"]
        AdminBFF["admin-bff (Port: 9991)<br/>• OAuth2 Token Relay<br/>• Reverse Proxy to Admin Next.js :3001"]
    end

    subgraph Tier2["2. Microservices Core Layer (Hybrid CQRS Architecture)"]
        direction TB

        subgraph CQRSRead["CQRS Query Services (Reactive WebFlux + R2DBC)"]
            WSQuery["a8s-workspace-query-main (Port: 20262)<br/>• Non-blocking read projections<br/>• High read concurrency (50k+ req/sec)"]
            DBQuery["a8s-dbaas-query-main (Port: 20264)<br/>• Non-blocking database status polling"]
        end

        subgraph CQRSWrite["Command & Business Domain Services (Spring MVC + JPA + Virtual Threads)"]
            Cluster["a8s-cluster-main (Port: 20260) - Cluster Lifecycle & Helm"]
            WSCommand["a8s-workspace-command-main (Port: 20261) - Workspace Aggregates"]
            DBCommand["a8s-dbaas-command-main (Port: 20263) - DBaaS Provisioning"]
            Billing["a8s-billing-main (Port: 20270) - Stripe & Financial Ledger"]
            Orchestrator["a8s-orchestrator-main (Port: 20266) - CI/CD GitOps"]
            OtherSvcs["DevTools & Operational Services (:20265 - :20276)"]
        end

        subgraph InfraServices["Identity & Foundation Services (Spring MVC / Servlet)"]
            IAM["iam-service (Port: 9090)<br/>• Spring Authorization Server<br/>• PostgreSQL db_a8s_iam"]
            Eureka["eurekaserver (Port: 8761)"]
            Config["configserver (Port: 8888)"]
        end
    end

    Clients --> FrontBFF
    Clients --> AdminBFF
    Clients --> Gateway
    FrontBFF --> Gateway
    AdminBFF --> Gateway
    Gateway --> CQRSRead
    Gateway --> CQRSWrite
    Gateway --> IAM
```

---

## 2. Complete 23 Microservices Architecture Matrix

| # | Service Name | Port | Architecture Category | Runtime Stack | Database & Storage | Architectural Justification |
| :---: | :--- | :---: | :--- | :--- | :--- | :--- |
| **1** | **`gateway-server`** | `9999` | **Pure Reactive** | Spring Cloud Gateway WebFlux, Netty | Reactive Redis (`:6379`) | **High Concurrency Edge Routing:** Handles thousands of concurrent HTTP connections and token verifications without thread starvation. |
| **2** | **`front-bff`** | `9990` | **Pure Reactive** | Spring WebFlux, Reactive OAuth2 Client | In-Memory WebSession | **User Token Handler:** Converts browser session cookies to `Bearer <JWT>` tokens and proxies Next.js User Portal (`:3000`). |
| **3** | **`admin-bff`** | `9991` | **Pure Reactive** | Spring WebFlux, Reactive OAuth2 Client | In-Memory WebSession | **Admin Token Handler:** Manages admin sessions and proxies Next.js Admin Dashboard (`:3001`). |
| **4** | **`workspace-query-main`** | `20262` | **CQRS Reactive Read** | Spring WebFlux, Spring Data R2DBC | PostgreSQL `db_a8s_workspace` (`:16851`) | **High-Scale Read Node:** Serves non-blocking workspace lists and status queries. Liquibase runs at startup via JDBC; R2DBC runs at runtime. |
| **5** | **`dbaas-query-main`** | `20264` | **CQRS Reactive Read** | Spring WebFlux, Spring Data R2DBC | PostgreSQL `db_a8s_dbaas` (`:16851`) | **High-Scale Read Node:** Serves high-frequency telemetry and status queries for provisioned databases. |
| **6** | **`iam-service`** | `9090` | **Imperative (JPA)** | Spring MVC, Spring Authorization Server | PostgreSQL `db_a8s_iam` (`:16852`) | **OAuth2 / OIDC Server:** Spring Authorization Server specification requires the Servlet API (Tomcat). Enforces strict ACID credentials. |
| **7** | **`eurekaserver`** | `8761` | **Imperative** | Spring MVC, Tomcat, Netflix Eureka | In-Memory Registry | **Service Discovery Engine:** Built strictly on the Servlet API. |
| **8** | **`configserver`** | `8888` | **Imperative** | Spring MVC, Tomcat, Spring Cloud Config | Git / Local Filesystem | **Configuration Delivery:** Synchronous delivery of YAML properties to booting microservices. |
| **9** | **`a8s-cluster-main`** | `20260` | **Imperative (JPA)** | Spring MVC + JPA + Virtual Threads | PostgreSQL `db_a8s_cluster` (`:16851`) | **BYOK Cluster Provisioner:** Controls long-running cluster state machines and calls blocking Kubernetes/Helm SDKs. |
| **10** | **`workspace-command-main`**| `20261` | **Imperative (JPA)** | Spring MVC + JPA + Virtual Threads | PostgreSQL `db_a8s_workspace` (`:16851`), Kafka | **CQRS Command Node:** Enforces workspace quota invariants, tenant isolation, and transactional event publishing to Kafka. |
| **11** | **`dbaas-command-main`** | `20263` | **Imperative (JPA)** | Spring MVC + JPA + Virtual Threads | PostgreSQL `db_a8s_dbaas` (`:16851`), Kafka | **CQRS Command Node:** Allocates database clusters, generates credentials in Vault, and publishes provisioning events. |
| **12** | **`git-main`** | `20265` | **Imperative (JPA)** | Spring MVC + JPA + Virtual Threads | PostgreSQL `db_a8s_git` (`:16851`) | **Webhook Ingestion:** Parses GitHub/GitLab webhook payloads and synchronizes Git repositories. |
| **13** | **`orchestrator-main`** | `20266` | **Imperative (JPA)** | Spring MVC + JPA + Virtual Threads | PostgreSQL `db_a8s_orchestrator` (`:16851`), Kafka | **GitOps & CI/CD Engine:** Orchestrates build pipelines and deployment rollouts. |
| **14** | **`secret-main`** | `20267` | **Imperative (JPA)** | Spring MVC + Vault SDK + Virtual Threads | PostgreSQL `db_a8s_secret` (`:16851`), Vault (`:8200`) | **Secret Store:** Interacts with HashiCorp Vault's blocking HTTP API for encryption and token management. |
| **15** | **`dns-main`** | `20268` | **Imperative (JPA)** | Spring MVC + JPA + Virtual Threads | PostgreSQL `db_a8s_dns` (`:16851`), Cloudflare SDK | **DNS & Ingress Manager:** Manages external DNS records and ingress hosts. |
| **16** | **`terminal-main`** | `20269` | **Imperative** | Spring MVC + WebSocket + K8s Exec | MongoDB `a8s_terminal_db` (`:27017`) | **Web Terminal:** Bridges browser WebSocket connections to Kubernetes container TTY streams. |
| **17** | **`billing-main`** | `20270` | **Imperative (JPA)** | Spring MVC + JPA + Virtual Threads | PostgreSQL `db_a8s_billing` (`:16851`), Stripe SDK | **Financial Ledger:** High-value billing, invoice generation, and Stripe webhooks requiring strict ACID isolation. |
| **18** | **`audit-main`** | `20271` | **Imperative** | Spring MVC + Spring Data MongoDB | MongoDB `a8s_audit_db` (`:27017`) | **Audit Trail:** Append-only security audit log storage. |
| **19** | **`notification-main`** | `20272` | **Imperative** | Spring MVC + Mail/SMS + Kafka | PostgreSQL `db_a8s_notification` (`:16851`) | **Notification Dispatcher:** Dispatches emails, SMS alerts, and WebSocket notifications. |
| **20** | **`backup-main`** | `20273` | **Imperative (JPA)** | Spring MVC + JPA + AWS S3 SDK | PostgreSQL `db_a8s_backup` (`:16851`), Debezium CDC | **Backup & Restore:** Coordinates scheduled database backups and CDC replication streams. |
| **21** | **`security-main`** | `20274` | **Imperative** | Spring MVC + Spring Data MongoDB | MongoDB `a8s_security_db` (`:27017`) | **Security Scanner:** Executes Trivy image scans and stores vulnerability reports. |
| **22** | **`monitoring-main`** | `20275` | **Imperative** | Spring MVC + Prometheus Client | Prometheus / PostgreSQL `db_a8s_monitoring` | **Metrics Engine:** Aggregates health metrics and system performance data. |
| **23** | **`ai-main`** | `20276` | **Imperative** | Spring MVC + Spring AI | MongoDB `a8s_ai_db` (`:27017`) | **AI Copilot:** Processes cluster diagnostics and chat conversations. |

---

## 3. Canonical Hexagonal Architecture Submodule Rules

In services using Hexagonal Architecture (e.g. `a8s-cluster`, `a8s-workspace`, `a8s-dbaas`), each internal submodule has strict dependency boundaries:

```text
a8s-workspace/
├── workspace-command-service/
│   ├── workspace-command-domain/
│   │   ├── workspace-command-domain-core/          <-- 1. PURE JAVA (NO FRAMEWORKS)
│   │   └── workspace-command-application-service/  <-- 2. APPLICATION USE CASES & PORTS
│   ├── workspace-command-dataaccess/               <-- 3. JPA REPOSITORY ADAPTER
│   ├── workspace-command-message/                  <-- 4. KAFKA PRODUCER ADAPTER
│   ├── workspace-command-application/              <-- 5. SPRING MVC REST CONTROLLERS
│   └── workspace-command-main/                     <-- 6. BOOTSTRAP MAIN APPLICATION
│
└── workspace-query-service/
    ├── workspace-query-domain/                     <-- 1. PURE READ MODELS
    ├── workspace-query-application/                <-- 2. QUERY HANDLERS
    ├── workspace-query-dataaccess/                 <-- 3. R2DBC REPOSITORY ADAPTER
    └── workspace-query-main/                       <-- 4. WEBFLUX BOOTSTRAP MAIN
```

### Module Boundary Checklist:
1. **`domain-core` (Zero Frameworks):**
   * ❌ **FORBIDDEN:** Spring annotations (`@Component`, `@Autowired`), JPA annotations (`@Entity`, `@Table`), Reactive types (`Mono`, `Flux`).
   * ✅ **ALLOWED:** Plain Java records, classes, enums, pure domain exceptions, value objects, and domain events.
2. **`application-service` (Use Cases & Ports):**
   * Declares Inbound Ports (interfaces called by controllers) and Outbound Ports (interfaces implemented by `dataaccess` or `message`).
3. **`dataaccess` (Database Adapter):**
   * **If Command side:** Implements outbound ports using **Spring Data JPA** (`JpaRepository`, `@Entity`, Hibernate).
   * **If Query side:** Implements outbound ports using **Spring Data R2DBC** (`R2dbcRepository`, `@Table`, `Persistable<ID>`).
4. **`api` / `application` (REST Adapter):**
   * **If Command side:** Implements `@RestController` using **Spring MVC** returning DTOs or `ResponseEntity<T>`.
   * **If Query side:** Implements `@RestController` using **Spring WebFlux** returning `Mono<T>` or `Flux<T>`.

---

## 4. The CQRS Query Pattern: R2DBC + Liquibase + WebFlux

In high-throughput CQRS query services (`workspace-query`, `dbaas-query`), we apply the **Liquibase Startup + R2DBC Runtime** pattern:

```yaml
# application.yml for CQRS Query Services
server:
  port: 20262

spring:
  application:
    name: workspace-query-main

  # 1. JDBC + Liquibase (USED ONLY DURING 2-SECOND BOOTSTRAP)
  datasource:
    driver-class-name: org.postgresql.Driver
    url: jdbc:postgresql://100.105.135.56:16851/db_a8s_workspace
    username: itpusr
    password: itp@168
  liquibase:
    enabled: true
    change-log: classpath:db/changelog/db.changelog-master.yaml

  # 2. R2DBC (USED FOR ALL LIVE CLIENT HTTP REQUESTS)
  r2dbc:
    url: r2dbc:postgresql://100.105.135.56:16851/db_a8s_workspace
    username: itpusr
    password: itp@168

  # 3. Disable Hibernate DDL interference
  jpa:
    hibernate:
      ddl-auto: none
```

---

## 5. Why Liquibase is ALWAYS Required Alongside Reactive Databases (R2DBC)

A common point of confusion is: *"Why do we need Liquibase if we are writing a Reactive application?"*

### 5.1 The Core Technical Reason: R2DBC CANNOT Create Tables
* In standard non-reactive Spring Boot, Hibernate has a built-in schema generator (`ddl-auto: update` or `create`).
* **Spring Data R2DBC has NO feature to generate or alter database tables.** R2DBC only reads and writes rows via non-blocking sockets.
* If you run a Reactive service without a schema migration tool, the application will crash immediately on startup with:
  ```text
  org.postgresql.util.PSQLException: ERROR: relation "workspaces" does not exist
  ```
* **Liquibase acts as the automated builder at startup:** It connects via standard JDBC for 2 seconds, verifies the `DATABASECHANGELOG` tracking table, creates/migrates any missing tables and indexes, and closes its connection. Then R2DBC takes over for all live traffic!

### 5.2 Reactive (R2DBC) vs. Imperative (JPA) Liquibase Comparison:

| Database Technology | Can it create tables by itself? | Is Liquibase Required? | Role in Production |
| :--- | :---: | :---: | :--- |
| **Reactive (R2DBC)** | ❌ **NO (Zero DDL engine)** | **STRICTLY MANDATORY** | **Without Liquibase, tables cannot be created.** Prevents developers from having to manually run SQL scripts before starting the service. |
| **Non-Reactive (JPA / Hibernate)** | ⚠️ **YES (via `ddl-auto`)** | **STRONGLY RECOMMENDED** | Replaces dangerous `ddl-auto: update` with safe, version-controlled changelogs that support rollbacks and team collaboration. |

### 5.3 What Liquibase Adds in a CQRS Query Service:
In `src/main/resources/db/changelog/ddl/`:
1. **Denormalized Read Projection Tables:** Flat tables designed specifically to match frontend UI views without expensive SQL `JOIN`s:
   ```sql
   CREATE TABLE workspaces (
       workspace_id    UUID PRIMARY KEY,
       tenant_id       UUID NOT NULL,
       workspace_name  VARCHAR(255) NOT NULL,
       status          VARCHAR(50),
       cluster_id      UUID,
       cluster_name    VARCHAR(255),
       owner_email     VARCHAR(255),
       total_databases INT DEFAULT 0,
       created_at      TIMESTAMP WITH TIME ZONE,
       updated_at      TIMESTAMP WITH TIME ZONE
   );
   ```
2. **Covering Indexes:** High-speed B-Tree indexes on search filter columns (`tenant_id`, `status`, `owner_email`).
3. **Kafka Event Tracking Table (`token_entry`):** Stores the consumer offset so the Query service remembers where it stopped processing events if it restarts:
   ```sql
   CREATE TABLE token_entry (
       processor_name VARCHAR(255) NOT NULL,
       segment        INTEGER NOT NULL,
       token          BYTEA,
       timestamp      VARCHAR(255),
       owner          VARCHAR(255),
       PRIMARY KEY (processor_name, segment)
   );
   ```

---

## 6. Modern Scalability: Java 21 Virtual Threads for Command Services

For the 18 Command and Business microservices, there is **no need** to write complex reactive `Mono`/`Flux` code to handle heavy traffic. 

By enabling **Java 21 Virtual Threads (Project Loom)** in `application.yml`:

```yaml
spring:
  threads:
    virtual:
      enabled: true
```

### Key Advantages:
1. **Clean Code:** Standard `try/catch`, line-by-line debugging with breakpoints, and standard `@Transactional` rollbacks.
2. **Massive Concurrency:** Tomcat spawns lightweight virtual threads (~few KB each) instead of heavy OS threads (~1MB each), allowing standard JPA microservices to handle **tens of thousands of concurrent requests**.
3. **SDK Compatibility:** Blocking SDKs (Kubernetes, Helm, Vault, Stripe) run safely on virtual threads without starving operating system CPU cores.

---

## 7. Golden Rules Summary

| Goal | Approved Technology | Prohibited Alternative |
| :--- | :--- | :--- |
| **Edge Routing & BFF Token Relay** | `Spring WebFlux + Netty` | `Spring MVC / Blocking Tomcat` |
| **CQRS High-Volume Read APIs** | `WebFlux + Spring Data R2DBC` | `Blocking JDBC loops` |
| **Database Migrations** | `Liquibase + JDBC DataSource` | `R2DBC (Unsupported by Liquibase)` |
| **Transactional Commands & Aggregates** | `Spring MVC + JPA + Virtual Threads` | `R2DBC (Lacks full ORM / cascades)` |
| **Identity / OAuth2 Server** | `Spring Authorization Server (Servlet)` | `WebFlux (Unsupported by Spring Auth Server)` |
