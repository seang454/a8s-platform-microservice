package co.istad.dns.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.dns.dataaccess.entity.DnsRecordJpaEntity;
import co.istad.dns.dataaccess.mapper.DnsRecordDataAccessMapper;
import co.istad.dns.dataaccess.repository.DnsRecordJpaRepository;
import co.istad.dns.domain.aggregate.DnsRecordAggregate;
import co.istad.dns.service.port.output.DnsRecordRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class DnsRecordRepositoryAdapter implements DnsRecordRepositoryPort {

    private final DnsRecordJpaRepository repository;
    private final DnsRecordDataAccessMapper mapper;

    

    @Override
    public DnsRecordAggregate save(DnsRecordAggregate aggregate) {
        DnsRecordJpaEntity entity = mapper.toEntity(aggregate);
        DnsRecordJpaEntity saved = repository.save(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<DnsRecordAggregate> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<DnsRecordAggregate> findByHostname(String hostname) {
        return repository.findByHostname(hostname).map(mapper::toDomain);
    }

    @Override
    public List<DnsRecordAggregate> findAllByWorkspaceId(UUID workspaceId) {
        return repository.findAllByWorkspaceId(workspaceId)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<DnsRecordAggregate> findAllByClusterId(UUID clusterId) {
        return repository.findAllByClusterId(clusterId)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }
}
