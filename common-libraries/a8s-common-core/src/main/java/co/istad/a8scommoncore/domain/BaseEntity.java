package co.istad.a8scommoncore.domain;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.io.Serializable;
import java.util.Objects;

/**
 * Base Entity superclass for all Domain Entities.
 * Entity equality is strictly identity-based (via ID), not attribute-based.
 *
 * @param <ID> the primary key identifier type (e.g. UUID, Long, String)
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public abstract class BaseEntity<ID extends Serializable> implements Serializable {

    protected ID id;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BaseEntity<?> that = (BaseEntity<?>) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
