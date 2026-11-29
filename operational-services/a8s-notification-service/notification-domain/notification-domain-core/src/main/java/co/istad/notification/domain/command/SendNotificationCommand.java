package co.istad.notification.domain.command;

import co.istad.notification.domain.enums.NotificationTone;
import co.istad.notification.domain.enums.NotificationType;
import co.istad.notification.domain.valueobject.Recipient;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record SendNotificationCommand(
        @TargetAggregateIdentifier
        UUID notificationId,
        Recipient recipient,
        String title,
        String body,
        NotificationTone tone,
        NotificationType type,
        String dataJson
) {}
