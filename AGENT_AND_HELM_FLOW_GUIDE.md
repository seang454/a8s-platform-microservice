# A8S Agent & Helm Flow Guide

## 1. Architecture Overview (Why `a8s-agent`?)

`a8s-platform` supports **two connection modes** for managing Kubernetes clusters:

1. **Agent Mode (`AGENT` — Recommended for Production):**
   * The `a8s-agent` pod runs inside the target Kubernetes cluster and opens an **outbound** connection to `a8s-cluster`.
   * Port `6443` (the Kubernetes API server) stays **100% private** — no firewall ports need to be opened on the cluster.
   * **Primary Transport:** **gRPC Bidirectional Streaming** (`a8s-cluster:9091`) via `AgentTunnelService.Connect` when `A8S_GRPC_TARGET` is configured.
   * **Fallback Transport:** **WebSocket** (`wss://.../api/v1/agent/connect`) when `A8S_GRPC_TARGET` is empty.

2. **Direct Kubeconfig Mode (`KUBECONFIG` — For Local Dev / Same-VPC):**
   * Used when `a8s-cluster` can reach the cluster's `6443` API endpoint directly using the stored `kubeconfigEncrypted`.

---

## 2. How Kubernetes API Calls Work Over the Agent Tunnel

Every Fabric8 `KubernetesClient` operation in `a8s-cluster` (creating namespaces, Deployments, Services, CRDs, ConfigMaps, Secrets, Traefik, database operators, Alloy, Prometheus) uses the **Kubernetes REST API** (not `kubectl`):

```text
Fabric8 KubernetesClient (a8s-cluster)
   │  Standard K8s API call (e.g. POST /api/v1/namespaces)
   ▼
AgentProxyHttpClientFactory
   │  Intercepts HTTP call instead of dialing port 6443
   ▼
AgentSessionRegistry (gRPC stream / WebSocket)
   │  Sends K8sApiRequest (with unique requestId)
   ▼
a8s-agent (Inside Kubernetes Cluster)
   │  AgentCommandExecutor reads pod's ServiceAccount token
   ▼
https://kubernetes.default.svc (kube-apiserver)
   │  Returns statusCode + JSON body
   ▼
K8sApiResponse (matching requestId) ──► Completes CompletableFuture ──► Fabric8
```

---

## 3. Why `helm` Runs Inside `a8s-agent` (`HELM_COMMAND`)

### The Problem with Running `helm` on the Backend
* Running the `helm` CLI on the `a8s-cluster` backend over a WAN/Cloudflare tunnel forces Helm to fire ~30 parallel `/apis/...` discovery requests, download `/openapi/v2` (~4 MB), and upload a ~1.5 MB release Secret (`sh.helm.release.v1.longhorn.v1`) through the tunnel — causing `kube-apiserver` to hit its `32s` timeout (`post secrets`).

### The Solution: In-Cluster `helm` Execution
* `core-services/a8s-agent/Dockerfile` installs `helm` inside the agent container (`apk add --no-cache helm`).
* When `a8s-cluster` deploys or uninstalls Longhorn in Agent mode, it sends a structured **`HELM_COMMAND`** (`INSTALL` / `UNINSTALL` with `releaseName`, `namespace`, `repoName`, `repoUrl`, `chart`, `version`, `timeout`) over the gRPC/WebSocket tunnel.
* `AgentCommandExecutor` runs `helm` **locally inside the cluster** against `https://kubernetes.default.svc` using the pod's `ServiceAccount` (`a8s-agent-cluster-admin`), then returns `HELM_COMMAND_RESULT`.
* **Where installed resources live:** All Longhorn pods, `StorageClass`, and Helm release Secrets (`sh.helm.release.v1.longhorn.v1`) are stored in **Kubernetes (`etcd` / `longhorn-system`)**, not inside the `a8s-agent` container — so restarting `a8s-agent` never affects installed Helm releases.

---

## 4. Cluster Deletion & Teardown Flow

When deleting a cluster (`ClusterApplicationServiceImpl.deleteCluster`):
1. Removes the cluster record from the `a8s-cluster` database immediately.
2. Runs asynchronous teardown in a virtual thread:
   * Unregisters the cluster from Argo CD.
   * Calls `Fabric8ClusterBootstrapAdapter.teardownBootstrappedResources(cluster)`:
     * Deletes namespaces: `databases`, `cnpg-system`, `monitoring`, `cert-manager`.
     * Runs `teardownStorage` (sets Longhorn `deleting-confirmation-flag=true`, dispatches `HELM_COMMAND UNINSTALL` via `a8s-agent` in Agent mode, deletes `longhorn-system`, `StorageClass`, `CSIDriver`, or `local-path-storage`).
     * Deletes `traefik` `IngressClass`, operator/monitoring `ClusterRoles` & `ClusterRoleBindings`, and CNPG webhook configurations.
     * Deletes `a8s-system` (removing `a8s-agent`, Traefik, Alloy, Prometheus, and identity secrets) and revokes `a8s-agent` RBAC.
   * **Note:** CRDs (`CustomResourceDefinitions`) are intentionally retained cluster-wide to avoid discovery cache thrashing and accidental data loss.

---

## 5. Key Files in `a8s-platform`

* **Protobuf Contract:** `core-services/a8s-cluster/a8s-cluster-api/src/main/proto/agent_tunnel.proto`
* **gRPC Server & Session Registry (`a8s-cluster`):**
  * `core-services/a8s-cluster/a8s-cluster-application/src/main/java/co/istad/cluster/application/agent/AgentGrpcTunnelService.java`
  * `core-services/a8s-cluster/a8s-cluster-application/src/main/java/co/istad/cluster/application/agent/AgentGrpcServerLifecycle.java`
  * `core-services/a8s-cluster/a8s-cluster-application/src/main/java/co/istad/cluster/application/agent/AgentSessionRegistry.java`
  * `core-services/a8s-cluster/a8s-cluster-application/src/main/java/co/istad/cluster/application/agent/AgentManifestRenderer.java`
* **Cluster Bootstrap & Teardown:**
  * `core-services/a8s-cluster/a8s-cluster-infrastructure-helm/src/main/java/co/istad/cluster/infrastructure/helm/adapter/Fabric8ClusterBootstrapAdapter.java`
* **In-Cluster Agent (`a8s-agent`):**
  * `core-services/a8s-agent/Dockerfile`
  * `core-services/a8s-agent/src/main/java/co/istad/agent/grpc/AgentGrpcClientRunner.java`
  * `core-services/a8s-agent/src/main/java/co/istad/agent/ws/AgentWebSocketRunner.java`
  * `core-services/a8s-agent/src/main/java/co/istad/agent/service/AgentCommandExecutor.java`
