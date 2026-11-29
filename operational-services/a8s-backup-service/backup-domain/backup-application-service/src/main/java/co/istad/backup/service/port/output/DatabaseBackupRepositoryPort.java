package co.istad.backup.service.port.output;

import co.istad.backup.domain.aggregate.DatabaseBackupAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DatabaseBackupRepositoryPort {
    DatabaseBackupAggregate save(DatabaseBackupAggregate aggregate);
    Optional<DatabaseBackupAggregate> findById(UUID id);
    List<DatabaseBackupAggregate> findAllByDatabaseId(UUID databaseId);
    List<DatabaseBackupAggregate> findAllByWorkspaceId(UUID workspaceId);
    void deleteById(UUID id);
}
