package co.istad.notification.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record NotificationMarkedAsReadEvent(
        UUID notificationId,
        Instant readAt
) {}
