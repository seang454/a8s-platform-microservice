package co.istad.notification.application.dto;

import co.istad.notification.domain.aggregate.NotificationAggregate;
import co.istad.notification.domain.enums.NotificationTone;
import co.istad.notification.domain.enums.NotificationType;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        UUID recipientUserUuid,
        String title,
        String body,
        NotificationTone tone,
        NotificationType type,
        String data,
        boolean isRead,
        Instant createdAt,
        Instant readAt
) {
    public static NotificationResponse fromDomain(NotificationAggregate a) {
        return new NotificationResponse(
                a.getId(),
                a.getRecipient() != null ? a.getRecipient().userUuid() : null,
                a.getTitle(),
                a.getBody(),
                a.getTone(),
                a.getType(),
                a.getDataJson(),
                a.isRead(),
                a.getCreatedAt(),
                a.getReadAt()
        );
    }
}
