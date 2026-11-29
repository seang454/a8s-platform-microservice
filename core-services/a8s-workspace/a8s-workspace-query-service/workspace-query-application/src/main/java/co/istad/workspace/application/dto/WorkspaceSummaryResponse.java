package co.istad.workspace.application.dto;

import co.istad.workspace.domain.aggregate.WorkspaceSummaryProjection;

import java.time.Instant;
import java.util.UUID;

public record WorkspaceSummaryResponse(
        UUID id,
        UUID userUuid,
        String name,
        String namespace,
        String planTier,
        String subscriptionStatus,
        int activeProjectsCount,
        Instant createdAt
) {
    public static WorkspaceSummaryResponse from(WorkspaceSummaryProjection projection) {
        if (projection == null) return null;
        return new WorkspaceSummaryResponse(
                projection.getId(),
                projection.getUserUuid(),
                projection.getName(),
                projection.getNamespace(),
                projection.getPlanTier(),
                projection.getSubscriptionStatus(),
                projection.getActiveProjectsCount(),
                projection.getCreatedAt()
        );
    }
}
