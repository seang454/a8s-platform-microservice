package co.istad.terminal.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record TerminateTerminalSessionCommand(
        @TargetAggregateIdentifier
        UUID sessionId
) {}
