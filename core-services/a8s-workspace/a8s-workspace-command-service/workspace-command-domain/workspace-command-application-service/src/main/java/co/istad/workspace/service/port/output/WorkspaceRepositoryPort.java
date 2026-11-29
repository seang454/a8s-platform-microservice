package co.istad.workspace.service.port.output;

import co.istad.workspace.domain.aggregate.WorkspaceAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkspaceRepositoryPort {
    WorkspaceAggregate save(WorkspaceAggregate aggregate);
    Optional<WorkspaceAggregate> findById(UUID id);
    Optional<WorkspaceAggregate> findByName(String name);
    List<WorkspaceAggregate> findAllByUserUuid(UUID userUuid);
    void deleteById(UUID id);
}
