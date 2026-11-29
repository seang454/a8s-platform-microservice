package co.istad.workspace.service.port.input;

import co.istad.workspace.domain.aggregate.WorkspaceAggregate;
import co.istad.workspace.domain.enums.SubscriptionTier;

import java.util.UUID;

public interface CreateWorkspaceUseCase {
    WorkspaceAggregate createWorkspace(CreateWorkspaceCommand command);

    record CreateWorkspaceCommand(
            UUID userUuid,
            String name,
            String namespace,
            SubscriptionTier planTier
    ) {}
}
