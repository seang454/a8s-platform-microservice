package co.istad.cluster.application.dto;

import co.istad.cluster.domain.aggregate.ClusterAggregate;

import java.util.UUID;

public record ClusterResponse(
        UUID id,
        UUID workspaceId,
        String name,
        String provider,
        String status,
        String environment,
        String apiServerEndpoint,
        String defaultIngressDomain
) {
    public static ClusterResponse from(ClusterAggregate aggregate) {
        if (aggregate == null) return null;
        return new ClusterResponse(
                aggregate.getId(),
                aggregate.getWorkspaceId(),
                aggregate.getName(),
                aggregate.getProvider() != null ? aggregate.getProvider().name() : null,
                aggregate.getStatus() != null ? aggregate.getStatus().name() : null,
                aggregate.getEnvironment() != null ? aggregate.getEnvironment().name() : null,
                aggregate.getApiServerEndpoint(),
                aggregate.getDefaultIngressDomain()
        );
    }
}
