package co.istad.workspace.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record ProjectCreatedEvent(
        UUID projectId,
        UUID workspaceId,
        UUID userUuid,
        String name,
        String architectureType,
        String repoUrl,
        String repoFullName,
        String repoProvider,
        String branch,
        String framework,
        Integer appPort,
        String status,
        Instant createdAt
) {}
