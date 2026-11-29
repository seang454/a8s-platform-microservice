package co.istad.audit.service.port.output;

import co.istad.audit.domain.aggregate.AuditLogAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AuditLogRepositoryPort {
    AuditLogAggregate save(AuditLogAggregate aggregate);
    Optional<AuditLogAggregate> findById(UUID id);
    List<AuditLogAggregate> findAllByUserUuid(UUID userUuid);
    List<AuditLogAggregate> findAllByWorkspaceId(UUID workspaceId);
}
