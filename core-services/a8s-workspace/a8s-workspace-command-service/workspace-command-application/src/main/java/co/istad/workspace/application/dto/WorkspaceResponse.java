package co.istad.workspace.application.dto;

import co.istad.workspace.domain.aggregate.WorkspaceAggregate;

import java.util.UUID;

public record WorkspaceResponse(
        UUID id,
        UUID userUuid,
        String name,
        String namespace,
        String planTier,
        String subscriptionStatus
) {
    public static WorkspaceResponse from(WorkspaceAggregate aggregate) {
        if (aggregate == null) return null;
        return new WorkspaceResponse(
                aggregate.getId(),
                aggregate.getUserUuid(),
                aggregate.getName(),
                aggregate.getNamespace(),
                aggregate.getPlanTier() != null ? aggregate.getPlanTier().name() : null,
                aggregate.getSubscriptionStatus() != null ? aggregate.getSubscriptionStatus().name() : null
        );
    }
}
