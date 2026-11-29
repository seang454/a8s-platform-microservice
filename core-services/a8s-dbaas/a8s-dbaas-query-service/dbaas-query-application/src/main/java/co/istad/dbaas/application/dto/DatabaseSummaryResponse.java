package co.istad.dbaas.application.dto;

import co.istad.dbaas.domain.aggregate.DatabaseSummaryProjection;

import java.util.UUID;

public record DatabaseSummaryResponse(
        UUID id,
        UUID workspaceId,
        String name,
        String engine,
        String version,
        String topology,
        String status,
        String host,
        int port
) {
    public static DatabaseSummaryResponse from(DatabaseSummaryProjection projection) {
        if (projection == null) return null;
        return new DatabaseSummaryResponse(
                projection.getId(),
                projection.getWorkspaceId(),
                projection.getName(),
                projection.getEngine(),
                projection.getVersion(),
                projection.getTopology(),
                projection.getStatus(),
                projection.getHost(),
                projection.getPort()
        );
    }
}
