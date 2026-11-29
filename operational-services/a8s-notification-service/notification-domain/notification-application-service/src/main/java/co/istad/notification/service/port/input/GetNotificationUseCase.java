package co.istad.notification.service.port.input;

import co.istad.notification.domain.aggregate.NotificationAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetNotificationUseCase {
    Optional<NotificationAggregate> getNotificationById(UUID id);
    List<NotificationAggregate> getNotificationsByUserUuid(UUID userUuid);
}
