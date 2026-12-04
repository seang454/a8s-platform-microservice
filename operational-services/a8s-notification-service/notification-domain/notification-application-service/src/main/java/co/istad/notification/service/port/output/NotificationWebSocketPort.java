package co.istad.notification.service.port.output;

import co.istad.notification.domain.aggregate.NotificationAggregate;

import java.util.UUID;

/**
 * Output port for pushing real-time notifications to connected user WebSocket sessions.
 */
public interface NotificationWebSocketPort {
    void pushToUser(UUID userUuid, NotificationAggregate notification);
}
