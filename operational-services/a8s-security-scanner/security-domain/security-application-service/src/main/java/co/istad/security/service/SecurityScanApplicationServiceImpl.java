package co.istad.security.service;

import co.istad.security.domain.aggregate.SecurityScanJobAggregate;
import co.istad.security.domain.command.InitiateSecurityScanCommand;
import co.istad.security.domain.enums.ScanStatus;
import co.istad.security.domain.enums.ScannerType;
import co.istad.security.service.port.input.GetSecurityScanUseCase;
import co.istad.security.service.port.input.TriggerSecurityScanUseCase;
import co.istad.security.service.port.output.SecurityScanJobRepositoryPort;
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
public class SecurityScanApplicationServiceImpl implements TriggerSecurityScanUseCase, GetSecurityScanUseCase {

    private final SecurityScanJobRepositoryPort repositoryPort;
    private final CommandGateway commandGateway;

    @Override
    public SecurityScanJobAggregate triggerScan(TriggerScanCommand command) {
        UUID scanJobId = UUID.randomUUID();
        ScannerType scannerType = command.scannerType() != null ? command.scannerType() : ScannerType.TRIVY;
        InitiateSecurityScanCommand axonCommand = new InitiateSecurityScanCommand(
                scanJobId,
                command.projectId(),
                command.containerImage(),
                scannerType
        );
        log.info("Dispatching InitiateSecurityScanCommand via Axon CommandGateway for scanJobId={}", scanJobId);
        commandGateway.sendAndWait(axonCommand);

        return repositoryPort.findById(scanJobId).orElseGet(() -> SecurityScanJobAggregate.builder()
                .id(scanJobId)
                .projectId(command.projectId())
                .containerImage(command.containerImage())
                .scannerType(scannerType)
                .status(ScanStatus.QUEUED)
                .startedAt(Instant.now())
                .build());
    }

    @Override
    public Optional<SecurityScanJobAggregate> getScanById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    public List<SecurityScanJobAggregate> getScansByProjectId(UUID projectId) {
        return repositoryPort.findAllByProjectId(projectId);
    }
}
