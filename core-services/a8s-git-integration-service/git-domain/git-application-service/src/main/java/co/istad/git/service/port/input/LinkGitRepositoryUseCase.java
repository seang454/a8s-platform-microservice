package co.istad.git.service.port.input;

import co.istad.git.domain.aggregate.GitIntegrationAggregate;
import co.istad.git.domain.enums.GitProvider;

import java.util.UUID;

public interface LinkGitRepositoryUseCase {
    GitIntegrationAggregate linkRepository(LinkGitRepositoryCommand command);

    record LinkGitRepositoryCommand(
            UUID workspaceId,
            UUID userUuid,
            GitProvider provider,
            String repositoryUrl,
            String defaultBranch
    ) {}
}
