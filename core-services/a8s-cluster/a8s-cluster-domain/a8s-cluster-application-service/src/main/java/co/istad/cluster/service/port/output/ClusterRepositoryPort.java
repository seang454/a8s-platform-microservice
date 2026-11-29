package co.istad.cluster.service.port.output;

import co.istad.cluster.domain.aggregate.ClusterAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClusterRepositoryPort {
    ClusterAggregate save(ClusterAggregate aggregate);
    Optional<ClusterAggregate> findById(UUID id);
    Optional<ClusterAggregate> findByAgentToken(String agentToken);
    List<ClusterAggregate> findAllByWorkspaceId(UUID workspaceId);
    List<ClusterAggregate> findAll();
    void deleteById(UUID id);
}
