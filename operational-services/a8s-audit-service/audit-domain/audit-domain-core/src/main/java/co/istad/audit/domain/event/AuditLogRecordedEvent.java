package co.istad.audit.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record AuditLogRecordedEvent(
        UUID auditId,
        UUID userUuid,
        String userEmail,
        UUID workspaceId,
        String action,
        String resourceType,
        String resourceId,
        String clientIp,
        String userAgent,
        String detailsJson,
        boolean success,
        Instant timestamp
) {}
