package co.istad.workspace.domain.event;

import co.istad.a8scommoncore.domain.DomainEvent;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record WorkspaceDeletedEvent(
        UUID workspaceId,
        Instant deletedAt
) implements DomainEvent {}
