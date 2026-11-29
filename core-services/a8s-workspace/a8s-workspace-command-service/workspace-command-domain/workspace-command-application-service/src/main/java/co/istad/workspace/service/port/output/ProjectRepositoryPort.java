package co.istad.workspace.service.port.output;

import co.istad.workspace.domain.aggregate.ProjectAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectRepositoryPort {
    ProjectAggregate save(ProjectAggregate project);
    Optional<ProjectAggregate> findById(UUID id);
    List<ProjectAggregate> findAllByWorkspaceId(UUID workspaceId);
    List<ProjectAggregate> findAll();
    void deleteById(UUID id);
}
