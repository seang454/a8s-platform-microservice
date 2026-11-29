package co.istad.monitoring.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.monitoring.dataaccess.entity.AlertRuleRedisHash;
import co.istad.monitoring.dataaccess.mapper.AlertRuleDataAccessMapper;
import co.istad.monitoring.dataaccess.repository.AlertRuleRedisRepository;
import co.istad.monitoring.domain.aggregate.AlertRuleAggregate;
import co.istad.monitoring.service.port.output.AlertRuleRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class AlertRuleRepositoryAdapter implements AlertRuleRepositoryPort {

    private final AlertRuleRedisRepository repository;
    private final AlertRuleDataAccessMapper mapper;

    

    @Override
    public AlertRuleAggregate save(AlertRuleAggregate aggregate) {
        AlertRuleRedisHash hash = mapper.toHash(aggregate);
        AlertRuleRedisHash saved = repository.save(hash);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<AlertRuleAggregate> findById(UUID id) {
        return repository.findById(id.toString()).map(mapper::toDomain);
    }

    @Override
    public List<AlertRuleAggregate> findAllByWorkspaceId(UUID workspaceId) {
        return repository.findAllByWorkspaceId(workspaceId.toString())
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<AlertRuleAggregate> findAllByClusterId(UUID clusterId) {
        return repository.findAllByClusterId(clusterId.toString())
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id.toString());
    }
}
