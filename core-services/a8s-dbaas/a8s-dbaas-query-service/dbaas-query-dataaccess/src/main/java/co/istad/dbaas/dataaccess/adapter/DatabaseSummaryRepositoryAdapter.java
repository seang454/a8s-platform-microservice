package co.istad.dbaas.dataaccess.adapter;

import co.istad.dbaas.dataaccess.entity.DatabaseSummaryJpaEntity;
import co.istad.dbaas.dataaccess.mapper.DatabaseSummaryDataAccessMapper;
import co.istad.dbaas.dataaccess.repository.DatabaseSummaryJpaRepository;
import co.istad.dbaas.domain.aggregate.DatabaseSummaryProjection;
import co.istad.dbaas.query.service.port.output.DatabaseSummaryRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class DatabaseSummaryRepositoryAdapter implements DatabaseSummaryRepositoryPort {

    private final DatabaseSummaryJpaRepository repository;
    private final DatabaseSummaryDataAccessMapper mapper;

    @Override
    public DatabaseSummaryProjection save(DatabaseSummaryProjection projection) {
        DatabaseSummaryJpaEntity entity = mapper.toEntity(projection);
        DatabaseSummaryJpaEntity saved = repository.save(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<DatabaseSummaryProjection> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<DatabaseSummaryProjection> findAllByWorkspaceId(UUID workspaceId) {
        return repository.findAllByWorkspaceId(workspaceId)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }
}
