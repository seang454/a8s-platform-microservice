package co.istad.security.service.port.input;

import co.istad.security.domain.aggregate.SecurityScanJobAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetSecurityScanUseCase {
    Optional<SecurityScanJobAggregate> getScanById(UUID id);
    List<SecurityScanJobAggregate> getScansByProjectId(UUID projectId);
}
