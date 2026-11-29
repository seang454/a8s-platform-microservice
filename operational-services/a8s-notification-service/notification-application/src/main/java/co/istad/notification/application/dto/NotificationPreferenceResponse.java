package co.istad.notification.application.dto;

import java.time.Instant;
import java.util.UUID;

public record NotificationPreferenceResponse(
        UUID id,
        UUID userUuid,
        boolean emailEnabled,
        boolean slackEnabled,
        boolean webhookEnabled,
        String webhookUrl,
        String severityThreshold,
        Instant updatedAt
) {}
