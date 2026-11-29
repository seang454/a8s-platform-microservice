package co.istad.workspace.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.workspace.dataaccess.entity.WorkspaceJpaEntity;
import co.istad.workspace.dataaccess.mapper.WorkspaceDataAccessMapper;
import co.istad.workspace.dataaccess.repository.WorkspaceJpaRepository;
import co.istad.workspace.domain.aggregate.WorkspaceAggregate;
import co.istad.workspace.service.port.output.WorkspaceRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class WorkspaceRepositoryAdapter implements WorkspaceRepositoryPort {

    private final WorkspaceJpaRepository jpaRepository;
    private final WorkspaceDataAccessMapper mapper;

    

    @Override
    public WorkspaceAggregate save(WorkspaceAggregate aggregate) {
        WorkspaceJpaEntity entity = mapper.toEntity(aggregate);
        WorkspaceJpaEntity saved = jpaRepository.save(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<WorkspaceAggregate> findById(UUID id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<WorkspaceAggregate> findByName(String name) {
        return jpaRepository.findByName(name).map(mapper::toDomain);
    }

    @Override
    public List<WorkspaceAggregate> findAllByUserUuid(UUID userUuid) {
        return jpaRepository.findAllByUserUuid(userUuid)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }
}
