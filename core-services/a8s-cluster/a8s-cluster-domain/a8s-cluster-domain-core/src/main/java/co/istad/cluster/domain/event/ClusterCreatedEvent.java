package co.istad.cluster.domain.event;

import co.istad.a8scommoncore.domain.DomainEvent;
import co.istad.cluster.domain.enums.ClusterEnvironment;
import co.istad.cluster.domain.enums.ClusterProvider;
import co.istad.cluster.domain.enums.ClusterStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record ClusterCreatedEvent(
        UUID clusterId,
        UUID workspaceId,
        String name,
        ClusterProvider provider,
        ClusterEnvironment environment,
        ClusterStatus status,
        String apiServerEndpoint,
        String kubeconfigEncrypted,
        String defaultIngressDomain,
        Instant createdAt
) implements DomainEvent {}
