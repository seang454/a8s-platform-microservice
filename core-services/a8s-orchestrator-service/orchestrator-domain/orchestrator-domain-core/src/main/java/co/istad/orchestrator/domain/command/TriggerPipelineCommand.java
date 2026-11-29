package co.istad.orchestrator.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record TriggerPipelineCommand(
        @TargetAggregateIdentifier
        UUID pipelineId,
        UUID projectId,
        UUID clusterId,
        String pipelineName,
        String gitCommitHash
) {}
