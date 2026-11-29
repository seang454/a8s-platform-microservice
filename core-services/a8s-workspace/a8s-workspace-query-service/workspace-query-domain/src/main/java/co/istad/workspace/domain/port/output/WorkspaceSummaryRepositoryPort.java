package co.istad.workspace.domain.port.output;

import co.istad.workspace.domain.aggregate.WorkspaceSummaryProjection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkspaceSummaryRepositoryPort {
    WorkspaceSummaryProjection save(WorkspaceSummaryProjection projection);
    Optional<WorkspaceSummaryProjection> findById(UUID id);
    List<WorkspaceSummaryProjection> findAllByUserUuid(UUID userUuid);
    void deleteById(UUID id);
}
