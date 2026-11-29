package co.istad.workspace.domain.service;

import co.istad.workspace.domain.aggregate.WorkspaceSummaryProjection;
import co.istad.workspace.domain.event.ProjectCreatedEvent;
import co.istad.workspace.domain.event.WorkspaceCreatedEvent;
import co.istad.workspace.domain.event.WorkspaceDeletedEvent;
import co.istad.workspace.domain.port.input.WorkspaceMessageListener;
import co.istad.workspace.domain.port.output.WorkspaceSummaryRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class WorkspaceMessageListenerImpl implements WorkspaceMessageListener {

    private final WorkspaceSummaryRepositoryPort repositoryPort;

    @Override
    public void onWorkspaceCreatedEvent(WorkspaceCreatedEvent event) {
        log.info("Processing WorkspaceCreatedEvent for workspace ID: {}", event.workspaceId());
        WorkspaceSummaryProjection projection = WorkspaceSummaryProjection.builder()
                .id(event.workspaceId())
                .userUuid(event.userUuid())
                .name(event.name())
                .namespace(event.namespace())
                .planTier(event.planTier() != null ? event.planTier().name() : null)
                .subscriptionStatus(event.subscriptionStatus() != null ? event.subscriptionStatus().name() : null)
                .activeProjectsCount(0)
                .createdAt(event.createdAt())
                .build();
        repositoryPort.save(projection);
    }

    @Override
    public void onProjectCreatedEvent(ProjectCreatedEvent event) {
        log.info("Processing ProjectCreatedEvent for workspace ID: {}", event.workspaceId());
        repositoryPort.findById(event.workspaceId()).ifPresent(projection -> {
            projection.setActiveProjectsCount(projection.getActiveProjectsCount() + 1);
            repositoryPort.save(projection);
        });
    }

    @Override
    public void onWorkspaceDeletedEvent(WorkspaceDeletedEvent event) {
        log.info("Processing WorkspaceDeletedEvent for workspace ID: {}", event.workspaceId());
        repositoryPort.deleteById(event.workspaceId());
    }
}
