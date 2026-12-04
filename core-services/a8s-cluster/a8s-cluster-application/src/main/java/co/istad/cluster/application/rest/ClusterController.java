package co.istad.cluster.application.rest;

import co.istad.cluster.application.agent.AgentManifestRenderer;
import co.istad.cluster.application.agent.AgentSessionRegistry;
import co.istad.cluster.application.agent.AgentWebSocketHandler;
import co.istad.cluster.application.config.AgentProperties;
import co.istad.cluster.application.dto.AgentClusterResponse;
import co.istad.cluster.application.dto.AgentStatusResponse;
import co.istad.cluster.application.dto.ClusterResponse;
import co.istad.cluster.application.dto.CreateAgentClusterRequest;
import co.istad.cluster.application.dto.CreateClusterRequest;
import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.service.dto.ClusterCompatibilityReport;
import co.istad.cluster.service.dto.LonghornPortForwardInfo;
import co.istad.cluster.service.port.input.CreateClusterUseCase;
import co.istad.cluster.service.port.input.DeleteClusterUseCase;
import co.istad.cluster.service.port.input.GetClusterUseCase;
import co.istad.cluster.service.port.input.RebootstrapClusterUseCase;
import co.istad.cluster.service.port.output.ClusterBootstrapPort;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping({"/api/v1/clusters", "/api/v1/cluster-deployments"})
@RequiredArgsConstructor
public class ClusterController {

    private final CreateClusterUseCase createClusterUseCase;
    private final GetClusterUseCase getClusterUseCase;
    private final RebootstrapClusterUseCase rebootstrapClusterUseCase;
    private final DeleteClusterUseCase deleteClusterUseCase;
    private final AgentProperties agentProperties;
    private final AgentSessionRegistry agentSessionRegistry;
    private final AgentWebSocketHandler agentWebSocketHandler;

    @Autowired(required = false)
    private ClusterBootstrapPort clusterBootstrapPort;

    @GetMapping
    public ResponseEntity<List<ClusterResponse>> getAllClusters() {
        List<ClusterResponse> responses = getClusterUseCase.getAllClusters()
                .stream()
                .map(ClusterResponse::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @PostMapping
    public ResponseEntity<ClusterResponse> createCluster(@Valid @RequestBody CreateClusterRequest request) {
        CreateClusterUseCase.CreateClusterCommand command = new CreateClusterUseCase.CreateClusterCommand(
                request.workspaceId(),
                request.name(),
                request.provider(),
                request.environment(),
                request.apiServerEndpoint(),
                request.kubeconfigEncrypted(),
                request.defaultIngressDomain(),
                request.storageProvider()
        );
        ClusterAggregate aggregate = createClusterUseCase.createCluster(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(ClusterResponse.from(aggregate));
    }

    @PostMapping("/agent-token")
    public ResponseEntity<AgentClusterResponse> createAgentCluster(@Valid @RequestBody CreateAgentClusterRequest request) {
        CreateClusterUseCase.CreateAgentClusterCommand command = new CreateClusterUseCase.CreateAgentClusterCommand(
                request.workspaceId(),
                request.name(),
                request.provider(),
                request.environment(),
                request.defaultIngressDomain(),
                request.storageProvider()
        );
        ClusterAggregate aggregate = createClusterUseCase.createAgentCluster(command);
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
                aggregate.getAgentToken(),
                installCommand,
                manifestUrl
        ));
    }

    @GetMapping(value = "/install-agent.yaml", produces = "text/yaml")
    public ResponseEntity<String> getInstallAgentManifest(@RequestParam("token") String token) {
        return getClusterUseCase.getClusterByAgentToken(token)
                .map(cluster -> {
                    String yaml = AgentManifestRenderer.render(
                            cluster,
                            agentProperties.getWsUrl(),
                            agentProperties.getImage(),
                            agentProperties.getGrpcTarget(),
                            agentProperties.isGrpcTls()
                    );
                    return ResponseEntity.ok()
                            .contentType(MediaType.parseMediaType("text/yaml"))
                            .body(yaml);
                })
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("# Error: Invalid or expired cluster agent token.\n"));
    }

    @PostMapping("/{id}/bootstrap")
    public ResponseEntity<AgentStatusResponse> startAgentBootstrap(@PathVariable UUID id) {
        return getClusterUseCase.getClusterById(id)
                .map(cluster -> {
                    boolean dispatched = agentWebSocketHandler.triggerBootstrap(id);
                    if (!dispatched) {
                        return ResponseEntity.status(HttpStatus.CONFLICT).body(new AgentStatusResponse(
                                cluster.getId(),
                                cluster.getName(),
                                cluster.getStatus() != null ? cluster.getStatus().name() : "UNKNOWN",
                                false,
                                cluster.getApiServerEndpoint(),
                                cluster.getDefaultIngressDomain(),
                                agentSessionRegistry.getLogs(cluster.getId())
                        ));
                    }
                    return ResponseEntity.accepted().body(new AgentStatusResponse(
                            cluster.getId(),
                            cluster.getName(),
                            "BOOTSTRAPPING",
                            true,
                            cluster.getApiServerEndpoint(),
                            cluster.getDefaultIngressDomain(),
                            agentSessionRegistry.getLogs(cluster.getId())
                    ));
                })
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

    @PostMapping("/{id}/rebootstrap")
    public ResponseEntity<ClusterCompatibilityReport> rebootstrapCluster(@PathVariable UUID id) {
        ClusterCompatibilityReport report = rebootstrapClusterUseCase.rebootstrapCluster(id);
        return ResponseEntity.ok(report);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCluster(@PathVariable UUID id) {
        deleteClusterUseCase.deleteCluster(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<ClusterResponse> getClusterById(@PathVariable UUID id) {
        return getClusterUseCase.getClusterById(id)
                .map(ClusterResponse::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<List<ClusterResponse>> getClustersByWorkspaceId(@PathVariable UUID workspaceId) {
        List<ClusterResponse> responses = getClusterUseCase.getClustersByWorkspaceId(workspaceId)
                .stream()
                .map(ClusterResponse::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @PostMapping("/{id}/longhorn-port-forward")
    public ResponseEntity<?> startLonghornPortForward(@PathVariable UUID id) {
        if (clusterBootstrapPort == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(java.util.Map.of("message", "Cluster bootstrap adapter is not configured."));
        }
        return getClusterUseCase.getClusterById(id)
                .map(cluster -> {
                    LonghornPortForwardInfo info = clusterBootstrapPort.startLonghornPortForward(cluster);
                    return ResponseEntity.ok((Object) info);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}/longhorn-port-forward")
    public ResponseEntity<Void> stopLonghornPortForward(@PathVariable UUID id) {
        if (clusterBootstrapPort != null) {
            clusterBootstrapPort.stopLonghornPortForward(id);
        }
        return ResponseEntity.noContent().build();
    }
}
