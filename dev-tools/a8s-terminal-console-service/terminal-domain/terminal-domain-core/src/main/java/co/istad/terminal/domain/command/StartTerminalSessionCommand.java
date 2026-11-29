package co.istad.terminal.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record StartTerminalSessionCommand(
        @TargetAggregateIdentifier
        UUID sessionId,
        UUID userUuid,
        UUID clusterId,
        String namespace,
        String podName,
        String containerName
) {}
