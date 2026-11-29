package co.istad.security.service.port.output;

import co.istad.security.domain.aggregate.SecurityScanJobAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SecurityScanJobRepositoryPort {
    SecurityScanJobAggregate save(SecurityScanJobAggregate aggregate);
    Optional<SecurityScanJobAggregate> findById(UUID id);
    List<SecurityScanJobAggregate> findAllByProjectId(UUID projectId);
    void deleteById(UUID id);
}
