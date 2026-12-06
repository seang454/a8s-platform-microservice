# A8S Platform — Enterprise Blockchain Integration Guide (100% Free)

> Guide covering **which A8S microservices genuinely benefit from Blockchain**, how **`a8s-audit-service`** works across the platform, and how to implement **Tamper-Proof On-Chain Audit Log Anchoring** on Ethereum Sepolia Testnet at **\$0 cost**.

---

## 1. Which Services in `a8s-platform` Should Use Blockchain?

### #1 Best Choice (Start Here): **`a8s-audit-service`** (Port `20271`)
- **Feature:** **Tamper-Proof On-Chain Audit Log Anchoring**
- **Why it fits best:** Audit logs (`CLUSTER_IMPORTED`, `DATABASE_DEPLOYED`, `PLAN_UPGRADED`, `USER_LOGIN`) must be provably untampered for enterprise compliance. Anchoring only the **SHA-256 hash** of audit records on Ethereum Sepolia lets anyone click **Verify On-Chain ✓** to prove MongoDB (`a8s_audit_db`) was never altered — **zero private data goes on-chain** and **\$0 cost**.

### #2 Strong Fit: **`a8s-security-scanner`** (Port `20274`)
- **Feature:** **Verifiable Container Security Attestation**
- **Why:** When a Docker image passes Trivy scanning (`PASSED`), anchor `(imageDigest + scanReportHash)` on-chain so deployment pipelines or customers can cryptographically prove an image passed security checks before running in Kubernetes.

### #3 Optional Fit: **`a8s-billing-service`** (Port `20270`)
- **Feature:** **Verifiable Invoice Receipts** (or optional USDC/ETH testnet checkout alongside Bakong KHQR).

### Services That Should **NOT** Use Blockchain
- **`a8s-secret-manager`** *(secrets must be private & rotatable — never on-chain)*
- **`a8s-cluster`**, **`a8s-dbaas`**, **`a8s-workspace`**, **`a8s-monitoring-metrics`**, **`a8s-terminal-console`**, **`a8s-dns-ingress`**, **`a8s-notification`**, **`a8s-ai-copilot`** — these need millisecond speed, privacy, and normal CRUD.

---

## 2. How `a8s-audit-service` Works Across the Platform

`a8s-audit-service` is the platform's **"Black Box" / Security Activity Recorder** — recording `userUuid`, `userEmail`, `workspaceId`, `action`, `resourceType`, `resourceId`, `clientIp`, `detailsJson`, `success`, and `timestamp`.

It receives audit events from **2 entry points**:
1. **Kafka (Automatic across all core services):** `PlatformAuditKafkaListener` automatically consumes all 5 core platform Kafka topics without slowing down other services:
   - `WORKSPACE_EVENTS`
   - `CLUSTER_EVENTS`
   - `DBAAS_EVENTS`
   - `ORCHESTRATOR_EVENTS`
   - `BILLING_EVENTS`
   Each event is recorded via `RecordAuditLogUseCase` → Axon `CommandGateway` → MongoDB Event Store (`domainevents`) → `@EventHandler` (`AuditLogProjection`) → MongoDB (`a8s_audit_db`).
2. **REST API (`/api/v1/audit-logs/**` via `gateway-server`):** `AuditLogController` serves UI/Admin audit queries (`GET`) and optional direct `POST` for non-Kafka security events (like login attempts).

---

## 3. On-Chain Audit Log Anchoring Architecture (\$0 Cost)

```mermaid
flowchart LR
    Services["All Core Services\n(Workspace, Cluster, DBaaS,\nOrchestrator, Billing)"] -->|"Kafka Topics"| Listener["PlatformAuditKafkaListener\n(a8s-audit-service)"]
    Listener --> UseCase["RecordAuditLogUseCase\n(Axon CommandGateway)"]
    UseCase --> Mongo[("MongoDB\na8s_audit_db")]
    UseCase -->|"SHA-256(auditRecord)"| Port["BlockchainAnchorPort\n(Hexagonal Output Port)"]
    Port --> Adapter["EthereumAuditAnchorAdapter\n(Web3j + Free Alchemy/Infura RPC)"]
    Adapter -->|"anchor(bytes32 hash) -> txHash"| Chain["Ethereum Sepolia Testnet\n(AuditAnchor.sol)"]

    UI["Admin / Workspace UI"] -->|"GET /api/v1/audit-logs/{id}/verify"| Verify["Recompute SHA-256 from MongoDB\n& Compare vs On-Chain Hash"]
    Verify --> Mongo
    Verify --> Chain
    Verify -->|"Match -> VERIFIED ✓ + Etherscan link\nMismatch -> TAMPERED ✗"| UI
```

---

## 4. Reference Solidity Smart Contract (`AuditAnchor.sol`)

Deploy for free using **Remix IDE** (`https://remix.ethereum.org`) + **MetaMask** + **Ethereum Sepolia Testnet**:

```solidity
// SPDX-License-Identifier: MIT
pragma solidity ^0.8.24;

contract AuditAnchor {
    address public immutable owner;
    mapping(bytes32 => uint256) public anchoredAt;

    event AuditAnchored(bytes32 indexed recordHash, uint256 timestamp);

    constructor() {
        owner = msg.sender;
    }

    function anchor(bytes32 recordHash) external {
        require(msg.sender == owner, "Only platform anchor wallet");
        require(anchoredAt[recordHash] == 0, "Already anchored");
        anchoredAt[recordHash] = block.timestamp;
        emit AuditAnchored(recordHash, block.timestamp);
    }

    function verify(bytes32 recordHash) external view returns (bool exists, uint256 timestamp) {
        timestamp = anchoredAt[recordHash];
        exists = timestamp > 0;
    }
}
```

### Free Tools Required
- **Wallet:** MetaMask (free browser extension)
- **Testnet ETH:** Free Sepolia Faucet (e.g., Alchemy Sepolia Faucet / Google Cloud Web3 Faucet)
- **IDE:** Remix IDE (`https://remix.ethereum.org`)
- **RPC API:** Free Alchemy or Infura Sepolia RPC endpoint (`https://eth-sepolia.g.alchemy.com/v2/<api_key>`)
- **Java Client:** `org.web3j:core` inside `a8s-audit-service` (behind `BlockchainAnchorPort`)
- **Explorer:** `https://sepolia.etherscan.io/tx/<txHash>`

---

## 5. Step-by-Step Blockchain Learning Roadmap (Optional)
1. **Phase 1 — Foundations:** Anders Brownworth Blockchain Demo (`andersbrownworth.com/blockchain`), mini Java SHA-256 blockchain, MetaMask + Sepolia test transaction.
2. **Phase 2 — Smart Contracts & DApps:** Solidity + Foundry (**Cyfrin Updraft** `updraft.cyfrin.io`), Next.js + `viem`/`wagmi`, Spring Boot + `Web3j`.
3. **Phase 3 — Enterprise Blockchains:** Hyperledger Fabric (Java Chaincode) or Hyperledger Iroha 2 (the blockchain engine behind Cambodia's **Bakong**).
4. **Phase 4 — Security & Portfolio:** **Ethernaut** (`ethernaut.openzeppelin.com`) + ship **On-Chain Audit Log Verification** inside A8S!
