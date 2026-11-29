package co.istad.workspace.dataaccess.adapter;

import co.istad.workspace.dataaccess.mapper.ProjectDataAccessMapper;
import co.istad.workspace.dataaccess.repository.ProjectJpaRepository;
import co.istad.workspace.domain.aggregate.ProjectAggregate;
import co.istad.workspace.service.port.output.ProjectRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ProjectRepositoryAdapter implements ProjectRepositoryPort {

    private final ProjectJpaRepository repository;
    private final ProjectDataAccessMapper mapper;

    @Override
    public ProjectAggregate save(ProjectAggregate project) {
        return mapper.toDomain(repository.save(mapper.toEntity(project)));
    }

    @Override
    public Optional<ProjectAggregate> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<ProjectAggregate> findAllByWorkspaceId(UUID workspaceId) {
        return repository.findAllByWorkspaceId(workspaceId).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ProjectAggregate> findAll() {
        return repository.findAll().stream().map(mapper::toDomain).toList();
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }
}
