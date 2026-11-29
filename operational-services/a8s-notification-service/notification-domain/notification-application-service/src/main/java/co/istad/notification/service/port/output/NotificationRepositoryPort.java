package co.istad.notification.service.port.output;

import co.istad.notification.domain.aggregate.NotificationAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Outbound Secondary Port for Notification persistence.
 * Defined in domain/application-service; implemented by dataaccess adapter.
 */
public interface NotificationRepositoryPort {

    NotificationAggregate save(NotificationAggregate notification);

    Optional<NotificationAggregate> findById(UUID id);

    List<NotificationAggregate> findByUserUuid(UUID userUuid);

    long countUnreadByUserUuid(UUID userUuid);
}
