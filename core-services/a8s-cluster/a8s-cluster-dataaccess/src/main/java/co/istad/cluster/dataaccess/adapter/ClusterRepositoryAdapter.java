package co.istad.cluster.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.cluster.dataaccess.entity.ClusterJpaEntity;
import co.istad.cluster.dataaccess.mapper.ClusterDataAccessMapper;
import co.istad.cluster.dataaccess.repository.ClusterJpaRepository;
import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.service.port.output.ClusterRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ClusterRepositoryAdapter implements ClusterRepositoryPort {

    private final ClusterJpaRepository jpaRepository;
    private final ClusterDataAccessMapper mapper;

    

    @Override
    public ClusterAggregate save(ClusterAggregate aggregate) {
        ClusterJpaEntity entity = mapper.toEntity(aggregate);
        ClusterJpaEntity saved = jpaRepository.save(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<ClusterAggregate> findById(UUID id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<ClusterAggregate> findByAgentToken(String agentToken) {
        return jpaRepository.findByAgentToken(agentToken).map(mapper::toDomain);
    }

    @Override
    public List<ClusterAggregate> findAllByWorkspaceId(UUID workspaceId) {
        return jpaRepository.findAllByWorkspaceId(workspaceId)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ClusterAggregate> findAll() {
        return jpaRepository.findAll()
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }
}
