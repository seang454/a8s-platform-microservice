package co.istad.backup.service;

import co.istad.backup.domain.aggregate.DatabaseBackupAggregate;
import co.istad.backup.service.port.input.GetBackupUseCase;
import co.istad.backup.service.port.input.InitiateBackupUseCase;
import co.istad.backup.service.port.output.DatabaseBackupRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class BackupApplicationServiceImpl implements InitiateBackupUseCase, GetBackupUseCase {

    private final DatabaseBackupRepositoryPort repositoryPort;

    @Override
    public DatabaseBackupAggregate initiateBackup(InitiateBackupCommand command) {
        DatabaseBackupAggregate backup = DatabaseBackupAggregate.initiateBackup(
                command.databaseId(),
                command.workspaceId(),
                command.name(),
                command.type()
        );
        return repositoryPort.save(backup);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DatabaseBackupAggregate> getBackupById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DatabaseBackupAggregate> getBackupsByDatabaseId(UUID databaseId) {
        return repositoryPort.findAllByDatabaseId(databaseId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DatabaseBackupAggregate> getBackupsByWorkspaceId(UUID workspaceId) {
        return repositoryPort.findAllByWorkspaceId(workspaceId);
    }
}
