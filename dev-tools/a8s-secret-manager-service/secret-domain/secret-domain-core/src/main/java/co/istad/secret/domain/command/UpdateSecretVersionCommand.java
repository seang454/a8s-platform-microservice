package co.istad.secret.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record UpdateSecretVersionCommand(
        @TargetAggregateIdentifier
        UUID secretId,
        int newVersion
) {}
