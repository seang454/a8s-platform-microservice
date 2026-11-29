package co.istad.backup.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.backup.dataaccess.entity.DatabaseBackupJpaEntity;
import co.istad.backup.dataaccess.mapper.DatabaseBackupDataAccessMapper;
import co.istad.backup.dataaccess.repository.DatabaseBackupJpaRepository;
import co.istad.backup.domain.aggregate.DatabaseBackupAggregate;
import co.istad.backup.service.port.output.DatabaseBackupRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class DatabaseBackupRepositoryAdapter implements DatabaseBackupRepositoryPort {

    private final DatabaseBackupJpaRepository repository;
    private final DatabaseBackupDataAccessMapper mapper;

    

    @Override
    public DatabaseBackupAggregate save(DatabaseBackupAggregate aggregate) {
        DatabaseBackupJpaEntity entity = mapper.toEntity(aggregate);
        DatabaseBackupJpaEntity saved = repository.save(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<DatabaseBackupAggregate> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<DatabaseBackupAggregate> findAllByDatabaseId(UUID databaseId) {
        return repository.findAllByDatabaseId(databaseId)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<DatabaseBackupAggregate> findAllByWorkspaceId(UUID workspaceId) {
        return repository.findAllByWorkspaceId(workspaceId)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }
}
