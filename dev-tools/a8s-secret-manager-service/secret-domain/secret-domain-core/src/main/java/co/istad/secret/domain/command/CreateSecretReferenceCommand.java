package co.istad.secret.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record CreateSecretReferenceCommand(
        @TargetAggregateIdentifier
        UUID secretId,
        UUID workspaceId,
        String secretKey,
        String vaultPath,
        String description
) {}
