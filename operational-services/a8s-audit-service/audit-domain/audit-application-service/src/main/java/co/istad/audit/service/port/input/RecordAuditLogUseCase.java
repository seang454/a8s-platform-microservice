package co.istad.audit.service.port.input;

import co.istad.audit.domain.aggregate.AuditLogAggregate;

import java.util.UUID;

public interface RecordAuditLogUseCase {
    AuditLogAggregate recordAuditLog(RecordAuditLogCommand command);

    record RecordAuditLogCommand(
            UUID userUuid,
            String userEmail,
            UUID workspaceId,
            String action,
            String resourceType,
            String resourceId,
            boolean success,
            String detailsJson
    ) {}
}
