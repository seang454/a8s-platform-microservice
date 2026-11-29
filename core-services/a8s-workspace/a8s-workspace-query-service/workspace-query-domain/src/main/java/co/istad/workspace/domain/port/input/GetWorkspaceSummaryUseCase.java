package co.istad.workspace.domain.port.input;

import co.istad.workspace.domain.aggregate.WorkspaceSummaryProjection;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetWorkspaceSummaryUseCase {
    Optional<WorkspaceSummaryProjection> getSummaryById(UUID id);
    List<WorkspaceSummaryProjection> getSummariesByUserUuid(UUID userUuid);
}
