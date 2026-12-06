# A8S Platform Unified Configuration Repository (`config-repo`)

All 21 Spring Boot microservices load their configuration from this single folder via **`spring-cloud/configserver`** (`http://localhost:8888`).

## How It Works
- `application.yml` (at root) — shared defaults loaded by **every** service.
- `<service-name>/<service-name>.yml` — base config for that service (e.g., `a8s-cluster/a8s-cluster.yml`, `dbaas-command/dbaas-command.yml`).
- `<service-name>/<service-name>-dev.yml` or `<service-name>/<service-name>-prod.yml` — optional profile overrides inside the same service folder.

```text
config-repo/
├── application.yml
├── a8s-cluster/
│   ├── a8s-cluster.yml
│   ├── a8s-cluster-dev.yml      # optional
│   └── a8s-cluster-prod.yml     # optional
├── dbaas-command/
│   └── dbaas-command.yml
└── gateway-server/
    └── gateway-server.yml
```

## Standalone Services (Not Managed Here)
- `spring-cloud/configserver` (this is the Config Server itself — port `8888`)
- `spring-cloud/eurekaserver` (Service Registry — port `8761`)
- `core-services/a8s-agent` (runs inside remote private Kubernetes clusters)

## Startup Order (Local Dev)
1. Start **`ConfigserverApplication`** (`port 8888`) first.
2. Start **`EurekaserverApplication`** (`port 8761`).
3. Start **`GatewayServerApplication`** (`port 9999`) and any core/dev-tools/operational services.

## Verify Live Config
Open any service's resolved config in your browser or curl:
```text
http://localhost:8888/a8s-cluster/dev
http://localhost:8888/dbaas-command/dev
http://localhost:8888/gateway-server/default
```

## Production / Kubernetes (Git Mode)
Push this `config-repo/` folder to a Git repository and start `configserver` with:
```bash
CONFIG_SERVER_PROFILE=git
CONFIG_GIT_URI=https://github.com/seang454/a8s-config-repo.git
```
