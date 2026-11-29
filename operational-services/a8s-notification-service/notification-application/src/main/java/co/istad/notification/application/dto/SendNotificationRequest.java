package co.istad.notification.application.dto;

import co.istad.notification.domain.enums.NotificationTone;
import co.istad.notification.domain.enums.NotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SendNotificationRequest(
        @NotNull(message = "Recipient User UUID is required")
        UUID recipientUserUuid,
        String recipientEmail,
        String recipientPhone,
        @NotBlank(message = "Title is required")
        String title,
        @NotBlank(message = "Body is required")
        String body,
        NotificationTone tone,
        NotificationType type,
        String dataJson
) {}
