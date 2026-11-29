package co.istad.a8scommoncore.domain;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/**
 * Marker interface for Domain Events in DDD.
 */
public interface DomainEvent extends Serializable {

    default String getEventId() {
        return UUID.randomUUID().toString();
    }

    default Instant getOccurredAt() {
        return Instant.now();
    }
}
