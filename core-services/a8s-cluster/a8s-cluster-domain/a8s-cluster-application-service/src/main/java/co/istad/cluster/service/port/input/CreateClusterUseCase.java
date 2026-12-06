package co.istad.cluster.service.port.input;

import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.domain.enums.ClusterEnvironment;
import co.istad.cluster.domain.enums.ClusterProvider;
import co.istad.cluster.domain.enums.StorageProvider;

import java.util.UUID;

public interface CreateClusterUseCase {
    ClusterAggregate createCluster(CreateClusterCommand command);
    ClusterAggregate createAgentCluster(CreateAgentClusterCommand command);
    ClusterAggregate createManagedAgentCluster(CreateAgentClusterCommand command);

    record CreateClusterCommand(
            UUID workspaceId,
            String name,
            ClusterProvider provider,
            ClusterEnvironment environment,
            String apiServerEndpoint,
            String kubeconfigEncrypted,
            String defaultIngressDomain,
            StorageProvider storageProvider
    ) {}

    record CreateAgentClusterCommand(
            UUID workspaceId,
            String name,
            ClusterProvider provider,
            ClusterEnvironment environment,
            String defaultIngressDomain,
            StorageProvider storageProvider
    ) {}
}
