package co.istad.workspace.service.port.input;

import co.istad.workspace.domain.aggregate.WorkspaceAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetWorkspaceUseCase {
    Optional<WorkspaceAggregate> getWorkspaceById(UUID id);
    List<WorkspaceAggregate> getWorkspacesByUserUuid(UUID userUuid);
}
