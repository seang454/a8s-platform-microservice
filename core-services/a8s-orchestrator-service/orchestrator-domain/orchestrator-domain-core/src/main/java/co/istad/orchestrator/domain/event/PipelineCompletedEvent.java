package co.istad.orchestrator.domain.event;

import co.istad.a8scommoncore.domain.DomainEvent;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record PipelineCompletedEvent(
        UUID pipelineId,
        Instant completedAt
) implements DomainEvent {}
