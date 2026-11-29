package co.istad.audit.service.port.input;

import co.istad.audit.domain.aggregate.AuditLogAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetAuditLogUseCase {
    Optional<AuditLogAggregate> getAuditLogById(UUID id);
    List<AuditLogAggregate> getAuditLogsByUserUuid(UUID userUuid);
    List<AuditLogAggregate> getAuditLogsByWorkspaceId(UUID workspaceId);
}
