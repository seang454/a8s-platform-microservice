package co.istad.audit.application.dto;

import co.istad.audit.domain.aggregate.AuditLogAggregate;

import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        UUID userUuid,
        String userEmail,
        UUID workspaceId,
        String action,
        String resourceType,
        String resourceId,
        boolean success,
        Instant timestamp
) {
    public static AuditLogResponse fromDomain(AuditLogAggregate a) {
        return new AuditLogResponse(
                a.getId(),
                a.getUserUuid(),
                a.getUserEmail(),
                a.getWorkspaceId(),
                a.getAction(),
                a.getResourceType(),
                a.getResourceId(),
                a.isSuccess(),
                a.getTimestamp()
        );
    }
}
