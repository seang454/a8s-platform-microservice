package co.istad.cluster.service.port.output;

import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.service.dto.ArgoCdAgentStatusInfo;
import co.istad.cluster.service.dto.ArgoCdPortForwardInfo;
import co.istad.cluster.service.dto.ClusterCompatibilityReport;
import co.istad.cluster.service.dto.ClusterPreflightReport;
import co.istad.cluster.service.dto.LonghornPortForwardInfo;

import java.util.UUID;

public interface ClusterBootstrapPort {
    ClusterPreflightReport runPreflightSizing(ClusterAggregate cluster);
    ClusterCompatibilityReport inspectCompatibility(ClusterAggregate cluster);
    boolean executeIdempotentBootstrap(ClusterAggregate cluster, ClusterCompatibilityReport report);
    default void cancelBootstrap(UUID clusterId) {}
    default boolean isBootstrapCancelled(UUID clusterId) { return false; }
    default void teardownBootstrappedResources(ClusterAggregate cluster) {}
    default void teardownBootstrappedResources(ClusterAggregate cluster, java.util.function.Consumer<String> logConsumer) {
        teardownBootstrappedResources(cluster);
    }
    default LonghornPortForwardInfo startLonghornPortForward(ClusterAggregate cluster) {
        throw new UnsupportedOperationException("Longhorn port-forward not supported");
    }
    default void stopLonghornPortForward(UUID clusterId) {}
    default ArgoCdPortForwardInfo startArgoCdPortForward(ClusterAggregate cluster) {
        throw new UnsupportedOperationException("Argo CD port-forward not supported");
    }
    default void stopArgoCdPortForward(UUID clusterId) {}
    default ArgoCdAgentStatusInfo connectArgoCdAgent(ClusterAggregate cluster) {
        throw new UnsupportedOperationException("Argo CD agent enrollment not supported");
    }
    default ArgoCdAgentStatusInfo getArgoCdAgentStatus(ClusterAggregate cluster) {
        return new ArgoCdAgentStatusInfo(cluster.getId(), false, false, false, "NOT_CONNECTED", null, null, "Not supported");
    }
    default ArgoCdAgentStatusInfo disconnectArgoCdAgent(ClusterAggregate cluster) {
        return new ArgoCdAgentStatusInfo(cluster.getId(), false, false, false, "NOT_CONNECTED", null, null, "Not supported");
    }
}
