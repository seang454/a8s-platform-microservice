package co.istad.dbaas.query.service.port.input;

import co.istad.dbaas.domain.aggregate.DatabaseSummaryProjection;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetDatabaseSummaryUseCase {
    Optional<DatabaseSummaryProjection> getSummaryById(UUID id);
    List<DatabaseSummaryProjection> getSummariesByWorkspaceId(UUID workspaceId);
}
