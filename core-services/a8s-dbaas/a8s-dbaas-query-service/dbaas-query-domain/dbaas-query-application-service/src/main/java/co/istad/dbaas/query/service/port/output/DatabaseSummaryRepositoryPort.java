package co.istad.dbaas.query.service.port.output;

import co.istad.dbaas.domain.aggregate.DatabaseSummaryProjection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DatabaseSummaryRepositoryPort {
    DatabaseSummaryProjection save(DatabaseSummaryProjection projection);
    Optional<DatabaseSummaryProjection> findById(UUID id);
    List<DatabaseSummaryProjection> findAllByWorkspaceId(UUID workspaceId);
    void deleteById(UUID id);
}
