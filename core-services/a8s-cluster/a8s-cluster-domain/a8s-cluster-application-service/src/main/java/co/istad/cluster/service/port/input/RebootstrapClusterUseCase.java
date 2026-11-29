package co.istad.cluster.service.port.input;

import co.istad.cluster.service.dto.ClusterCompatibilityReport;

import java.util.UUID;

public interface RebootstrapClusterUseCase {
    ClusterCompatibilityReport rebootstrapCluster(UUID clusterId);
}
