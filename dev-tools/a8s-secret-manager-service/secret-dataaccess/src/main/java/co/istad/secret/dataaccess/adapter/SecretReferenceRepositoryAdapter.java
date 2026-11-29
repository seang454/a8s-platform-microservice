package co.istad.secret.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.secret.dataaccess.entity.SecretReferenceJpaEntity;
import co.istad.secret.dataaccess.mapper.SecretReferenceDataAccessMapper;
import co.istad.secret.dataaccess.repository.SecretReferenceJpaRepository;
import co.istad.secret.domain.aggregate.SecretReferenceAggregate;
import co.istad.secret.service.port.output.SecretReferenceRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class SecretReferenceRepositoryAdapter implements SecretReferenceRepositoryPort {

    private final SecretReferenceJpaRepository repository;
    private final SecretReferenceDataAccessMapper mapper;

    

    @Override
    public SecretReferenceAggregate save(SecretReferenceAggregate aggregate) {
        SecretReferenceJpaEntity entity = mapper.toEntity(aggregate);
        SecretReferenceJpaEntity saved = repository.save(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<SecretReferenceAggregate> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<SecretReferenceAggregate> findByWorkspaceIdAndSecretKey(UUID workspaceId, String secretKey) {
        return repository.findByWorkspaceIdAndSecretKey(workspaceId, secretKey).map(mapper::toDomain);
    }

    @Override
    public List<SecretReferenceAggregate> findAllByWorkspaceId(UUID workspaceId) {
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
