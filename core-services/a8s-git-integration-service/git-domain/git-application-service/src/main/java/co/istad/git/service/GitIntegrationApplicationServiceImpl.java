package co.istad.git.service;

import co.istad.git.domain.aggregate.GitIntegrationAggregate;
import co.istad.git.service.port.input.LinkGitRepositoryUseCase;
import co.istad.git.service.port.output.GitIntegrationRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class GitIntegrationApplicationServiceImpl implements LinkGitRepositoryUseCase {

    private final GitIntegrationRepositoryPort repositoryPort;

    @Override
    public GitIntegrationAggregate linkRepository(LinkGitRepositoryCommand command) {
        GitIntegrationAggregate git = GitIntegrationAggregate.linkRepository(
                command.workspaceId(),
                command.userUuid(),
                command.provider(),
                command.repositoryUrl(),
                command.defaultBranch()
        );
        return repositoryPort.save(git);
    }
}
