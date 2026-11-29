package co.istad.dbaas.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.dbaas.dataaccess.entity.DatabaseDeploymentJpaEntity;
import co.istad.dbaas.dataaccess.mapper.DatabaseDeploymentDataAccessMapper;
import co.istad.dbaas.dataaccess.repository.DatabaseDeploymentJpaRepository;
import co.istad.dbaas.domain.aggregate.DatabaseDeploymentAggregate;
import co.istad.dbaas.service.port.output.DatabaseDeploymentRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class DatabaseDeploymentRepositoryAdapter implements DatabaseDeploymentRepositoryPort {

    private final DatabaseDeploymentJpaRepository repository;
    private final DatabaseDeploymentDataAccessMapper mapper;

    

    @Override
    public DatabaseDeploymentAggregate save(DatabaseDeploymentAggregate aggregate) {
        DatabaseDeploymentJpaEntity entity = mapper.toEntity(aggregate);
        DatabaseDeploymentJpaEntity saved = repository.save(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<DatabaseDeploymentAggregate> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<DatabaseDeploymentAggregate> findAllByWorkspaceId(UUID workspaceId) {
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
