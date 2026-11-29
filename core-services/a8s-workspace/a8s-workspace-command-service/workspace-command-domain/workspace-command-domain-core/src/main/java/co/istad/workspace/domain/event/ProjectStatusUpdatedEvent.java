package co.istad.workspace.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record ProjectStatusUpdatedEvent(
        UUID projectId,
        String status,
        String deployUrl,
        Instant updatedAt
) {}
