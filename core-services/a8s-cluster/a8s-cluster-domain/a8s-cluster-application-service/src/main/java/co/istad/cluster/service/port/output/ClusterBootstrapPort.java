package co.istad.cluster.service.port.output;

import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.service.dto.ClusterCompatibilityReport;
import co.istad.cluster.service.dto.ClusterPreflightReport;

public interface ClusterBootstrapPort {
    ClusterPreflightReport runPreflightSizing(ClusterAggregate cluster);
    ClusterCompatibilityReport inspectCompatibility(ClusterAggregate cluster);
    boolean executeIdempotentBootstrap(ClusterAggregate cluster, ClusterCompatibilityReport report);
    default void teardownBootstrappedResources(ClusterAggregate cluster) {}
}
