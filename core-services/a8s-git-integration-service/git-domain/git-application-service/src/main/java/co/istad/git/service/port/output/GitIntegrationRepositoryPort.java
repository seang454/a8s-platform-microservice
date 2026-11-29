package co.istad.git.service.port.output;

import co.istad.git.domain.aggregate.GitIntegrationAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GitIntegrationRepositoryPort {
    GitIntegrationAggregate save(GitIntegrationAggregate aggregate);
    Optional<GitIntegrationAggregate> findById(UUID id);
    List<GitIntegrationAggregate> findAllByWorkspaceId(UUID workspaceId);
    List<GitIntegrationAggregate> findAllByUserUuid(UUID userUuid);
    void deleteById(UUID id);
}
