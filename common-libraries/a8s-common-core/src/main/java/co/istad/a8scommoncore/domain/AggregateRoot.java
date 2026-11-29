package co.istad.a8scommoncore.domain;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Base Aggregate Root superclass in Domain-Driven Design (DDD).
 * Manages domain event registration and enforces transactional aggregate invariants.
 *
 * @param <ID> the primary key identifier type
 */
@Getter
@SuperBuilder
@NoArgsConstructor
public abstract class AggregateRoot<ID extends Serializable> extends BaseEntity<ID> {

    private final List<Object> domainEvents = new ArrayList<>();

    public List<Object> getDomainEvents() {
        return Collections.unmodifiableList(domainEvents);
    }

    public void registerEvent(Object event) {
        if (event != null) {
            this.domainEvents.add(event);
        }
    }

    public void clearDomainEvents() {
        this.domainEvents.clear();
    }
}
