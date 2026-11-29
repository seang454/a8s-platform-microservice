package co.istad.workspace.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record UpdateProjectStatusCommand(
        @TargetAggregateIdentifier
        UUID projectId,
        String status,
        String deployUrl
) {}
