package co.istad.git.application.dto;

import co.istad.git.domain.aggregate.GitIntegrationAggregate;

import java.util.UUID;

public record GitIntegrationResponse(
        UUID id,
        UUID workspaceId,
        UUID userUuid,
        String provider,
        String repositoryUrl,
        String defaultBranch
) {
    public static GitIntegrationResponse from(GitIntegrationAggregate aggregate) {
        if (aggregate == null) return null;
        return new GitIntegrationResponse(
                aggregate.getId(),
                aggregate.getWorkspaceId(),
                aggregate.getUserUuid(),
                aggregate.getProvider() != null ? aggregate.getProvider().name() : null,
                aggregate.getRepositoryUrl(),
                aggregate.getDefaultBranch()
        );
    }
}
