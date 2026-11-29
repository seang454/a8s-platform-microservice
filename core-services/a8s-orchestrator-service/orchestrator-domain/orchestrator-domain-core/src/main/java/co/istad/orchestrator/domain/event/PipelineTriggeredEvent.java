package co.istad.orchestrator.domain.event;

import co.istad.a8scommoncore.domain.DomainEvent;
import co.istad.orchestrator.domain.enums.PipelineStage;
import co.istad.orchestrator.domain.enums.PipelineStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record PipelineTriggeredEvent(
        UUID pipelineId,
        UUID projectId,
        UUID clusterId,
        String pipelineName,
        String gitCommitHash,
        PipelineStage currentStage,
        PipelineStatus status,
        Instant triggeredAt
) implements DomainEvent {}
