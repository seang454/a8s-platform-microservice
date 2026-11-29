package co.istad.notification.application.dto;

import java.util.UUID;

public record UpdateNotificationPreferenceRequest(
        UUID userUuid,
        boolean emailEnabled,
        boolean slackEnabled,
        boolean webhookEnabled,
        String webhookUrl,
        String severityThreshold
) {}
