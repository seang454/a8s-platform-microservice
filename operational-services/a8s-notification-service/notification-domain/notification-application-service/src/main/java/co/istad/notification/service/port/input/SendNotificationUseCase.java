package co.istad.notification.service.port.input;

import co.istad.notification.domain.aggregate.NotificationAggregate;
import co.istad.notification.domain.enums.NotificationTone;
import co.istad.notification.domain.enums.NotificationType;
import co.istad.notification.domain.valueobject.Recipient;

import java.util.UUID;

public interface SendNotificationUseCase {
    NotificationAggregate sendNotification(SendNotificationCommand command);

    record SendNotificationCommand(
            UUID recipientUserUuid,
            String recipientEmail,
            String recipientPhone,
            String title,
            String body,
            NotificationTone tone,
            NotificationType type,
            String dataJson
    ) {}
}
