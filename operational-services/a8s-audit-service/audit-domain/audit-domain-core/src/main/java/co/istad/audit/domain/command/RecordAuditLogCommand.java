package co.istad.audit.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record RecordAuditLogCommand(
        @TargetAggregateIdentifier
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
        boolean success
) {}
