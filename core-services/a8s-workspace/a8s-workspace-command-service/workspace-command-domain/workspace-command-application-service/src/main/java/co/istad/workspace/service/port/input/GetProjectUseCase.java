package co.istad.workspace.service.port.input;

import co.istad.workspace.domain.aggregate.ProjectAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetProjectUseCase {
    Optional<ProjectAggregate> getProjectById(UUID id);
    List<ProjectAggregate> getProjectsByWorkspaceId(UUID workspaceId);
    List<ProjectAggregate> getAllProjects();
}
