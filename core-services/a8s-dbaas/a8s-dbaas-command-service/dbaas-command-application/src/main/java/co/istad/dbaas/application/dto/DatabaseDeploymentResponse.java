package co.istad.dbaas.application.dto;

import co.istad.dbaas.domain.aggregate.DatabaseDeploymentAggregate;

import java.util.UUID;

public record DatabaseDeploymentResponse(
        UUID id,
        UUID workspaceId,
        String name,
        String engine,
        String version,
        String topology,
        String status,
        String storageSize
) {
    public static DatabaseDeploymentResponse from(DatabaseDeploymentAggregate aggregate) {
        if (aggregate == null) return null;
        return new DatabaseDeploymentResponse(
                aggregate.getId(),
                aggregate.getWorkspaceId(),
                aggregate.getName(),
                aggregate.getEngine() != null ? aggregate.getEngine().name() : null,
                aggregate.getEngineVersion(),
                aggregate.getTopology() != null ? aggregate.getTopology().name() : null,
                aggregate.getStatus() != null ? aggregate.getStatus().name() : null,
                aggregate.getStorageSize()
        );
    }
}
