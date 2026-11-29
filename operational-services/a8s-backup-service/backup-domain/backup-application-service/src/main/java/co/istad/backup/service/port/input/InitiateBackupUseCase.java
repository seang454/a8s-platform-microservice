package co.istad.backup.service.port.input;

import co.istad.backup.domain.aggregate.DatabaseBackupAggregate;
import co.istad.backup.domain.enums.BackupType;

import java.util.UUID;

public interface InitiateBackupUseCase {
    DatabaseBackupAggregate initiateBackup(InitiateBackupCommand command);

    record InitiateBackupCommand(
            UUID databaseId,
            UUID workspaceId,
            String name,
            BackupType type
    ) {}
}
