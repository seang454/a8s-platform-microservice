package co.istad.workspace.domain.port.input;

import co.istad.workspace.domain.event.ProjectCreatedEvent;
import co.istad.workspace.domain.event.WorkspaceCreatedEvent;
import co.istad.workspace.domain.event.WorkspaceDeletedEvent;

public interface WorkspaceMessageListener {
    void onWorkspaceCreatedEvent(WorkspaceCreatedEvent event);
    void onProjectCreatedEvent(ProjectCreatedEvent event);
    void onWorkspaceDeletedEvent(WorkspaceDeletedEvent event);
}
