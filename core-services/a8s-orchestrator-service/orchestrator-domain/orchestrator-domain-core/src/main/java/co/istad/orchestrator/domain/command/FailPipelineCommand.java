package co.istad.orchestrator.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record FailPipelineCommand(
        @TargetAggregateIdentifier
        UUID pipelineId,
        String reason
) {}
