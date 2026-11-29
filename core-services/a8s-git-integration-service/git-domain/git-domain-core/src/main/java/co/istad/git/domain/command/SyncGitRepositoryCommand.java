package co.istad.git.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record SyncGitRepositoryCommand(
        @TargetAggregateIdentifier
        UUID integrationId
) {}
