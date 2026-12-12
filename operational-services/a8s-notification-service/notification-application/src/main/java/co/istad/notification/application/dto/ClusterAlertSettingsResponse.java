package co.istad.notification.application.dto;

import co.istad.notification.service.dto.ClusterAlertSettings;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ClusterAlertSettingsResponse(
        UUID id,
        UUID workspaceId,
        UUID clusterId,
        boolean isClusterOverride,
        boolean emailEnabled,
        List<String> recipientEmails,
        boolean alertOnDisconnect,
        boolean alertOnNodeUnhealthy,
        boolean alertOnPodCrash,
        boolean alertOnMetricThreshold,
        boolean alertOnLifecycle,
        int cooldownMinutes,
        boolean sendResolvedEmail,
        Instant updatedAt
) {
    public static ClusterAlertSettingsResponse fromDomain(ClusterAlertSettings s, boolean isOverride) {
        return new ClusterAlertSettingsResponse(
                s.id(),
                s.workspaceId(),
                s.clusterId(),
                isOverride,
                s.emailEnabled(),
                s.recipientEmails(),
                s.alertOnDisconnect(),
                s.alertOnNodeUnhealthy(),
                s.alertOnPodCrash(),
                s.alertOnMetricThreshold(),
                s.alertOnLifecycle(),
                s.cooldownMinutes(),
                s.sendResolvedEmail(),
                s.updatedAt()
        );
    }
}
