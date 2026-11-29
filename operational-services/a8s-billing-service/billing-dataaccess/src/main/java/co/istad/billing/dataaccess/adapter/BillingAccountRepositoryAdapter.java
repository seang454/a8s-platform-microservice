package co.istad.billing.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.billing.dataaccess.entity.BillingAccountJpaEntity;
import co.istad.billing.dataaccess.mapper.BillingAccountDataAccessMapper;
import co.istad.billing.dataaccess.repository.BillingAccountJpaRepository;
import co.istad.billing.domain.aggregate.BillingAccountAggregate;
import co.istad.billing.service.port.output.BillingAccountRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class BillingAccountRepositoryAdapter implements BillingAccountRepositoryPort {

    private final BillingAccountJpaRepository repository;
    private final BillingAccountDataAccessMapper mapper;

    

    @Override
    public BillingAccountAggregate save(BillingAccountAggregate aggregate) {
        BillingAccountJpaEntity entity = mapper.toEntity(aggregate);
        BillingAccountJpaEntity saved = repository.save(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<BillingAccountAggregate> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<BillingAccountAggregate> findByWorkspaceId(UUID workspaceId) {
        return repository.findByWorkspaceId(workspaceId).map(mapper::toDomain);
    }

    @Override
    public Optional<BillingAccountAggregate> findByUserUuid(UUID userUuid) {
        return repository.findByUserUuid(userUuid).map(mapper::toDomain);
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }
}
