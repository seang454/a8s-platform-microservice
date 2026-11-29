package co.istad.workspace.service.port.input;

import co.istad.workspace.domain.aggregate.ProjectAggregate;
import java.util.UUID;

public interface CreateProjectUseCase {
    ProjectAggregate createProject(CreateProjectCommand command);

    record CreateProjectCommand(
            UUID workspaceId,
            UUID userUuid,
            String name,
            String architectureType,
            String repoUrl,
            String repoFullName,
            String repoProvider,
            String branch,
            String framework,
            Integer appPort,
            boolean autoDeployEnabled
    ) {}
}
