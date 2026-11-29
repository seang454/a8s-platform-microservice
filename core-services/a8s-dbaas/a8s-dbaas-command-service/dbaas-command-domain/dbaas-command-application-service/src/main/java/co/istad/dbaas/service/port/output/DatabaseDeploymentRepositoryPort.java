package co.istad.dbaas.service.port.output;

import co.istad.dbaas.domain.aggregate.DatabaseDeploymentAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DatabaseDeploymentRepositoryPort {
    DatabaseDeploymentAggregate save(DatabaseDeploymentAggregate aggregate);
    Optional<DatabaseDeploymentAggregate> findById(UUID id);
    List<DatabaseDeploymentAggregate> findAllByWorkspaceId(UUID workspaceId);
    void deleteById(UUID id);
}
