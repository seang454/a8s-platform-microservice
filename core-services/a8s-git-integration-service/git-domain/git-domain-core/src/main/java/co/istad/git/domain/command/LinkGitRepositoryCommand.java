package co.istad.git.domain.command;

import co.istad.git.domain.enums.GitProvider;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record LinkGitRepositoryCommand(
        @TargetAggregateIdentifier
        UUID integrationId,
        UUID workspaceId,
        UUID userUuid,
        GitProvider provider,
        String repositoryUrl,
        String defaultBranch
) {}
