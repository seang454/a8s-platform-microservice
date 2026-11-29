package co.istad.workspace.service;

import co.istad.workspace.domain.aggregate.ProjectAggregate;
import co.istad.workspace.domain.aggregate.WorkspaceAggregate;
import co.istad.workspace.service.port.input.CreateProjectUseCase;
import co.istad.workspace.service.port.input.CreateWorkspaceUseCase;
import co.istad.workspace.service.port.input.GetProjectUseCase;
import co.istad.workspace.service.port.input.GetWorkspaceUseCase;
import co.istad.workspace.service.port.output.ProjectRepositoryPort;
import co.istad.workspace.service.port.output.WorkspaceEventPublisherPort;
import co.istad.workspace.service.port.output.WorkspaceRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class WorkspaceCommandApplicationServiceImpl implements
        CreateWorkspaceUseCase,
        GetWorkspaceUseCase,
        CreateProjectUseCase,
        GetProjectUseCase {

    private final WorkspaceRepositoryPort repositoryPort;
    private final ProjectRepositoryPort projectRepositoryPort;
    private final WorkspaceEventPublisherPort eventPublisherPort;
    private final CommandGateway commandGateway;

    @Override
    public WorkspaceAggregate createWorkspace(CreateWorkspaceCommand command) {
        log.info("Dispatching CreateWorkspaceCommand via Axon CommandGateway for user: {}", command.userUuid());
        UUID workspaceId = UUID.randomUUID();

        co.istad.workspace.domain.command.CreateWorkspaceCommand axonCommand =
                new co.istad.workspace.domain.command.CreateWorkspaceCommand(
                        workspaceId,
                        command.userUuid(),
                        command.name(),
                        command.namespace(),
                        command.planTier()
                );

        commandGateway.sendAndWait(axonCommand);

        return repositoryPort.findById(workspaceId).orElseGet(() -> WorkspaceAggregate.builder()
                .id(workspaceId)
                .userUuid(command.userUuid())
                .name(command.name())
                .namespace(command.namespace())
                .planTier(command.planTier())
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WorkspaceAggregate> getWorkspaceById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkspaceAggregate> getWorkspacesByUserUuid(UUID userUuid) {
        return repositoryPort.findAllByUserUuid(userUuid);
    }

    @Override
    public ProjectAggregate createProject(CreateProjectCommand command) {
        log.info("Dispatching CreateProjectCommand via Axon CommandGateway for workspace: {}", command.workspaceId());
        UUID projectId = UUID.randomUUID();

        co.istad.workspace.domain.command.CreateProjectCommand axonCommand =
                new co.istad.workspace.domain.command.CreateProjectCommand(
                        projectId,
                        command.workspaceId(),
                        command.userUuid(),
                        command.name(),
                        command.architectureType(),
                        command.repoUrl(),
                        command.repoFullName(),
                        command.branch(),
                        command.framework(),
                        command.appPort()
                );

        commandGateway.sendAndWait(axonCommand);

        return projectRepositoryPort.findById(projectId).orElseGet(() -> ProjectAggregate.builder()
                .id(projectId)
                .workspaceId(command.workspaceId())
                .userUuid(command.userUuid())
                .name(command.name())
                .architectureType(command.architectureType())
                .repoUrl(command.repoUrl())
                .repoFullName(command.repoFullName())
                .repoProvider("github")
                .branch(command.branch())
                .framework(command.framework())
                .appPort(command.appPort())
                .status("INITIALIZING")
                .autoDeployEnabled(command.autoDeployEnabled())
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProjectAggregate> getProjectById(UUID id) {
        return projectRepositoryPort.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectAggregate> getProjectsByWorkspaceId(UUID workspaceId) {
        return projectRepositoryPort.findAllByWorkspaceId(workspaceId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectAggregate> getAllProjects() {
        return projectRepositoryPort.findAll();
    }
}
