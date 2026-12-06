package co.istad.cluster.application.rest;

import co.istad.cluster.application.agent.AgentSessionRegistry;
import co.istad.cluster.application.agent.AgentWebSocketHandler;
import co.istad.cluster.application.agent.ClusterHealthAgentService;
import co.istad.cluster.application.config.AgentProperties;
import co.istad.cluster.application.dto.AgentClusterResponse;
import co.istad.cluster.application.dto.AgentStatusResponse;
import co.istad.cluster.application.dto.ClusterResponse;
import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.domain.enums.ClusterEnvironment;
import co.istad.cluster.domain.enums.ClusterProvider;
import co.istad.cluster.domain.enums.StorageProvider;
import co.istad.cluster.service.dto.ArgoCdAgentStatusInfo;
import co.istad.cluster.service.port.input.CreateClusterUseCase;
import co.istad.cluster.service.port.input.DeleteClusterUseCase;
import co.istad.cluster.service.port.input.GetClusterUseCase;
import co.istad.cluster.service.port.output.ClusterBootstrapPort;
import co.istad.cluster.service.port.output.ClusterRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/clusters")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminClusterController {

    private final CreateClusterUseCase createClusterUseCase;
    private final GetClusterUseCase getClusterUseCase;
    private final DeleteClusterUseCase deleteClusterUseCase;
    private final AgentProperties agentProperties;
    private final AgentSessionRegistry agentSessionRegistry;
    private final AgentWebSocketHandler agentWebSocketHandler;
    private final ClusterHealthAgentService clusterHealthAgentService;
    private final ClusterRepositoryPort clusterRepositoryPort;

    @Autowired(required = false)
    private ClusterBootstrapPort clusterBootstrapPort;

    public record CreateManagedClusterRequest(
            String name,
            ClusterProvider provider,
            ClusterEnvironment environment,
            String defaultIngressDomain,
            StorageProvider storageProvider,
            String planTierTag
    ) {}

    public record UpdateManagedClusterRequest(
            String planTierTag,
            String name,
            ClusterEnvironment environment
    ) {}

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> listAllClusters(
            @RequestParam(value = "ownershipType", required = false) String ownershipType,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "sort", required = false, defaultValue = "createdAt,desc") String sort,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size
    ) {
        Comparator<ClusterAggregate> comparator = "name,asc".equalsIgnoreCase(sort)
                ? Comparator.comparing(c -> c.getName() != null ? c.getName().toLowerCase() : "")
                : "name,desc".equalsIgnoreCase(sort)
                ? Comparator.comparing((ClusterAggregate c) -> c.getName() != null ? c.getName().toLowerCase() : "").reversed()
                : "createdAt,asc".equalsIgnoreCase(sort)
                ? Comparator.comparing(ClusterAggregate::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                : Comparator.comparing(ClusterAggregate::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));

        List<ClusterAggregate> filtered = getClusterUseCase.getAllClusters().stream()
                .filter(c -> ownershipType == null || ownershipType.isBlank()
                        || ownershipType.equalsIgnoreCase(c.getOwnershipType() != null ? c.getOwnershipType() : "BYOC"))
                .filter(c -> status == null || status.isBlank()
                        || (c.getStatus() != null && status.equalsIgnoreCase(c.getStatus().name())))
                .sorted(comparator)
                .toList();

        int total = filtered.size();
        List<ClusterAggregate> sliced = (page != null && size != null && page >= 0 && size > 0)
                ? filtered.stream().skip((long) page * size).limit(size).toList()
                : filtered;

        List<Map<String, Object>> result = sliced.stream()
                .map(c -> {
                    ClusterResponse base = ClusterResponse.from(c);
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", base.id());
                    item.put("workspaceId", base.workspaceId());
                    item.put("name", base.name());
                    item.put("provider", base.provider());
                    item.put("status", base.status());
                    item.put("environment", base.environment());
                    item.put("apiServerEndpoint", base.apiServerEndpoint());
                    item.put("defaultIngressDomain", base.defaultIngressDomain());
                    item.put("storageProvider", base.storageProvider());
                    item.put("connectionMode", base.connectionMode());
                    item.put("ownershipType", base.ownershipType());
                    item.put("planTierTag", base.planTierTag());
                    item.put("argocdAgentStatus", base.argocdAgentStatus());
                    item.put("agentConnected", agentSessionRegistry.isConnected(c.getId()));
                    item.put("createdAt", c.getCreatedAt());
                    return item;
                })
                .toList();
        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(total))
                .body(result);
    }

    @PostMapping
    public ResponseEntity<AgentClusterResponse> createManagedCluster(@RequestBody CreateManagedClusterRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        CreateClusterUseCase.CreateAgentClusterCommand command = new CreateClusterUseCase.CreateAgentClusterCommand(
                null,
                request.name().trim(),
                request.provider() != null ? request.provider() : ClusterProvider.K3S,
                request.environment() != null ? request.environment() : ClusterEnvironment.PRODUCTION,
                request.defaultIngressDomain(),
                request.storageProvider() != null ? request.storageProvider() : StorageProvider.LOCAL_STORAGE
        );
        ClusterAggregate aggregate = createClusterUseCase.createManagedAgentCluster(command);
        aggregate.setPlanTierTag(normalizePlanTierTag(request.planTierTag()));
        aggregate = clusterRepositoryPort.save(aggregate);
        String baseUrl = agentProperties.getPublicBaseUrl().replaceAll("/+$", "");
        String manifestUrl = baseUrl + "/api/v1/clusters/install-agent.yaml?token=" + aggregate.getAgentToken();
        String installCommand = "kubectl apply -f \"" + manifestUrl + "\"";

        return ResponseEntity.status(HttpStatus.CREATED).body(new AgentClusterResponse(
                aggregate.getId(),
                aggregate.getWorkspaceId(),
                aggregate.getName(),
                aggregate.getProvider() != null ? aggregate.getProvider().name() : null,
                aggregate.getStatus() != null ? aggregate.getStatus().name() : null,
                aggregate.getEnvironment() != null ? aggregate.getEnvironment().name() : null,
                aggregate.getDefaultIngressDomain(),
                aggregate.getStorageProvider() != null ? aggregate.getStorageProvider().name() : null,
                aggregate.getConnectionMode(),
                "MANAGED",
                aggregate.getAgentToken(),
                installCommand,
                manifestUrl
        ));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateCluster(
            @PathVariable UUID id,
            @RequestBody UpdateManagedClusterRequest request
    ) {
        return getClusterUseCase.getClusterById(id)
                .map(cluster -> {
                    if (request != null && request.planTierTag() != null && !request.planTierTag().isBlank()) {
                        cluster.setPlanTierTag(normalizePlanTierTag(request.planTierTag()));
                    }
                    if (request != null && request.name() != null && !request.name().isBlank()) {
                        cluster.setName(request.name().trim());
                    }
                    if (request != null && request.environment() != null) {
                        cluster.setEnvironment(request.environment());
                    }
                    ClusterAggregate saved = clusterRepositoryPort.save(cluster);
                    ClusterResponse base = ClusterResponse.from(saved);
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", base.id());
                    item.put("name", base.name());
                    item.put("ownershipType", base.ownershipType());
                    item.put("planTierTag", base.planTierTag());
                    item.put("environment", base.environment());
                    item.put("status", base.status());
                    return ResponseEntity.ok(item);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    private String normalizePlanTierTag(String raw) {
        if (raw == null || raw.isBlank()) return "ALL";
        return switch (raw.trim().toUpperCase()) {
            case "SHARED", "FREE", "FREE_EDU" -> "SHARED";
            case "PAID", "PRO", "PROD" -> "PAID";
            case "SELL", "DEDICATED", "FOR_SALE" -> "SELL";
            default -> "ALL";
        };
    }

    @GetMapping("/{id}/health")
    public ResponseEntity<ClusterHealthAgentService.ClusterHealthResponse> getClusterHealth(@PathVariable UUID id) {
        return getClusterUseCase.getClusterById(id)
                .map(cluster -> ResponseEntity.ok(clusterHealthAgentService.fetchClusterHealth(cluster.getId())))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/agent-status")
    public ResponseEntity<AgentStatusResponse> getAgentStatus(@PathVariable UUID id) {
        return getClusterUseCase.getClusterById(id)
                .map(cluster -> ResponseEntity.ok(new AgentStatusResponse(
                        cluster.getId(),
                        cluster.getName(),
                        cluster.getStatus() != null ? cluster.getStatus().name() : "UNKNOWN",
                        agentSessionRegistry.isConnected(cluster.getId()),
                        cluster.getApiServerEndpoint(),
                        cluster.getDefaultIngressDomain(),
                        agentSessionRegistry.getLogs(cluster.getId())
                )))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/bootstrap")
    public ResponseEntity<AgentStatusResponse> startBootstrap(@PathVariable UUID id) {
        return getClusterUseCase.getClusterById(id)
                .map(cluster -> {
                    boolean dispatched = agentWebSocketHandler.triggerBootstrap(id);
                    return ResponseEntity.status(dispatched ? HttpStatus.ACCEPTED : HttpStatus.CONFLICT)
                            .body(new AgentStatusResponse(
                                    cluster.getId(),
                                    cluster.getName(),
                                    dispatched ? "BOOTSTRAPPING" : (cluster.getStatus() != null ? cluster.getStatus().name() : "UNKNOWN"),
                                    dispatched,
                                    cluster.getApiServerEndpoint(),
                                    cluster.getDefaultIngressDomain(),
                                    agentSessionRegistry.getLogs(cluster.getId())
                            ));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/argocd-agent/connect")
    public ResponseEntity<?> connectArgoCdAgent(@PathVariable UUID id) {
        if (clusterBootstrapPort == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("message", "Cluster bootstrap adapter is not configured."));
        }
        return getClusterUseCase.getClusterById(id)
                .map(cluster -> {
                    ArgoCdAgentStatusInfo info = clusterBootstrapPort.connectArgoCdAgent(cluster);
                    cluster.setArgocdAgentStatus(info.status());
                    if ("CONNECTED".equals(info.status()) || "CONNECTING".equals(info.status())) {
                        cluster.setArgocdAgentConnectedAt(java.time.Instant.now());
                    }
                    clusterRepositoryPort.save(cluster);
                    return ResponseEntity.ok((Object) info);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/kubernetes")
    public ResponseEntity<List<Map<String, Object>>> listKubernetesClusterAliases() {
        List<ClusterAggregate> all = getClusterUseCase.getAllClusters();
        List<Map<String, Object>> nodes = new java.util.ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            ClusterAggregate c = all.get(i);
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("nodeName", c.getName());
            node.put("clusterId", c.getId().toString());
            node.put("mode", "MANAGED".equalsIgnoreCase(c.getOwnershipType()) ? "A8S_MANAGED" : "CLIENT_BYOC");
            node.put("context", "cluster-" + c.getId());
            node.put("kubeconfigPath", "a8s-agent://" + c.getName());
            node.put("isDefault", i == 0 || "MANAGED".equalsIgnoreCase(c.getOwnershipType()));
            nodes.add(node);
        }
        return ResponseEntity.ok(nodes);
    }

    @GetMapping("/kubernetes/{alias}/health")
    public ResponseEntity<ClusterHealthAgentService.ClusterHealthResponse> getKubernetesAliasHealth(
            @PathVariable String alias
    ) {
        return resolveClusterByAlias(alias)
                .map(c -> ResponseEntity.ok(clusterHealthAgentService.fetchClusterHealth(c.getId())))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/kubernetes/{alias}/quotas")
    public ResponseEntity<List<Map<String, Object>>> getKubernetesAliasQuotas(@PathVariable String alias) {
        return resolveClusterByAlias(alias)
                .map(c -> {
                    if (!agentSessionRegistry.isConnected(c.getId())) {
                        return ResponseEntity.ok(List.<Map<String, Object>>of());
                    }
                    var resp = agentSessionRegistry.sendApiRequest(c.getId(), "GET", "/api/v1/resourcequotas", null, "application/json");
                    if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                        return ResponseEntity.ok(List.<Map<String, Object>>of());
                    }
                    try {
                        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                        var items = mapper.readTree(resp.body()).path("items");
                        List<Map<String, Object>> quotas = new java.util.ArrayList<>();
                        if (items.isArray()) {
                            for (var item : items) {
                                Map<String, Object> q = new LinkedHashMap<>();
                                q.put("namespace", item.path("metadata").path("namespace").asText(""));
                                q.put("name", item.path("metadata").path("name").asText(""));
                                q.put("hard", mapper.convertValue(item.path("status").path("hard"), Map.class));
                                q.put("used", mapper.convertValue(item.path("status").path("used"), Map.class));
                                quotas.add(q);
                            }
                        }
                        return ResponseEntity.ok(quotas);
                    } catch (Exception ex) {
                        return ResponseEntity.ok(List.<Map<String, Object>>of());
                    }
                })
                .orElse(ResponseEntity.notFound().build());
    }

    private java.util.Optional<ClusterAggregate> resolveClusterByAlias(String alias) {
        try {
            UUID id = UUID.fromString(alias);
            var byId = getClusterUseCase.getClusterById(id);
            if (byId.isPresent()) return byId;
        } catch (IllegalArgumentException ignored) {
            // Match by name below
        }
        return getClusterUseCase.getAllClusters().stream()
                .filter(c -> alias.equalsIgnoreCase(c.getName()))
                .findFirst();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCluster(@PathVariable UUID id) {
        deleteClusterUseCase.deleteCluster(id);
        return ResponseEntity.noContent().build();
    }
}
