package co.istad.audit.service;

import co.istad.audit.domain.aggregate.AuditLogAggregate;
import co.istad.audit.service.port.input.GetAuditLogUseCase;
import co.istad.audit.service.port.input.RecordAuditLogUseCase;
import co.istad.audit.service.port.output.AuditLogRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuditLogApplicationServiceImpl implements RecordAuditLogUseCase, GetAuditLogUseCase {

    private final AuditLogRepositoryPort repositoryPort;

    @Override
    public AuditLogAggregate recordAuditLog(RecordAuditLogCommand command) {
        AuditLogAggregate log = AuditLogAggregate.createRecord(
                command.userUuid(),
                command.userEmail(),
                command.workspaceId(),
                command.action(),
                command.resourceType(),
                command.resourceId(),
                command.success(),
                command.detailsJson()
        );
        return repositoryPort.save(log);
    }

    @Override
    public Optional<AuditLogAggregate> getAuditLogById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    public List<AuditLogAggregate> getAuditLogsByUserUuid(UUID userUuid) {
        return repositoryPort.findAllByUserUuid(userUuid);
    }

    @Override
    public List<AuditLogAggregate> getAuditLogsByWorkspaceId(UUID workspaceId) {
        return repositoryPort.findAllByWorkspaceId(workspaceId);
    }
}
