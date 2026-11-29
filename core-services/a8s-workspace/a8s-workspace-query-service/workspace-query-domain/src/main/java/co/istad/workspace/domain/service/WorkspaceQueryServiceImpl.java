package co.istad.workspace.domain.service;

import co.istad.workspace.domain.aggregate.WorkspaceSummaryProjection;
import co.istad.workspace.domain.port.input.GetWorkspaceSummaryUseCase;
import co.istad.workspace.domain.port.output.WorkspaceSummaryRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WorkspaceQueryServiceImpl implements GetWorkspaceSummaryUseCase {

    private final WorkspaceSummaryRepositoryPort repositoryPort;

    @Override
    public Optional<WorkspaceSummaryProjection> getSummaryById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    public List<WorkspaceSummaryProjection> getSummariesByUserUuid(UUID userUuid) {
        return repositoryPort.findAllByUserUuid(userUuid);
    }
}
