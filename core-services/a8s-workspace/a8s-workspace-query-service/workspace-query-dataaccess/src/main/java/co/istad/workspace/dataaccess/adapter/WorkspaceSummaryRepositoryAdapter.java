package co.istad.workspace.dataaccess.adapter;

import co.istad.workspace.dataaccess.entity.WorkspaceSummaryJpaEntity;
import co.istad.workspace.dataaccess.mapper.WorkspaceSummaryDataAccessMapper;
import co.istad.workspace.dataaccess.repository.WorkspaceSummaryJpaRepository;
import co.istad.workspace.domain.aggregate.WorkspaceSummaryProjection;
import co.istad.workspace.domain.port.output.WorkspaceSummaryRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class WorkspaceSummaryRepositoryAdapter implements WorkspaceSummaryRepositoryPort {

    private final WorkspaceSummaryJpaRepository repository;
    private final WorkspaceSummaryDataAccessMapper mapper;

    @Override
    public WorkspaceSummaryProjection save(WorkspaceSummaryProjection projection) {
        WorkspaceSummaryJpaEntity entity = mapper.toEntity(projection);
        WorkspaceSummaryJpaEntity saved = repository.save(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<WorkspaceSummaryProjection> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<WorkspaceSummaryProjection> findAllByUserUuid(UUID userUuid) {
        return repository.findAllByUserUuid(userUuid)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }
}
