package co.istad.cluster.domain.event;

import co.istad.a8scommoncore.domain.DomainEvent;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record ClusterActivatedEvent(
        UUID clusterId,
        Instant activatedAt
) implements DomainEvent {}
