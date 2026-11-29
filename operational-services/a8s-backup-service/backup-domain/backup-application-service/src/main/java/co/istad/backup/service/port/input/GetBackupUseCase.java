package co.istad.backup.service.port.input;

import co.istad.backup.domain.aggregate.DatabaseBackupAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetBackupUseCase {
    Optional<DatabaseBackupAggregate> getBackupById(UUID id);
    List<DatabaseBackupAggregate> getBackupsByDatabaseId(UUID databaseId);
    List<DatabaseBackupAggregate> getBackupsByWorkspaceId(UUID workspaceId);
}
