package co.istad.dbaas.service.port.input;

import co.istad.dbaas.domain.aggregate.DatabaseDeploymentAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetDatabaseDeploymentUseCase {
    Optional<DatabaseDeploymentAggregate> getDatabaseById(UUID id);
    List<DatabaseDeploymentAggregate> getDatabasesByWorkspaceId(UUID workspaceId);
}
