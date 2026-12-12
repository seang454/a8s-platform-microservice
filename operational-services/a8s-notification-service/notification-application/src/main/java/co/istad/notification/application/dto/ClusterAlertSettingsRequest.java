package co.istad.notification.application.dto;

import java.util.List;

public record ClusterAlertSettingsRequest(
        boolean emailEnabled,
        List<String> recipientEmails,
        boolean alertOnDisconnect,
        boolean alertOnNodeUnhealthy,
        boolean alertOnPodCrash,
        boolean alertOnMetricThreshold,
        boolean alertOnLifecycle,
        int cooldownMinutes,
        boolean sendResolvedEmail
) {
}
