package co.istad.notification.domain.event;

import co.istad.notification.domain.enums.NotificationTone;
import co.istad.notification.domain.enums.NotificationType;
import co.istad.notification.domain.valueobject.Recipient;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record NotificationSentEvent(
        UUID notificationId,
        Recipient recipient,
        String title,
        String body,
        NotificationTone tone,
        NotificationType type,
        String dataJson,
        boolean isRead,
        Instant createdAt
) {}
