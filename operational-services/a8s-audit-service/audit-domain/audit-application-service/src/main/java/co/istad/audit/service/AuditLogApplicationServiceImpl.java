package co.istad.audit.service;

import co.istad.audit.domain.aggregate.AuditLogAggregate;
import co.istad.audit.service.port.input.GetAuditLogUseCase;
import co.istad.audit.service.port.input.RecordAuditLogUseCase;
import co.istad.audit.service.port.output.AuditLogRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditLogApplicationServiceImpl implements RecordAuditLogUseCase, GetAuditLogUseCase {

    private final AuditLogRepositoryPort repositoryPort;
    private final CommandGateway commandGateway;

    @Override
    public AuditLogAggregate recordAuditLog(RecordAuditLogCommand command) {
        UUID auditId = UUID.randomUUID();
        co.istad.audit.domain.command.RecordAuditLogCommand axonCommand =
                new co.istad.audit.domain.command.RecordAuditLogCommand(
                        auditId,
                        command.userUuid(),
                        command.userEmail(),
                        command.workspaceId(),
                        command.action(),
                        command.resourceType(),
                        command.resourceId(),
                        null,
                        null,
                        command.detailsJson(),
                        command.success()
                );
        log.info("Dispatching RecordAuditLogCommand via Axon CommandGateway for auditId={}", auditId);
        commandGateway.sendAndWait(axonCommand);

        return repositoryPort.findById(auditId).orElseGet(() -> AuditLogAggregate.builder()
                .id(auditId)
                .userUuid(command.userUuid())
                .userEmail(command.userEmail())
                .workspaceId(command.workspaceId())
                .action(command.action())
                .resourceType(command.resourceType())
                .resourceId(command.resourceId())
                .detailsJson(command.detailsJson())
                .success(command.success())
                .timestamp(Instant.now())
                .build());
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
