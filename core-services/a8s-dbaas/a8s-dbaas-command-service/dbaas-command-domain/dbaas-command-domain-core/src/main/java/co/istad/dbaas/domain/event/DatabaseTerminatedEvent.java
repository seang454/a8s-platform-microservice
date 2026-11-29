package co.istad.dbaas.domain.event;

import co.istad.a8scommoncore.domain.DomainEvent;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record DatabaseTerminatedEvent(
        UUID deploymentId,
        Instant terminatedAt
) implements DomainEvent {}
