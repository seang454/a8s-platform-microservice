package co.istad.workspace.application.dto;

import java.time.Instant;
import java.util.UUID;

public record QuotaRequestResponse(
        UUID id,
        UUID workspaceId,
        UUID userUuid,
        String resourceType,
        int requestedAmount,
        String reason,
        String status,
        Instant createdAt
) {}
