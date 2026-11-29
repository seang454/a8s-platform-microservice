package co.istad.git.domain.event;

import co.istad.git.domain.enums.GitProvider;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record GitRepositoryLinkedEvent(
        UUID integrationId,
        UUID workspaceId,
        UUID userUuid,
        GitProvider provider,
        String repositoryUrl,
        String defaultBranch,
        Instant linkedAt
) {}
