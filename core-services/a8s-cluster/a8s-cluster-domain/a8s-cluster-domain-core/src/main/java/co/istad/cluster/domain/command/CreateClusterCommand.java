package co.istad.cluster.domain.command;

import co.istad.cluster.domain.enums.ClusterEnvironment;
import co.istad.cluster.domain.enums.ClusterProvider;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record CreateClusterCommand(
        @TargetAggregateIdentifier
        UUID clusterId,
        UUID workspaceId,
        String name,
        ClusterProvider provider,
        ClusterEnvironment environment,
        String apiServerEndpoint,
        String kubeconfigEncrypted,
        String defaultIngressDomain
) {}
