package co.istad.cluster.service;

import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.service.dto.ClusterCompatibilityReport;
import co.istad.cluster.service.dto.ClusterPreflightReport;
import co.istad.cluster.service.port.input.CreateClusterUseCase;
import co.istad.cluster.service.port.input.DeleteClusterUseCase;
import co.istad.cluster.service.port.input.GetClusterUseCase;
import co.istad.cluster.service.port.input.RebootstrapClusterUseCase;
import co.istad.cluster.service.port.output.ArgoCdClusterRegistrationPort;
import co.istad.cluster.service.port.output.ClusterAgentPort;
import co.istad.cluster.service.port.output.ClusterBootstrapPort;
import co.istad.cluster.service.port.output.ClusterEventPublisherPort;
import co.istad.cluster.service.port.output.ClusterRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class ClusterApplicationServiceImpl implements CreateClusterUseCase, GetClusterUseCase, RebootstrapClusterUseCase, DeleteClusterUseCase {

    private final ClusterRepositoryPort repositoryPort;
    private final ClusterEventPublisherPort eventPublisherPort;

    @Autowired(required = false)
    private ArgoCdClusterRegistrationPort argoCdClusterRegistrationPort;

    @Autowired(required = false)
    private ClusterBootstrapPort clusterBootstrapPort;

    @Autowired(required = false)
    private ClusterAgentPort clusterAgentPort;

    @Override
    public ClusterAggregate createCluster(CreateClusterCommand command) {
        ClusterAggregate cluster = ClusterAggregate.createNew(
                command.workspaceId(),
                command.name(),
                command.provider(),
                command.environment(),
                command.apiServerEndpoint(),
                command.kubeconfigEncrypted(),
                command.defaultIngressDomain(),
                command.storageProvider()
        );
        ClusterAggregate saved = repositoryPort.save(cluster);
        if (eventPublisherPort != null) {
            eventPublisherPort.publishClusterCreated(saved);
        }

        // Run automated bootstrap flow if bootstrapper is available
        executeBootstrapPipeline(saved);

        return repositoryPort.save(saved);
    }

    private static final UUID PLATFORM_MANAGED_WORKSPACE_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Override
    public ClusterAggregate createAgentCluster(CreateAgentClusterCommand command) {
        return createAgentClusterWithOwnership(command, "BYOC");
    }

    @Override
    public ClusterAggregate createManagedAgentCluster(CreateAgentClusterCommand command) {
        return createAgentClusterWithOwnership(command, "MANAGED");
    }

    private ClusterAggregate createAgentClusterWithOwnership(CreateAgentClusterCommand command, String ownershipType) {
        String agentToken = "a8s_agt_"
                + UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        UUID workspaceId = command.workspaceId() != null ? command.workspaceId() : PLATFORM_MANAGED_WORKSPACE_ID;

        ClusterAggregate cluster = ClusterAggregate.createPendingAgentCluster(
                workspaceId,
                command.name(),
                command.provider(),
                command.environment(),
                command.defaultIngressDomain(),
                command.storageProvider(),
                agentToken
        );
        cluster.setOwnershipType(ownershipType);

        ClusterAggregate saved = repositoryPort.save(cluster);
        if (eventPublisherPort != null) {
            eventPublisherPort.publishClusterCreated(saved);
        }
        log.info("Created pending {} AGENT cluster '{}' ({}) awaiting in-cluster agent connection",
                ownershipType, saved.getName(), saved.getId());
        return saved;
    }

    public ClusterAggregate markAgentClusterConnected(UUID clusterId, String apiServerEndpoint) {
        ClusterAggregate cluster = repositoryPort.findById(clusterId)
                .orElseThrow(() -> new IllegalArgumentException("Cluster not found with ID: " + clusterId));
        if (apiServerEndpoint != null && !apiServerEndpoint.isBlank()) {
            cluster.setApiServerEndpoint(apiServerEndpoint);
        }
        if (cluster.getStatus() == co.istad.cluster.domain.enums.ClusterStatus.PENDING
                || cluster.getStatus() == co.istad.cluster.domain.enums.ClusterStatus.DISCONNECTED) {
            cluster.markConnected();
        }
        return repositoryPort.save(cluster);
    }

    public ClusterAggregate markAgentClusterBootstrapping(UUID clusterId, String apiServerEndpoint) {
        ClusterAggregate cluster = repositoryPort.findById(clusterId)
                .orElseThrow(() -> new IllegalArgumentException("Cluster not found with ID: " + clusterId));
        if (apiServerEndpoint != null && !apiServerEndpoint.isBlank()) {
            cluster.setApiServerEndpoint(apiServerEndpoint);
        }
        cluster.markBootstrapping();
        return repositoryPort.save(cluster);
    }

    public ClusterAggregate completeAgentBootstrap(UUID clusterId, boolean success) {
        ClusterAggregate cluster = repositoryPort.findById(clusterId)
                .orElseThrow(() -> new IllegalArgumentException("Cluster not found with ID: " + clusterId));
        if (success) {
            if (argoCdClusterRegistrationPort != null) {
                try {
                    argoCdClusterRegistrationPort.registerClusterInArgoCd(cluster);
                } catch (Exception ex) {
                    log.warn("Failed to auto-register agent cluster in Argo CD: {}", ex.getMessage());
                }
            }
            cluster.markActive();
            if (eventPublisherPort != null) {
                eventPublisherPort.publishClusterActivated(cluster);
            }
            log.info("Agent cluster '{}' ({}) successfully bootstrapped and ACTIVE!", cluster.getName(), clusterId);
        } else {
            cluster.markDegraded();
            log.warn("Agent cluster '{}' ({}) bootstrap failed -> DEGRADED", cluster.getName(), clusterId);
        }
        return repositoryPort.save(cluster);
    }

    @Override
    public ClusterCompatibilityReport rebootstrapCluster(UUID clusterId) {
        ClusterAggregate cluster = repositoryPort.findById(clusterId)
                .orElseThrow(() -> new IllegalArgumentException("Cluster not found with ID: " + clusterId));

        log.info("User triggered manual rebootstrap for cluster '{}' ({})", cluster.getName(), clusterId);
        return executeBootstrapPipeline(cluster);
    }

    @Override
    public void deleteCluster(UUID clusterId) {
        ClusterAggregate cluster = repositoryPort.findById(clusterId)
                .orElseThrow(() -> new IllegalArgumentException("Cluster not found with ID: " + clusterId));

        log.info("Deleting cluster '{}' ({}) from database and scheduling asynchronous teardown...", cluster.getName(), clusterId);

        // 1. Delete from database immediately and mark decommissioned so HTTP DELETE returns right away
        cluster.markDecommissioned();
        repositoryPort.deleteById(clusterId);

        // 2. Perform ArgoCD unregister and resource teardown asynchronously in a background virtual thread
        //    to avoid gateway response timeouts (HTTP 504 / CircuitBreaker fallback)
        Thread.ofVirtual().name("cluster-teardown-" + clusterId).start(() -> {
            try {
                if (argoCdClusterRegistrationPort != null) {
                    argoCdClusterRegistrationPort.unregisterClusterFromArgoCd(cluster);
                }
            } catch (Exception ex) {
                log.warn("Best-effort ArgoCD unregister failed for cluster {}: {}", clusterId, ex.getMessage());
            }

            try {
                if ("AGENT".equalsIgnoreCase(cluster.getConnectionMode())) {
                    if (clusterBootstrapPort != null) {
                        clusterBootstrapPort.teardownBootstrappedResources(cluster);
                    } else if (clusterAgentPort != null) {
                        boolean sent = clusterAgentPort.dispatchTeardown(clusterId);
                        log.info("Teardown command dispatched to agent for cluster {}: {}", clusterId, sent);
                    }
                } else if (clusterBootstrapPort != null && cluster.getKubeconfigEncrypted() != null
                        && !cluster.getKubeconfigEncrypted().isBlank()) {
                    clusterBootstrapPort.teardownBootstrappedResources(cluster);
                }
            } catch (Exception ex) {
                log.warn("Best-effort teardown failed for cluster {}: {}", clusterId, ex.getMessage());
            }
        });
    }

    private ClusterCompatibilityReport executeBootstrapPipeline(ClusterAggregate cluster) {
        if (clusterBootstrapPort == null) {
            log.info("No ClusterBootstrapPort available. Defaulting cluster '{}' to ACTIVE.", cluster.getName());
            cluster.markActive();
            return new ClusterCompatibilityReport(true, "ACTIVE", List.of(), "No automated bootstrap port configured.");
        }

        // 1. Preflight Sizing
        ClusterPreflightReport preflight = clusterBootstrapPort.runPreflightSizing(cluster);
        log.info("Cluster '{}' preflight result: {}", cluster.getName(), preflight.summary());

        // 2. Safe Read-Only Compatibility Inspection Gate
        ClusterCompatibilityReport compatibility = clusterBootstrapPort.inspectCompatibility(cluster);
        log.info("Cluster '{}' compatibility status: {}", cluster.getName(), compatibility.overallStatus());

        if (!compatibility.canProceed()) {
            log.warn("Cluster '{}' has configuration conflicts! Pausing without modifying remote cluster.", cluster.getName());
            cluster.pauseDueToConflict(compatibility.recommendation());
            return compatibility;
        }

        // 3. Idempotent Install of Missing Components
        cluster.markBootstrapping();
        boolean success = clusterBootstrapPort.executeIdempotentBootstrap(cluster, compatibility);

        if (success) {
            // 4. Argo CD Multi-Cluster Registration
            if (argoCdClusterRegistrationPort != null) {
                try {
                    log.info("Auto-registering imported cluster '{}' ({}) into central Argo CD", cluster.getName(), cluster.getApiServerEndpoint());
                    argoCdClusterRegistrationPort.registerClusterInArgoCd(cluster);
                } catch (Exception ex) {
                    log.warn("Failed to auto-register cluster in Argo CD: {}. Cluster creation will still succeed.", ex.getMessage());
                }
            }

            cluster.markActive();
            if (eventPublisherPort != null) {
                eventPublisherPort.publishClusterActivated(cluster);
            }
            log.info("Cluster '{}' successfully activated and ready for microservices and databases!", cluster.getName());
        } else {
            cluster.markDegraded();
        }

        return compatibility;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ClusterAggregate> getClusterById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ClusterAggregate> getClusterByAgentToken(String agentToken) {
        return repositoryPort.findByAgentToken(agentToken);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClusterAggregate> getClustersByWorkspaceId(UUID workspaceId) {
        return repositoryPort.findAllByWorkspaceId(workspaceId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClusterAggregate> getAllClusters() {
        return repositoryPort.findAll();
    }
}
