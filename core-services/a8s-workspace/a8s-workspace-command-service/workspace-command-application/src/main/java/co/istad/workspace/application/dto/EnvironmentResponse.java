package co.istad.workspace.application.dto;

import java.time.Instant;
import java.util.UUID;

public record EnvironmentResponse(
        UUID id,
        UUID projectId,
        String name,
        String slug,
        String clusterNamespace,
        boolean production,
        Instant createdAt
) {}
