package co.istad.workspace.service.port.output;

import co.istad.workspace.domain.aggregate.WorkspaceAggregate;

public interface WorkspaceEventPublisherPort {
    void publishWorkspaceCreated(WorkspaceAggregate workspace);
    void publishWorkspaceDeleted(WorkspaceAggregate workspace);
}
