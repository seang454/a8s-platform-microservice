package co.istad.git.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.git.dataaccess.entity.GitIntegrationJpaEntity;
import co.istad.git.dataaccess.mapper.GitIntegrationDataAccessMapper;
import co.istad.git.dataaccess.repository.GitIntegrationJpaRepository;
import co.istad.git.domain.aggregate.GitIntegrationAggregate;
import co.istad.git.service.port.output.GitIntegrationRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class GitIntegrationRepositoryAdapter implements GitIntegrationRepositoryPort {

    private final GitIntegrationJpaRepository repository;
    private final GitIntegrationDataAccessMapper mapper;

    

    @Override
    public GitIntegrationAggregate save(GitIntegrationAggregate aggregate) {
        GitIntegrationJpaEntity entity = mapper.toEntity(aggregate);
        GitIntegrationJpaEntity saved = repository.save(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<GitIntegrationAggregate> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<GitIntegrationAggregate> findAllByWorkspaceId(UUID workspaceId) {
        return repository.findAllByWorkspaceId(workspaceId)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<GitIntegrationAggregate> findAllByUserUuid(UUID userUuid) {
        return repository.findAllByUserUuid(userUuid)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }
}
