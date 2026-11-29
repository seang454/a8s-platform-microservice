package co.istad.cluster.service.port.input;

import co.istad.cluster.domain.aggregate.ClusterAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetClusterUseCase {
    Optional<ClusterAggregate> getClusterById(UUID id);
    Optional<ClusterAggregate> getClusterByAgentToken(String agentToken);
    List<ClusterAggregate> getClustersByWorkspaceId(UUID workspaceId);
    List<ClusterAggregate> getAllClusters();
}
