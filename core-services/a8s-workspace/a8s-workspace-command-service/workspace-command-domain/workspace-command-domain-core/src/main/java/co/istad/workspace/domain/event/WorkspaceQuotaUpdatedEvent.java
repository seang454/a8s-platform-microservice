package co.istad.workspace.domain.event;

import co.istad.a8scommoncore.domain.DomainEvent;
import co.istad.workspace.domain.valueobject.ResourceQuota;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record WorkspaceQuotaUpdatedEvent(
        UUID workspaceId,
        ResourceQuota resourceQuota,
        Instant updatedAt
) implements DomainEvent {}
