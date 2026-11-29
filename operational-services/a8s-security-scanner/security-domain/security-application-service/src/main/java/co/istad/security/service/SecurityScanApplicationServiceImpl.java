package co.istad.security.service;

import co.istad.security.domain.aggregate.SecurityScanJobAggregate;
import co.istad.security.service.port.input.GetSecurityScanUseCase;
import co.istad.security.service.port.input.TriggerSecurityScanUseCase;
import co.istad.security.service.port.output.SecurityScanJobRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SecurityScanApplicationServiceImpl implements TriggerSecurityScanUseCase, GetSecurityScanUseCase {

    private final SecurityScanJobRepositoryPort repositoryPort;

    @Override
    public SecurityScanJobAggregate triggerScan(TriggerScanCommand command) {
        SecurityScanJobAggregate job = SecurityScanJobAggregate.createNew(
                command.projectId(),
                command.containerImage(),
                command.scannerType()
        );
        return repositoryPort.save(job);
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
