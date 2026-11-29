package co.istad.a8scommoncore.domain;

import java.io.Serializable;

/**
 * Marker interface for immutable Domain Value Objects in DDD.
 * Value objects have no identity; their equality is purely value-based.
 */
public interface ValueObject extends Serializable {
}
